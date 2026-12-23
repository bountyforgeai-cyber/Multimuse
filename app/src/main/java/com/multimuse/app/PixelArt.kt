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

/** Kantor virtual pixel: lantai, dinding, meja + monitor, karakter tiap akun di mejanya. */
@Composable
fun PixelOffice(accounts: List<AccountEntity>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val u = size.width / 64f
        drawRect(Color(0xFF1B2340), Offset(0f, 0f), Size(size.width, size.height * 0.55f)) // dinding
        drawRect(Color(0xFF3E2F23), Offset(0f, size.height * 0.55f), Size(size.width, size.height * 0.45f)) // lantai
        for (i in 0..7) drawRect(Color(0xFF2A3358), Offset(i * 8 * u, 2 * u), Size(6 * u, 8 * u)) // jendela
        drawRect(Color(0xFFF5C542), Offset(2 * u, 2 * u), Size(size.width - 4 * u, u / 2)) // lis emas
        val slots = maxOf(accounts.size, 1)
        accounts.forEachIndexed { i, account ->
            val deskX = (4 + i * (56f / slots)) * u
            val deskY = size.height * 0.62f
            drawRect(Color(0xFF6B4A2B), Offset(deskX, deskY), Size(10 * u, 2 * u)) // meja
            drawRect(Color(0xFF111827), Offset(deskX + 3 * u, deskY - 6 * u), Size(5 * u, 4 * u)) // monitor
            drawRect(Color(0xFF38BDF8), Offset(deskX + 3.5f * u, deskY - 5.5f * u), Size(4 * u, 3 * u))
            val c = PIXEL_CHARACTERS[account.characterIndex.mod(PIXEL_CHARACTERS.size)]
            drawPixelCharacter(c, Offset(deskX - 2 * u, deskY - 14 * u), u * 0.9f)
        }
        if (accounts.isEmpty()) {
            drawPixelCharacter(PIXEL_CHARACTERS[0], Offset(size.width / 2 - 8 * u, size.height * 0.3f), u)
        }
    }
}
