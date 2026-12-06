package com.droiddeck.launcher.ui

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.droiddeck.launcher.R

// CyberDeck look, carried over from CyberSync: one cyan accent, magenta only for alerts, flat 1dp lines,
// no glow or gradients, chamfered corners. Applies while the Cyber palette is selected; the other
// palettes keep DroidDeck's rounded look.

object CyberLook {
    /** Set by DroidDeckTheme; read at draw time by [cyber]. */
    @Volatile
    var on: Boolean = true
}

object CyberColors {
    val cyan = Color(0xFF00F0FF)
    val magenta = Color(0xFFFF2A6D)
    val void = Color(0xFF05010D)
}

/** Normal and Medium weights draw in Poppins (body); SemiBold and Bold in Chakra Petch (headings, titles, buttons). */
val CyberText = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.chakra_petch_semibold, FontWeight.SemiBold),
    Font(R.font.chakra_petch_bold, FontWeight.Bold),
)

/** Small technical readouts. */
val CyberMono = FontFamily(Font(R.font.space_mono_regular, FontWeight.Normal))

/** Space Mono for small section labels under the Cyber palette; null keeps the inherited face. */
@Composable
internal fun cyberMono(): FontFamily? = if (LocalPalette.current.id == Themes.CYBER) CyberMono else null

/**
 * A rounded shape that becomes the cyber chamfer while [CyberLook.on]: top-start and bottom-end cut by the
 * size they were rounded by (capped at 30%, so circles become slanted hexagons, not slivers); the other two go square.
 */
internal data class CyberizedShape(val base: CornerBasedShape) : Shape {
    private val cut: Shape = run {
        val lead = listOf(base.topStart, base.topEnd, base.bottomStart, base.bottomEnd).firstOrNull { it != ZERO } ?: ZERO
        val tail = listOf(base.bottomEnd, base.bottomStart).firstOrNull { it != ZERO } ?: ZERO
        CutCornerShape(topStart = Capped(lead), topEnd = ZERO, bottomEnd = Capped(tail), bottomStart = ZERO)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        (if (CyberLook.on) cut else base).createOutline(size, layoutDirection, density)

    private class Capped(private val inner: CornerSize) : CornerSize {
        override fun toPx(shapeSize: Size, density: Density): Float =
            inner.toPx(shapeSize, density).coerceAtMost(shapeSize.minDimension * 0.3f)
    }

    private companion object {
        val ZERO = CornerSize(0)
    }
}

fun CornerBasedShape.cyber(): Shape = CyberizedShape(this)

/** The chamfer as a path, for code that draws rounded rects by hand: [start] cuts the top-left corner, [end] the bottom-right. */
internal fun cyberChamfer(l: Float, t: Float, w: Float, h: Float, start: Float, end: Float): androidx.compose.ui.graphics.Path {
    val cap = minOf(w, h) * 0.3f
    val a = start.coerceIn(0f, cap)
    val b = end.coerceIn(0f, cap)
    return androidx.compose.ui.graphics.Path().apply {
        moveTo(l + a, t); lineTo(l + w, t); lineTo(l + w, t + h - b); lineTo(l + w - b, t + h); lineTo(l, t + h); lineTo(l, t + a); close()
    }
}
