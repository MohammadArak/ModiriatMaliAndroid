package com.personal.financemanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF0F8F6F)
private val GreenDark = Color(0xFF0B6D57)
private val Mint = Color(0xFFB8F1DC)
private val SurfaceLight = Color(0xFFF7FAF8)
private val Ink = Color(0xFF18332B)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Mint,
    onPrimaryContainer = GreenDark,
    secondary = Color(0xFF55786D),
    background = SurfaceLight,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEAF2EE),
    onSurfaceVariant = Color(0xFF5B6F68),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF64D9B1),
    onPrimary = Color(0xFF00382A),
    primaryContainer = GreenDark,
    onPrimaryContainer = Color(0xFFB8F1DC),
    background = Color(0xFF0E1714),
    onBackground = Color(0xFFE4F1EC),
    surface = Color(0xFF14201C),
    onSurface = Color(0xFFE4F1EC),
    surfaceVariant = Color(0xFF22302B),
    onSurfaceVariant = Color(0xFFB9C9C2)
)

@Composable
fun FinanceManagerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = MaterialTheme.typography,
        content = content
    )
}
