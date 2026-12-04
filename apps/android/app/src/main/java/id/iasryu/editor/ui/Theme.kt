package id.iasryu.editor.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val colors = darkColorScheme(
    primary = Color(0xFF2F7CF6),
    onPrimary = Color.White,
    background = Color(0xFF17171B),
    surface = Color(0xFF17171B),
)

@Composable
fun IasMotionTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)
