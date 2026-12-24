package com.multimuse.geckospike

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebRequestError

/**
 * Task 012B — fix layar hitam GeckoView di Redmi.
 *
 * Penyebab versi 012: sesi dibuka + loadUri SEBELUM GeckoView
 * terpasang/terlayout, tidak ada onLoadError (gagal muat = layar
 * kosong gelap tanpa pesan), tidak ada indikator loading, dan
 * halaman pertama langsung muse.ai (berat/redirect) sehingga
 * kegagalan apa pun terlihat sebagai layar hitam.
 *
 * Fix: GeckoView MATCH_PARENT di FrameLayout berlatar putih,
 * sesi dipasang ke view dulu baru open+load setelah layout,
 * overlay loading sampai first contentful paint / page stop,
 * overlay error jelas dari onLoadError + tombol coba lagi,
 * halaman awal HTTPS sederhana (example.com) untuk bukti engine,
 * tombol Muse.ai terpisah. Log tag "SpikeGecko".
 *
 * Satu akun = satu contextId. Aplikasi tidak membaca/menyimpan
 * cookie, token, atau password.
 */
class SpikeActivity : Activity() {

    companion object {
        private var runtime: GeckoRuntime? = null
        const val TAG = "SpikeGecko"
        const val CONTEXT_A = "multimuse-spike-account-a"
        const val CONTEXT_B = "multimuse-spike-account-b"
        const val TEST_HTTPS = "https://example.com/"
        const val HOME = "https://muse.ai/"
    }

    private lateinit var geckoView: GeckoView
    private lateinit var status: TextView
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var loadingText: TextView
    private lateinit var errorOverlay: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var btnA: Button
    private lateinit var btnB: Button
    private var popupOverlay: FrameLayout? = null
    private var popupSession: GeckoSession? = null

    private val sessions = mutableMapOf<String, GeckoSession>()
    private val opened = mutableSetOf<String>()
    private var activeContext: String = CONTEXT_A
    private var currentUrl: String = ""
    private var lastRequestedUrl: String = TEST_HTTPS

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "onCreate: init runtime")
        if (runtime == null) runtime = GeckoRuntime.create(this)
        Log.i(TAG, "runtime siap")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(11, 16, 38))
        }

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnA = Button(this).apply {
            text = "Akun A"
            setOnClickListener { switchTo(CONTEXT_A) }
        }
        btnB = Button(this).apply {
            text = "Akun B"
            setOnClickListener { switchTo(CONTEXT_B) }
        }
        val btnTest = Button(this).apply {
            text = "Tes HTTPS"
            setOnClickListener { load(TEST_HTTPS) }
        }
        val btnHome = Button(this).apply {
            text = "Muse.ai"
            setOnClickListener { load(HOME) }
        }
        val btnReload = Button(this).apply {
            text = "Muat Ulang"
            setOnClickListener { activeSession().reload() }
        }
        bar.addView(btnA); bar.addView(btnB); bar.addView(btnTest)
        bar.addView(btnHome); bar.addView(btnReload)
        root.addView(bar)

        val testBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnSet = Button(this).apply {
            text = "Set Cookie Uji"
            setOnClickListener {
                val label = if (activeContext == CONTEXT_A) "A" else "B"
                load("https://httpbin.org/cookies/set?multimuse_spike=$label")
            }
        }
        val btnCheck = Button(this).apply {
            text = "Cek Cookie"
            setOnClickListener { load("https://httpbin.org/cookies") }
        }
        val btnBack = Button(this).apply {
            text = "Kembali"
            setOnClickListener { activeSession().goBack() }
        }
        testBar.addView(btnSet); testBar.addView(btnCheck); testBar.addView(btnBack)
        root.addView(testBar)

        status = TextView(this).apply {
            setTextColor(Color.rgb(255, 213, 79))
            textSize = 13f
            setPadding(16, 8, 16, 8)
        }
        root.addView(status)

        val browserBox = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
        }
        geckoView = GeckoView(this)
        browserBox.addView(
            geckoView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        loadingText = TextView(this).apply {
            text = "Memuat…"
            setTextColor(Color.rgb(11, 16, 38))
            textSize = 16f
            gravity = Gravity.CENTER
        }
        loadingOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(230, 255, 255, 255))
            addView(ProgressBar(this@SpikeActivity))
            addView(loadingText)
        }
        browserBox.addView(
            loadingOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        errorText = TextView(this).apply {
            setTextColor(Color.rgb(183, 28, 28))
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(32, 16, 32, 16)
        }
        errorOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.WHITE)
            visibility = View.GONE
            addView(errorText)
            addView(Button(this@SpikeActivity).apply {
                text = "Coba Lagi"
                setOnClickListener { load(lastRequestedUrl) }
            })
            addView(Button(this@SpikeActivity).apply {
                text = "Tes HTTPS Sederhana"
                setOnClickListener { load(TEST_HTTPS) }
            })
        }
        browserBox.addView(
            errorOverlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        root.addView(
            browserBox,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        setContentView(root)

        geckoView.post {
            Log.i(TAG, "geckoView layout ${geckoView.width}x${geckoView.height}")
            switchTo(CONTEXT_A)
        }
    }

    private fun activeSession(): GeckoSession = sessionFor(activeContext)

    private fun sessionFor(contextId: String): GeckoSession =
        sessions.getOrPut(contextId) {
            GeckoSession(GeckoSessionSettings.Builder().contextId(contextId).build()).apply {
                navigationDelegate = NavDelegate(contextId)
                progressDelegate = ProgressDelegate(contextId)
                contentDelegate = ContentDelegate(contextId)
            }
        }

    private fun switchTo(contextId: String) {
        activeContext = contextId
        val session = sessionFor(contextId)
        if (geckoView.session !== session) {
            geckoView.releaseSession()
            geckoView.setSession(session)
            Log.i(TAG, "setSession contextId=$contextId")
        }
        btnA.setBackgroundColor(
            if (contextId == CONTEXT_A) Color.rgb(255, 193, 7) else Color.TRANSPARENT
        )
        btnB.setBackgroundColor(
            if (contextId == CONTEXT_B) Color.rgb(255, 193, 7) else Color.TRANSPARENT
        )
        if (contextId !in opened) {
            opened += contextId
            session.open(runtime!!)
            Log.i(TAG, "session.open contextId=$contextId, load $TEST_HTTPS")
            load(TEST_HTTPS)
        } else {
            updateStatus("aktif (sesi tersimpan)")
        }
    }

    private fun load(url: String) {
        lastRequestedUrl = url
        errorOverlay.visibility = View.GONE
        showLoading("Memuat $url …")
        Log.i(TAG, "loadUri contextId=$activeContext url=$url")
        activeSession().loadUri(url)
    }

    private fun showLoading(note: String) {
        loadingText.text = note
        loadingOverlay.visibility = View.VISIBLE
    }

    private fun hideLoading() {
        loadingOverlay.visibility = View.GONE
    }

    private fun showError(message: String) {
        hideLoading()
        errorText.text = message
        errorOverlay.visibility = View.VISIBLE
        Log.e(TAG, "ERROR: $message")
    }

    private fun updateStatus(note: String) {
        val label = if (activeContext == CONTEXT_A) "A" else "B"
        status.text = "Akun $label • contextId=$activeContext • $note\n$currentUrl"
    }

    private fun showPopup(contextId: String): GeckoSession {
        closePopup()
        val popup = GeckoSession(GeckoSessionSettings.Builder().contextId(contextId).build()).apply {
            navigationDelegate = NavDelegate(contextId)
            progressDelegate = ProgressDelegate(contextId)
            contentDelegate = ContentDelegate(contextId)
        }
        popupSession = popup
        val overlay = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        val popupView = GeckoView(this)
        overlay.addView(
            popupView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val close = Button(this).apply {
            text = "Tutup Popup"
            setOnClickListener { closePopup() }
        }
        overlay.addView(
            close,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            )
        )
        popupOverlay = overlay
        addContentView(
            overlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        popupView.post {
            popupView.setSession(popup)
            popup.open(runtime!!)
            Log.i(TAG, "popup open contextId=$contextId")
        }
        updateStatus("popup dibuka (contextId sama)")
        return popup
    }

    private fun closePopup() {
        popupOverlay?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        popupOverlay = null
        popupSession?.close()
        popupSession = null
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (popupOverlay != null) {
            closePopup()
            return
        }
        activeSession().goBack()
    }

    inner class NavDelegate(private val contextId: String) :
        GeckoSession.NavigationDelegate {
        override fun onLocationChange(
            session: GeckoSession,
            url: String?,
            perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
            hasUserGesture: Boolean
        ) {
            Log.i(TAG, "onLocationChange contextId=$contextId url=$url")
            if (contextId == activeContext && url != null) {
                currentUrl = url
                updateStatus("dimuat")
            }
        }

        override fun onNewSession(
            session: GeckoSession,
            uri: String
        ): GeckoResult<GeckoSession> {
            Log.i(TAG, "onNewSession popup contextId=$contextId uri=$uri")
            return GeckoResult.fromValue(showPopup(contextId))
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny> =
            GeckoResult.fromValue(AllowOrDeny.ALLOW)

        override fun onLoadError(
            session: GeckoSession,
            uri: String?,
            error: WebRequestError
        ): GeckoResult<String>? {
            Log.e(
                TAG,
                "onLoadError contextId=$contextId uri=$uri " +
                    "category=${error.category} code=${error.code}"
            )
            if (contextId == activeContext) {
                runOnUiThread {
                    showError(
                        "Gagal memuat halaman.\n$uri\n" +
                            "Kategori error: ${error.category}, kode: ${error.code}\n" +
                            "Periksa koneksi/VPN, lalu Coba Lagi."
                    )
                    updateStatus("gagal dimuat (lihat pesan error)")
                }
            }
            return null
        }
    }

    inner class ProgressDelegate(private val contextId: String) :
        GeckoSession.ProgressDelegate {
        override fun onPageStart(session: GeckoSession, url: String) {
            Log.i(TAG, "onPageStart contextId=$contextId url=$url")
            if (contextId == activeContext) {
                showLoading("Memuat $url …")
                updateStatus("memuat…")
            }
        }

        override fun onProgressChange(session: GeckoSession, progress: Int) {
            if (contextId == activeContext && loadingOverlay.visibility == View.VISIBLE) {
                loadingText.text = "Memuat… $progress%"
            }
        }

        override fun onPageStop(session: GeckoSession, success: Boolean) {
            Log.i(TAG, "onPageStop contextId=$contextId success=$success")
            if (contextId == activeContext) {
                if (success) {
                    hideLoading()
                    updateStatus("selesai dimuat")
                } else if (errorOverlay.visibility != View.VISIBLE) {
                    showError("Halaman gagal dimuat.\n$lastRequestedUrl\nCoba lagi atau tes HTTPS sederhana.")
                    updateStatus("gagal dimuat")
                }
            }
        }
    }

    inner class ContentDelegate(private val contextId: String) :
        GeckoSession.ContentDelegate {
        override fun onFirstContentfulPaint(session: GeckoSession) {
            Log.i(TAG, "onFirstContentfulPaint contextId=$contextId")
            if (contextId == activeContext) hideLoading()
        }

        override fun onTitleChange(session: GeckoSession, title: String?) {
            if (contextId == activeContext && !title.isNullOrBlank()) {
                updateStatus("judul: $title")
            }
        }

        override fun onCloseRequest(session: GeckoSession) {
            if (session === popupSession) closePopup()
        }

        override fun onCrash(session: GeckoSession) {
            Log.e(TAG, "onCrash contextId=$contextId")
            if (contextId == activeContext) {
                showError("Sesi browser crash. Tekan Coba Lagi.")
                updateStatus("sesi crash")
            }
        }

        override fun onKill(session: GeckoSession) {
            Log.e(TAG, "onKill contextId=$contextId")
            if (contextId == activeContext) {
                showError("Sesi browser dihentikan sistem (memori). Tekan Coba Lagi.")
                updateStatus("sesi dihentikan sistem")
            }
        }
    }
}
