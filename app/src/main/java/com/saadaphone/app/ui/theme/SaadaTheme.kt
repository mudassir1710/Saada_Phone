package com.saadaphone.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.saadaphone.app.R
import com.saadaphone.app.data.model.AppFontSize

/**
 * Calm, high-contrast, dignified colour palette for elderly users:
 * - Soft cool alabaster background & crisp white surfaces
 * - Consistent Deep Slate Navy primary colour
 * - Calm Deep Teal secondary accent for microphone/voice
 * - Green reserved strictly for confirm/success actions
 * - Red reserved strictly for cancel/delete actions
 */
object SaadaColors {
    val SoftBackground = Color(0xFFF0F4F8)
    val CardSurface = Color(0xFFFFFFFF)
    val MutedSurface = Color(0xFFE8EEF5)
    val TextPrimary = Color(0xFF1A1C1E)
    val TextSecondary = Color(0xFF42474E)
    val BorderSubtle = Color(0xFFC2C7CE)

    // Vibrant primary & secondary palette
    val PrimaryNavy = Color(0xFF1565C0)
    val SecondaryTeal = Color(0xFF00838F)
    val NeutralSlate = Color(0xFF5A6065)

    // Reserved semantic colors
    val ConfirmGreen = Color(0xFF2E7D32)
    val CancelRed = Color(0xFFC62828)
}

@OptIn(ExperimentalTextApi::class)
val UrduNastaliqFontFamily = FontFamily(
    Font(
        resId = R.font.noto_nastaliq_urdu,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.noto_nastaliq_urdu,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    ),
    Font(
        resId = R.font.noto_nastaliq_urdu,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    ),
    Font(
        resId = R.font.noto_nastaliq_urdu,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700))
    )
)

val LocalAppFontScale = compositionLocalOf { 1.0f }

@Composable
fun scaledSp(baseSp: Float): TextUnit = (baseSp * LocalAppFontScale.current).sp

private val SaadaColorScheme = lightColorScheme(
    primary = SaadaColors.PrimaryNavy,
    onPrimary = Color.White,
    secondary = SaadaColors.SecondaryTeal,
    onSecondary = Color.White,
    tertiary = SaadaColors.ConfirmGreen,
    onTertiary = Color.White,
    error = SaadaColors.CancelRed,
    onError = Color.White,
    background = SaadaColors.SoftBackground,
    onBackground = SaadaColors.TextPrimary,
    surface = SaadaColors.CardSurface,
    onSurface = SaadaColors.TextPrimary,
    surfaceVariant = SaadaColors.MutedSurface,
    onSurfaceVariant = SaadaColors.TextSecondary,
    outline = SaadaColors.BorderSubtle
)

private fun buildSaadaTypography(scale: Float): Typography {
    fun spScaled(base: Float) = (base * scale).sp
    // Nastaliq script requires generous line-height (~1.7x) to avoid clipping ascenders/descenders
    return Typography(
        headlineLarge = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(26f),
            lineHeight = spScaled(44f),
            fontWeight = FontWeight.Bold,
            color = SaadaColors.TextPrimary,
            textDirection = TextDirection.ContentOrRtl
        ),
        headlineMedium = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(22f),
            lineHeight = spScaled(38f),
            fontWeight = FontWeight.Bold,
            color = SaadaColors.TextPrimary,
            textDirection = TextDirection.ContentOrRtl
        ),
        titleLarge = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(19f),
            lineHeight = spScaled(33f),
            fontWeight = FontWeight.Bold,
            color = SaadaColors.TextPrimary,
            textDirection = TextDirection.ContentOrRtl
        ),
        titleMedium = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(16.5f),
            lineHeight = spScaled(29f),
            fontWeight = FontWeight.SemiBold,
            color = SaadaColors.TextPrimary,
            textDirection = TextDirection.ContentOrRtl
        ),
        bodyLarge = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(15.5f),
            lineHeight = spScaled(28f),
            fontWeight = FontWeight.Normal,
            color = SaadaColors.TextPrimary,
            textDirection = TextDirection.ContentOrRtl
        ),
        bodyMedium = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(13.5f),
            lineHeight = spScaled(24f),
            fontWeight = FontWeight.Normal,
            color = SaadaColors.TextSecondary,
            textDirection = TextDirection.ContentOrRtl
        ),
        labelLarge = TextStyle(
            fontFamily = UrduNastaliqFontFamily,
            fontSize = spScaled(16f),
            lineHeight = spScaled(28f),
            fontWeight = FontWeight.Bold,
            textDirection = TextDirection.ContentOrRtl
        )
    )
}

@Composable
fun SaadaPhoneTheme(
    fontSize: AppFontSize = AppFontSize.MEDIUM,
    content: @Composable () -> Unit
) {
    val scale = fontSize.scale
    CompositionLocalProvider(LocalAppFontScale provides scale) {
        MaterialTheme(
            colorScheme = SaadaColorScheme,
            typography = buildSaadaTypography(scale),
            content = content
        )
    }
}
