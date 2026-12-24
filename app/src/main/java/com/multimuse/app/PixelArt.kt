package com.multimuse.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** Palet karakter: rambut, kulit, baju, aksen. Tiap akun beda karakter. */
data class PixelCharacter(val name: String, val hair: Color, val skin: Color, val shirt: Color, val accent: Color, val hat: Int)

val PIXEL_CHARACTERS = listOf(
    PixelCharacter("Maho", Color(0xFFF2F2F2), Color(0xFFF0C8A0), Color(0xFF23283B), Color(0xFFF5C542), 0),
    PixelCharacter("Virus", Color(0xFF8B5CF6), Color(0xFFE9D5FF), Color(0xFF3B0764), Color(0xFFC084FC), 1),
    PixelCharacter("Naga", Color(0xFF2563EB), Color(0xFFBFDBFE), Color(0xFF1E3A8A), Color(0xFFF5C542), 2),
    PixelCharacter("Bot", Color(0xFFF5C542), Color(0xFF67E8F9), Color(0xFF334155), Color(0xFF22D3EE), 3),
    PixelCharacter("Kucing", Color(0xFF1F2937), Color(0xFF374151), Color(0xFF111827), Color(0xFFA78BFA), 4),
    PixelCharacter("Hantu", Color(0xFFE5E7EB), Color(0xFFF9FAFB), Color(0xFF6B7280), Color(0xFF93C5FD), 5),
    PixelCharacter("Slime", Color(0xFF22C55E), Color(0xFFBBF7D0), Color(0xFF166534), Color(0xFFFDE68A), 6),
    PixelCharacter("Owl", Color(0xFF7C3AED), Color(0xFFFDE68A), Color(0xFF4C1D95), Color(0xFFF59E0B), 7)
)

/**
 * Sprite chibi 16x16 digambar blok per blok (pixel jelas, bukan blur/filter).
 * Baris: H rambut, S kulit, E mata, B baju, A aksen, . kosong.
 */
private val SPRITE = listOf(
    "................",
    ".....HHHHHH.....",
    "....HHHHHHHH....",
    "....HHSSSSHH....",
    "....SSSSSSSS....",
    "....SESSES......".padEnd(16, '.'),
    "....SSSSSSSS....",
    ".....SSSSSS.....",
    "....BBBBBBBB....",
    "...BBBBBBBBBB...",
    "...SBBBBBBBBS...",
    "....BBAAAABB....",
    "....BBBBBBBB....",
    "....BBB..BBB....",
    "....BB....BB....",
    "...AAA....AAA..."
)

fun DrawScope.drawPixelCharacter(c: PixelCharacter, origin: Offset, px: Float) {
    // Aksesori kepala beda per karakter (roda/antenna/tanduk/telinga/mahkota).
    when (c.hat) {
        0 -> { // roda emas Maho
            for (i in 0..7) {
                val a = i * Math.PI / 4
                drawRect(c.accent, Offset(origin.x + (7.5f + 4.5f * kotlin.math.cos(a)).toFloat() * px,
                    origin.y + (0.2f + 1.6f * kotlin.math.sin(a)).toFloat() * px), Size(px, px))
            }
        }
        1, 3 -> drawRect(c.accent, Offset(origin.x + 7 * px, origin.y - 2 * px), Size(2 * px, 2 * px))
        2 -> { drawRect(c.accent, Offset(origin.x + 3 * px, origin.y - 2 * px), Size(px, 2 * px))
               drawRect(c.accent, Offset(origin.x + 12 * px, origin.y - 2 * px), Size(px, 2 * px)) }
        4 -> { drawRect(c.hair, Offset(origin.x + 3 * px, origin.y - 2 * px), Size(2 * px, 2 * px))
               drawRect(c.hair, Offset(origin.x + 11 * px, origin.y - 2 * px), Size(2 * px, 2 * px)) }
        6 -> for (i in 0..2) drawRect(c.accent, Offset(origin.x + (5 + i * 2) * px, origin.y - 2 * px), Size(px, 2 * px))
        7 -> { drawRect(c.accent, Offset(origin.x + 4 * px, origin.y + 4 * px), Size(3 * px, px))
               drawRect(c.accent, Offset(origin.x + 9 * px, origin.y + 4 * px), Size(3 * px, px)) }
    }
    SPRITE.forEachIndexed { y, row ->
        row.forEachIndexed { x, ch ->
            val color = when (ch) {
                'H' -> c.hair; 'S' -> c.skin; 'E' -> Color(0xFFDC2626)
                'B' -> c.shirt; 'A' -> c.accent; else -> null
            }
            if (color != null) drawRect(color, Offset(origin.x + x * px, origin.y + y * px), Size(px + 0.5f, px + 0.5f))
        }
    }
}

@Composable
fun PixelCharacterView(characterIndex: Int, modifier: Modifier = Modifier) {
    val c = PIXEL_CHARACTERS[characterIndex.mod(PIXEL_CHARACTERS.size)]
    Canvas(modifier) {
        val px = size.minDimension / 18f
        drawPixelCharacter(c, Offset(px, px * 2), px)
    }
}

/**
 * Backdrop kantor virtual 16-bit (Task 007): ruangan utuh, bukan kotak-kotak.
 * Dinding panel + jendela malam berbintang dengan cahaya bulan, jam dinding,
 * rak buku, lampu gantung bercahaya, tanaman, karpet, lantai papan perspektif.
 * Semua blok pixel tegas, tanpa blur/gradien halus, statis (hemat baterai).
 */
@Composable
fun PixelOfficeBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.width / 64f
        val wallH = size.height * 0.46f
        // Dinding: panel vertikal dua nada + lis atas/bawah.
        drawRect(Color(0xFF232C52), Offset(0f, 0f), Size(size.width, wallH))
        var x = 0f
        while (x < size.width) {
            drawRect(Color(0xFF1B2340), Offset(x, 0f), Size(u, wallH)); x += 8 * u
        }
        drawRect(Color(0xFF111827), Offset(0f, 0f), Size(size.width, u))
        // Jendela besar: langit malam, bintang, bulan, siluet kota, cahaya masuk.
        for (i in 0..3) {
            val wx = i * 16 * u + 2 * u
            drawRect(Color(0xFF6B4A2B), Offset(wx - u / 2, 2 * u), Size(13 * u, 11 * u))
            drawRect(Color(0xFF0B1226), Offset(wx, 2.5f * u), Size(12 * u, 10 * u))
            drawRect(Color(0xFF1E3A5F), Offset(wx, 9 * u), Size(12 * u, 3.5f * u))
            // bintang + bulan sabit blok
            val stars = listOf(1f to 3.5f, 4f to 5f, 7f to 3.2f, 10f to 6f, 2.5f to 7f, 9f to 4.2f)
            for ((sx, sy) in stars) drawRect(Color(0xFFFDE68A),
                Offset(wx + sx * u, sy * u), Size(u / 2, u / 2))
            drawRect(Color(0xFFF5EFE0), Offset(wx + 9.5f * u, 3 * u), Size(1.6f * u, 1.6f * u))
            drawRect(Color(0xFF0B1226), Offset(wx + 10.2f * u, 2.8f * u), Size(1.4f * u, 1.4f * u))
            // siluet gedung + lampu kota
            drawRect(Color(0xFF0F172A), Offset(wx + u, 8 * u), Size(3 * u, 4.5f * u))
            drawRect(Color(0xFF0F172A), Offset(wx + 6 * u, 7 * u), Size(4 * u, 5.5f * u))
            for (j in 0..3) drawRect(Color(0xFFF5C542),
                Offset(wx + (1.6f + j * 2.4f) * u, (9 + j % 2) * u), Size(u / 2, u / 2))
            // kusen tengah
            drawRect(Color(0xFF6B4A2B), Offset(wx + 5.7f * u, 2.5f * u), Size(0.6f * u, 10 * u))
            drawRect(Color(0xFF6B4A2B), Offset(wx, 7.2f * u), Size(12 * u, 0.6f * u))
        }
        // Jam dinding + poster roda Mahoraga di sela jendela atas.
        drawRect(Color(0xFFF5EFE0), Offset(30.5f * u, 0.6f * u), Size(3 * u, 3 * u))
        drawRect(Color(0xFF111827), Offset(32 * u, 1.1f * u), Size(u / 3, 1.2f * u))
        drawRect(Color(0xFF111827), Offset(32 * u, 2.1f * u), Size(1.1f * u, u / 3))
        // Lampu gantung: kabel, kap, cahaya blok bertingkat (statis).
        for (i in 0..2) {
            val lx = (10 + i * 22) * u
            drawRect(Color(0xFF111827), Offset(lx, 0f), Size(u / 3, 1.6f * u))
            drawRect(Color(0xFFF5C542), Offset(lx - 1.4f * u, 1.6f * u), Size(3.2f * u, u))
            drawRect(Color(0xFFFFE9A8), Offset(lx - 0.7f * u, 2.6f * u), Size(1.8f * u, 0.8f * u))
            drawRect(Color(0x22F5C542), Offset(lx - 3 * u, 3.4f * u), Size(6.4f * u, 5 * u))
            drawRect(Color(0x18F5C542), Offset(lx - 5 * u, 8.4f * u), Size(10.4f * u, 5 * u))
        }
        // Rak buku + tanaman di dinding bawah jendela.
        drawRect(Color(0xFF6B4A2B), Offset(1 * u, wallH - 4.4f * u), Size(14 * u, u / 2))
        val bookColors = listOf(0xFFDC2626, 0xFF2563EB, 0xFF22C55E, 0xFFF5C542, 0xFF8B5CF6, 0xFF0EA5E9)
        bookColors.forEachIndexed { i, c ->
            drawRect(Color(c), Offset((1.6f + i * 2) * u, wallH - 7.4f * u), Size(1.4f * u, 3 * u))
        }
        drawRect(Color(0xFFB45309), Offset(size.width - 6 * u, wallH - 3.4f * u), Size(3.4f * u, 3.4f * u))
        drawRect(Color(0xFF166534), Offset(size.width - 6.6f * u, wallH - 6.4f * u), Size(4.6f * u, 3.2f * u))
        drawRect(Color(0xFF22C55E), Offset(size.width - 5.6f * u, wallH - 7.6f * u), Size(2.6f * u, 1.6f * u))
        // Lis emas pemisah dinding/lantai.
        drawRect(Color(0xFFF5C542), Offset(0f, wallH - u / 2), Size(size.width, u / 2))
        drawRect(Color(0xFF8A6238), Offset(0f, wallH), Size(size.width, u / 2))
        // Lantai papan perspektif: baris makin renggang ke bawah + sambungan.
        drawRect(Color(0xFF4A3220), Offset(0f, wallH), Size(size.width, size.height - wallH))
        var y = wallH + 2.4f * u; var gap = 2.6f * u; var row = 0
        while (y < size.height) {
            drawRect(Color(0xFF2E2118), Offset(0f, y), Size(size.width, u / 3))
            var jx = (row % 3) * 10 * u
            while (jx < size.width) {
                drawRect(Color(0xFF2E2118), Offset(jx, y - gap + u / 3), Size(u / 3, gap))
                jx += 16 * u
            }
            y += gap; gap *= 1.18f; row++
        }
        // Karpet tengah ruangan: tepi emas, pola blok.
        val rugY = size.height * 0.78f
        drawRect(Color(0xFF7F1D3A), Offset(6 * u, rugY), Size(size.width - 12 * u, size.height - rugY - u))
        drawRect(Color(0xFFF5C542), Offset(6 * u, rugY), Size(size.width - 12 * u, u / 3))
        drawRect(Color(0xFFF5C542), Offset(6 * u, size.height - u - u / 3),
            Size(size.width - 12 * u, u / 3))
        var rx = 10 * u
        while (rx < size.width - 10 * u) {
            drawRect(Color(0xFF9D2C4E), Offset(rx, rugY + 2 * u), Size(2 * u, 2 * u)); rx += 6 * u
        }
    }
}

/**
 * Satu meja kantor (Task 007): karakter chibi akun ini duduk di kursi,
 * monitor berlayar kode, keyboard, mug, tanaman kecil, bayangan lantai.
 * Karakter dibedakan palet + aksesori kepala per akun.
 */
@Composable
fun PixelDesk(characterIndex: Int, modifier: Modifier = Modifier) {
    val c = PIXEL_CHARACTERS[characterIndex.mod(PIXEL_CHARACTERS.size)]
    Canvas(modifier) {
        val u = size.width / 24f
        // Bayangan lantai + kursi di belakang karakter.
        drawRect(Color(0x55000000), Offset(2 * u, 21.4f * u), Size(20 * u, 1.4f * u))
        drawRect(Color(0xFF334155), Offset(5 * u, 6 * u), Size(8 * u, 10 * u))
        drawRect(Color(0xFF475569), Offset(5.7f * u, 6.7f * u), Size(6.6f * u, 8.6f * u))
        drawPixelCharacter(c, Offset(1.5f * u, 0.5f * u), u * 0.95f)
        // Monitor: bezel, layar editor, baris kode warna, dudukan.
        drawRect(Color(0xFF0B0F1A), Offset(13.4f * u, 7.6f * u), Size(8.6f * u, 6.4f * u))
        drawRect(Color(0xFF12314F), Offset(14.1f * u, 8.3f * u), Size(7.2f * u, 5 * u))
        val codeColors = listOf(0xFF38BDF8, 0xFFF5C542, 0xFF4ADE80, 0xFFC084FC, 0xFF38BDF8)
        codeColors.forEachIndexed { i, col ->
            drawRect(Color(col), Offset((14.7f + (i % 2) * 1.2f) * u, (8.9f + i * 0.85f) * u),
                Size((4.6f - (i % 3)) * u, 0.42f * u))
        }
        drawRect(Color(0xFF1F2937), Offset(17 * u, 14 * u), Size(1.4f * u, 1.6f * u))
        drawRect(Color(0xFF1F2937), Offset(15.4f * u, 15.6f * u), Size(4.6f * u, 0.6f * u))
        // Meja kayu: permukaan terang, tepi, laci + gagang, kaki.
        drawRect(Color(0xFF8A6238), Offset(0.6f * u, 16.2f * u), Size(22.8f * u, 1.1f * u))
        drawRect(Color(0xFF6B4A2B), Offset(0.6f * u, 17.3f * u), Size(22.8f * u, 1.6f * u))
        drawRect(Color(0xFF54381F), Offset(18.6f * u, 17.6f * u), Size(4 * u, 1.1f * u))
        drawRect(Color(0xFFF5C542), Offset(20.2f * u, 18f * u), Size(0.8f * u, 0.4f * u))
        drawRect(Color(0xFF4A3220), Offset(1.6f * u, 18.9f * u), Size(1.8f * u, 2.8f * u))
        drawRect(Color(0xFF4A3220), Offset(20.6f * u, 18.9f * u), Size(1.8f * u, 2.8f * u))
        // Keyboard emas + mug + tanaman kecil di meja.
        drawRect(Color(0xFFF5C542), Offset(8.4f * u, 15.2f * u), Size(5.4f * u, 1.1f * u))
        drawRect(Color(0xFFB45309), Offset(9 * u, 15.5f * u), Size(4.2f * u, 0.35f * u))
        drawRect(Color(0xFFDC2626), Offset(3 * u, 14.6f * u), Size(1.7f * u, 1.7f * u))
        drawRect(Color(0xFFF5EFE0), Offset(3.3f * u, 14.9f * u), Size(1.1f * u, 0.5f * u))
        drawRect(Color(0xFFB45309), Offset(21.2f * u, 15 * u), Size(1.6f * u, 1.3f * u))
        drawRect(Color(0xFF22C55E), Offset(21.1f * u, 13.7f * u), Size(1.8f * u, 1.4f * u))
    }
}
