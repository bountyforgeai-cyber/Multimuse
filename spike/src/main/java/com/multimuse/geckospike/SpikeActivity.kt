package com.multimuse.geckospike

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView

/**
 * Task 012 — GeckoView technical spike (branch experiment/geckoview-spike).
 *
 * Membuktikan: satu GeckoRuntime, dua GeckoSession dengan contextId
 * berbeda (satu akun = satu contextId = satu sesi), browser internal
 * terlihat, popup login tampil sebagai overlay dengan contextId yang
 * sama, cookie/storage terisolasi antar-contextId dan persisten.
 *
 * Aplikasi tidak membaca/menyimpan cookie, token, atau password.
 * Login dilakukan pemilik sendiri di halaman resmi muse.ai.
 */
class SpikeActivity : Activity() {

    companion object {
        // Satu runtime untuk seluruh proses (rekomendasi Mozilla).
        private var runtime: GeckoRuntime? = null
        const val CONTEXT_A = "multimuse-spike-account-a"
        const val CONTEXT_B = "multimuse-spike-account-b"
        const val HOME = "https://muse.ai/"
    }

    private lateinit var geckoView: GeckoView
    private lateinit var status: TextView
    private lateinit var btnA: Button
    private lateinit var btnB: Button
    private var popupOverlay: FrameLayout? = null
    private var popupSession: GeckoSession? = null

    private val sessions = mutableMapOf<String, GeckoSession>()
    private var activeContext: String = CONTEXT_A
    private var currentUrl: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (runtime == null) runtime = GeckoRuntime.create(this)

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
        val btnHome = Button(this).apply {
            text = "Muse.ai"
            setOnClickListener { activeSession().loadUri(HOME) }
        }
        val btnBack = Button(this).apply {
            text = "Kembali"
            setOnClickListener { activeSession().goBack() }
        }
        val btnReload = Button(this).apply {
            text = "Muat Ulang"
            setOnClickListener { activeSession().reload() }
        }
        bar.addView(btnA); bar.addView(btnB); bar.addView(btnHome)
        bar.addView(btnBack); bar.addView(btnReload)
        root.addView(bar)

        // Alat bukti isolasi cookie (bukan bagian produk): set cookie
        // uji di httpbin pada context aktif, lalu cek isinya. Cookie
        // akun lain tidak boleh terlihat.
        val testBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnSet = Button(this).apply {
            text = "Set Cookie Uji"
            setOnClickListener {
                val label = if (activeContext == CONTEXT_A) "A" else "B"
                activeSession().loadUri(
                    "https://httpbin.org/cookies/set?multimuse_spike=$label"
                )
            }
        }
        val btnCheck = Button(this).apply {
            text = "Cek Cookie"
            setOnClickListener { activeSession().loadUri("https://httpbin.org/cookies") }
        }
        testBar.addView(btnSet); testBar.addView(btnCheck)
        root.addView(testBar)

        status = TextView(this).apply {
            setTextColor(Color.rgb(255, 213, 79))
            textSize = 13f
            setPadding(16, 8, 16, 8)
        }
        root.addView(status)

        geckoView = GeckoView(this)
        root.addView(
            geckoView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        setContentView(root)

        switchTo(CONTEXT_A)
    }

    private fun activeSession(): GeckoSession = sessionFor(activeContext)

    private fun sessionFor(contextId: String): GeckoSession =
        sessions.getOrPut(contextId) {
            GeckoSession(GeckoSessionSettings.Builder().contextId(contextId).build()).apply {
                navigationDelegate = NavDelegate(contextId)
                progressDelegate = ProgressDelegate(contextId)
                contentDelegate = ContentDelegate(contextId)
                open(runtime!!)
                loadUri(HOME)
            }
        }

    private fun switchTo(contextId: String) {
        activeContext = contextId
        val session = sessionFor(contextId)
        if (geckoView.session !== session) {
            geckoView.releaseSession()
            geckoView.setSession(session)
        }
        btnA.setBackgroundColor(
            if (contextId == CONTEXT_A) Color.rgb(255, 193, 7) else Color.TRANSPARENT
        )
        btnB.setBackgroundColor(
            if (contextId == CONTEXT_B) Color.rgb(255, 193, 7) else Color.TRANSPARENT
        )
        updateStatus("aktif")
    }

    private fun updateStatus(note: String) {
        val label = if (activeContext == CONTEXT_A) "A" else "B"
        status.text = "Akun $label • contextId=$activeContext • $note\n$currentUrl"
    }

    /** Popup (window.open / target=_blank) tampil sebagai overlay
     *  dengan contextId akun yang sama — tidak pernah sesi bersama. */
    private fun showPopup(contextId: String): GeckoSession {
        closePopup()
        val popup = GeckoSession(GeckoSessionSettings.Builder().contextId(contextId).build()).apply {
            navigationDelegate = NavDelegate(contextId)
            progressDelegate = ProgressDelegate(contextId)
            contentDelegate = ContentDelegate(contextId)
            open(runtime!!)
        }
        popupSession = popup
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(11, 16, 38))
        }
        val popupView = GeckoView(this)
        popupView.setSession(popup)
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
            if (contextId == activeContext && url != null) {
                currentUrl = url
                updateStatus("dimuat")
            }
        }

        override fun onNewSession(
            session: GeckoSession,
            uri: String
        ): GeckoResult<GeckoSession> {
            // Popup login Meta/FB/IG: sesi baru, contextId akun sama,
            // ditampilkan sebagai overlay yang terlihat & bisa dipakai.
            return GeckoResult.fromValue(showPopup(contextId))
        }

        override fun onLoadRequest(
            session: GeckoSession,
            request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny> =
            GeckoResult.fromValue(AllowOrDeny.ALLOW)
    }

    inner class ProgressDelegate(private val contextId: String) :
        GeckoSession.ProgressDelegate {
        override fun onPageStart(session: GeckoSession, url: String) {
            if (contextId == activeContext) updateStatus("memuat…")
        }

        override fun onPageStop(session: GeckoSession, success: Boolean) {
            if (contextId == activeContext) {
                updateStatus(if (success) "selesai dimuat" else "gagal dimuat")
            }
        }
    }

    inner class ContentDelegate(private val contextId: String) :
        GeckoSession.ContentDelegate {
        override fun onTitleChange(session: GeckoSession, title: String?) {
            if (contextId == activeContext && !title.isNullOrBlank()) {
                updateStatus("judul: $title")
            }
        }

        override fun onCloseRequest(session: GeckoSession) {
            if (session === popupSession) closePopup()
        }

        override fun onCrash(session: GeckoSession) {
            if (contextId == activeContext) updateStatus("sesi crash")
        }
    }
}
