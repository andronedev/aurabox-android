package dev.androne.aurabox.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.androne.aurabox.R

private const val WIDE = 125f
private const val REGULAR = 100f

private fun googleSansFlex(
    weight: Int,
    width: Float,
    opticalSize: Float,
) = Font(
    resId = R.font.google_sans_flex,
    weight = FontWeight(weight),
    variationSettings =
        FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.width(width),
            FontVariation.Setting("opsz", opticalSize),
        ),
)

/** Wide and sharp: for the name of what the box shows. */
private val Display = FontFamily(googleSansFlex(650, WIDE, 72f))

private val Text =
    FontFamily(
        googleSansFlex(400, REGULAR, 18f),
        googleSansFlex(500, REGULAR, 18f),
        googleSansFlex(600, REGULAR, 18f),
    )

internal val AuraboxTypography =
    with(Typography()) {
        fun TextStyle.wide() = copy(fontFamily = Display, fontWeight = FontWeight(650), letterSpacing = (-0.02).em)

        fun TextStyle.plain(weight: Int) = copy(fontFamily = Text, fontWeight = FontWeight(weight))
        Typography(
            displayLarge = displayLarge.wide().copy(fontSize = 52.sp, lineHeight = 60.sp),
            displayMedium = displayMedium.wide(),
            displaySmall = displaySmall.wide(),
            headlineLarge = headlineLarge.wide(),
            headlineMedium = headlineMedium.wide(),
            headlineSmall = headlineSmall.wide(),
            titleLarge = titleLarge.plain(600),
            titleMedium = titleMedium.plain(600),
            titleSmall = titleSmall.plain(600),
            bodyLarge = bodyLarge.plain(400),
            bodyMedium = bodyMedium.plain(400),
            bodySmall = bodySmall.plain(400),
            labelLarge = labelLarge.plain(600),
            labelMedium = labelMedium.plain(500),
            labelSmall = labelSmall.plain(500),
        )
    }
