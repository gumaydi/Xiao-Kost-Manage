package id.xiaosystems.kostmanage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.xiaosystems.kostmanage.core.ui.theme.KostBahagiaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#087EC1"))
        )
        val container = (application as KostBahagiaApp).container
        setContent {
            KostBahagiaTheme {
                KostBahagiaRoot(container = container)
            }
        }
    }
}
