// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * A plain Material 3 dark scheme on graphite. Two colours carry meaning and
 * nothing else does: green is the music (on, selected, go), red is the ad.
 */
object Tone {
    val Ground = Color(0xFF111315)
    val Card = Color(0xFF1C1F22)
    val CardHigh = Color(0xFF272B2F)
    val Line = Color(0xFF30353A)
    val Text = Color(0xFFECEEF0)
    val Muted = Color(0xFFA2A8AE)
    val Green = Color(0xFF22D36B)
    val OnGreen = Color(0xFF03200D)
    val GreenSoft = Color(0xFF0F3420)
    val GreenCard = Color(0xFF15261C)
    val Red = Color(0xFFFF3D50)
    val OnRed = Color(0xFF2B0006)
    val RedSoft = Color(0xFF3E1419)
}

private val Scheme = darkColorScheme(
    primary = Tone.Green,
    onPrimary = Tone.OnGreen,
    primaryContainer = Tone.GreenSoft,
    onPrimaryContainer = Tone.Green,
    secondary = Tone.Red,
    onSecondary = Tone.OnRed,
    secondaryContainer = Tone.RedSoft,
    onSecondaryContainer = Tone.Red,
    background = Tone.Ground,
    onBackground = Tone.Text,
    surface = Tone.Ground,
    onSurface = Tone.Text,
    surfaceVariant = Tone.Card,
    onSurfaceVariant = Tone.Muted,
    surfaceContainer = Tone.Card,
    surfaceContainerHigh = Tone.CardHigh,
    outline = Tone.Muted,
    outlineVariant = Tone.Line,
    error = Tone.Red,
    onError = Tone.OnRed,
)

private val Type = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.3).sp),
        displaySmall = displaySmall.copy(fontSize = 40.sp, lineHeight = 46.sp),
        titleMedium = titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.15.sp),
    )
}

/** Always dark: Still sits next to Spotify, often at night. */
@Composable
fun StillTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
}
