package com.droiddeck.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.droiddeck.launcher.R
import com.droiddeck.launcher.hud.WordmarkArt

@Composable
internal fun Wordmark(height: Dp, modifier: Modifier = Modifier, ink: Color = MaterialTheme.colorScheme.onBackground, ball: Color = LocalPalette.current.signal) {
    val name = stringResource(R.string.app_name)
    if (CyberLook.on) {
        CyberWordmark(name, height, modifier, ink, ball)
        return
    }
    val letters = remember { PathParser().parsePathString(WordmarkArt.LETTERS).toPath() }
    val leftHalf = remember { PathParser().parsePathString(WordmarkArt.LEFT_HALF).toPath() }
    val rightHalf = remember { PathParser().parsePathString(WordmarkArt.RIGHT_HALF).toPath() }
    Canvas(modifier.height(height).width(height * (WordmarkArt.BOX_W / WordmarkArt.BOX_H)).semantics { contentDescription = name }) {
        val k = size.height / WordmarkArt.BOX_H
        scale(k, k, Offset.Zero) {
            translate(-WordmarkArt.BOX_X, -WordmarkArt.BOX_Y) {
                drawPath(letters, ink)
                translate(239.135f, 123.36f) {
                    scale(WordmarkArt.MARK_SCALE, WordmarkArt.MARK_SCALE, Offset.Zero) {
                        translate(31.98f, 0f) {
                            drawPath(leftHalf, ink)
                            drawPath(rightHalf, ink)
                            drawCircle(ball, 55.98f, Offset(63.98f, 111.86f))
                        }
                    }
                }
            }
        }
    }
}

/** CyberSync's wordmark: a solid accent block, then the name in capitals in the display face. No glow. */
@Composable
private fun CyberWordmark(name: String, height: Dp, modifier: Modifier, ink: Color, accent: Color) {
    val size = with(LocalDensity.current) { height.toSp() }
    Row(
        modifier.height(height).semantics(mergeDescendants = true) { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(height * 0.24f).fillMaxHeight().background(accent))
        Spacer(Modifier.width(height * 0.34f))
        Text(
            name.uppercase(), color = ink, maxLines = 1, softWrap = false,
            style = TextStyle(
                fontFamily = CyberText, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size,
                letterSpacing = size * 0.06f, platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            ),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}
