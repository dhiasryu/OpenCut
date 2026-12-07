package id.iasryu.editor.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val colors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF06211C),
    secondary = Color(0xFFF59E0B),
    onSecondary = Color(0xFF2A1A00),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFE6EAF2),
    surface = Color(0xFF151A2E),
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1E253D),
    onSurfaceVariant = Color(0xFF9AA4BF),
)

@Composable
fun IasMotionTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)
