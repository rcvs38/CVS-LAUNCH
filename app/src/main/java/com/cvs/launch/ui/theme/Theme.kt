package com.cvs.launch.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object Cvs {
    val Cyan = Color(0xFF38E4F2)
    val CyanLight = Color(0xFF7CF2FB)
    val CyanDeep = Color(0xFF19B9C8)
    val Emerald = Color(0xFF0B533B)
    val EmeraldMid = Color(0xFF0E6A4B)
    val EmeraldLight = Color(0xFF16855F)
    val EmeraldDark = Color(0xFF05291F)
    val Black = Color(0xFF050807)
    val GlossyBlack = Color(0xFF101615)
    val White = Color(0xFFF2FFFA)
    val Mint = Color(0xFF9DFFE0)
    val MintDim = Color(0xFF6FD9BC)
    val TextDim = Color(0xFFBCE9D9)
    val Danger = Color(0xFFFF5C5C)
    val Amber = Color(0xFFFFD166)
    val AmberDeep = Color(0xFFE8B000)
    val Sky = Color(0xFFBFF8FF)

    val PanelBrush = Brush.linearGradient(
        colors = listOf(EmeraldLight, Emerald, EmeraldDark),
        start = Offset(0f, 0f),
        end = Offset(900f, 900f)
    )

    val ButtonBrush = Brush.verticalGradient(
        colors = listOf(Color(0xFF1B8C67), Color(0xFF0B533B), Color(0xFF073628))
    )

    val ButtonBrushDark = Brush.verticalGradient(
        colors = listOf(Color(0xFF1A211F), Color(0xFF0D1510))
    )

    val BorderBrush = Brush.linearGradient(
        colors = listOf(Black, Color(0xFF2A322F), Black)
    )

    val BackgroundBrush = Brush.verticalGradient(
        colors = listOf(CyanLight, Cyan, CyanDeep)
    )
}

@Composable
fun CvsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cvs.Mint,
            onPrimary = Cvs.Black,
            secondary = Cvs.Cyan,
            background = Cvs.Cyan,
            surface = Cvs.Emerald,
            onSurface = Cvs.White,
            onBackground = Cvs.Black,
            error = Cvs.Danger
        ),
        typography = Typography(),
        content = content
    )
}

/**
 * Glossy dark-emerald surface with a crisp glossy-black frame.
 * The black outline is part of the panel itself, so every button and panel
 * in the launcher gets the requested edge treatment.
 */
fun Modifier.glossySurface(
    corner: Dp = 18.dp,
    fill: Brush = Cvs.ButtonBrush
): Modifier = this
    .clip(RoundedCornerShape(corner))
    .background(fill)
    .border(2.dp, Cvs.BorderBrush, RoundedCornerShape(corner))
    .drawWithContent {
        drawContent()
        val radius = CornerRadius(corner.toPx(), corner.toPx())
        // inner top gloss
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.20f),
                0.45f to Color.Transparent
            ),
            topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
            size = Size(size.width - 3.dp.toPx(), size.height * 0.46f),
            cornerRadius = CornerRadius(
                (corner.toPx() - 2.dp.toPx()).coerceAtLeast(0f),
                (corner.toPx() - 2.dp.toPx()).coerceAtLeast(0f)
            )
        )
        // subtle inner white rim
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.16f),
                1f to Color.Transparent
            ),
            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
            size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
            cornerRadius = CornerRadius(
                (corner.toPx() - 2.dp.toPx()).coerceAtLeast(0f),
                (corner.toPx() - 2.dp.toPx()).coerceAtLeast(0f)
            ),
            style = Stroke(width = 1.dp.toPx())
        )
        // thin glossy black outer edge for extra contrast
        drawRoundRect(
            color = Cvs.GlossyBlack,
            topLeft = Offset(0f, 0f),
            size = size,
            cornerRadius = radius,
            style = Stroke(width = 1.dp.toPx())
        )
    }

@Composable
fun GlossyPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 20.dp,
    fill: Brush = Cvs.PanelBrush,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .glossySurface(corner, fill)
            .padding(contentPadding),
        content = content
    )
}
