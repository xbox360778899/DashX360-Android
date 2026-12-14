package com.dashx360.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DashColors = darkColorScheme(
    primary = Color(0xFF63D471),
    background = Color(0xFF101010),
    surface = Color(0xFF181818),
    onBackground = Color(0xFFF5F5F5),
    onSurface = Color(0xFFF5F5F5)
)

@Composable
fun DashX360Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DashColors, content = content)
}
