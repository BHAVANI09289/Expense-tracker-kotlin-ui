package com.swynex.expensetracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF167D55)
private val LightScheme = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    secondary = Color(0xFF4F6358),
    background = Color(0xFFF6F8F5),
    surface = Color.White,
    error = Color(0xFFB3261E)
)
private val DarkScheme = darkColorScheme(
    primary = Color(0xFF82D6A9),
    secondary = Color(0xFFB5CCBE),
    background = Color(0xFF101511),
    surface = Color(0xFF1A211C)
)

@Composable
fun ExpenseTrackerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        content = content
    )
}
