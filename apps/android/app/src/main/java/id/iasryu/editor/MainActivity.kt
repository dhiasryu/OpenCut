package id.iasryu.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import id.iasryu.editor.ui.IasMotionApp
import id.iasryu.editor.ui.IasMotionTheme
import id.iasryu.editor.ui.splash.SplashScreen
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            IasMotionTheme {
                Surface(Modifier.fillMaxSize()) {
                    var loading by rememberSaveable { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        if (loading) {
                            delay(1800)
                            loading = false
                        }
                    }
                    if (loading) SplashScreen() else IasMotionApp()
                }
            }
        }
    }
}
