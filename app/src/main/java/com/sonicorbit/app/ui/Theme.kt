package com.sonicorbit.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SO {
    val Bg = Color(0xFF07080F)
    val Panel = Color(0xFF0E1018)
    val Panel2 = Color(0xFF171A2A)
    val Turq = Color(0xFF22E6D3)
    val Purple = Color(0xFF8B5CFF)
    val Text = Color(0xFFE6E8F2)
    val Muted = Color(0xFF8A90A8)
}

@Composable
fun SonicOrbitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = SO.Turq,
            onPrimary = SO.Bg,
            secondary = SO.Purple,
            background = SO.Bg,
            surface = SO.Panel,
            onSurface = SO.Text,
            onBackground = SO.Text,
            surfaceVariant = SO.Panel2,
            onSurfaceVariant = SO.Muted
        ),
        content = content
    )
}
