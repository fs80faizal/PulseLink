package com.pulselink.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF006A60), onPrimary = Color.White,
    primaryContainer = Color(0xFF9CF2DF), onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635D), background = Color(0xFFF6FAF7),
    surface = Color(0xFFF6FAF7), surfaceVariant = Color(0xFFDAE5DF),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF80D5C3), onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005047), onPrimaryContainer = Color(0xFF9CF2DF),
    secondary = Color(0xFFB1CCC4), background = Color(0xFF0E1513),
    surface = Color(0xFF0E1513), surfaceVariant = Color(0xFF3F4945),
)

@Composable
fun PulseLinkTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
