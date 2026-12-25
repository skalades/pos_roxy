package id.biz.skalades.roxy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.biz.skalades.roxy.core.design.RoxyTheme
import id.biz.skalades.roxy.ui.RoxyAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as RoxyApplication
        setContent {
            RoxyTheme {
                RoxyAppRoot(repo = app.repository)
            }
        }
    }
}
