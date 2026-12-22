package com.kartikey.ares

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.kartikey.ares.ui.AresApp
import com.kartikey.ares.ui.AresTheme

class MainActivity : ComponentActivity() {
    private val vm: AresViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The launch screen shows the app icon's mark (see Theme.Ares.Starting).
        installSplashScreen()
        // Dark app: light status and navigation bar icons on a transparent bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent { AresTheme { AresApp(vm) } }
        if (savedInstanceState == null) receive(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    /** Text shared to Ares, or picked from a text selection's menu: Claude's plan, in practice. */
    private fun receive(intent: Intent?) {
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> null
        }?.toString()?.takeIf { it.isNotBlank() } ?: return
        vm.receiveSharedReply(text)
    }
}
