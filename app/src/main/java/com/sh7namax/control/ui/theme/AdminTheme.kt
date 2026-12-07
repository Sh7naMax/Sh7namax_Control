package com.sh7namax.control.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Gold = Color(0xFFD4AF37)
private val Dark = Color(0xFF0A0A0A)
private val Card = Color(0xFF141414)

private val Scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color.Black,
    secondary = Gold,
    background = Dark,
    surface = Card,
    onSurface = Color(0xFFF4F0E6),
    onBackground = Color(0xFFF4F0E6),
    error = Color(0xFFCF3348)
)

@Composable
fun AdminTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
