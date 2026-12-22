package com.audra.music

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.audra.music.data.remote.AudraDeepLinkBus
import com.audra.music.data.update.AppUpdateInstallBus
import com.audra.music.ui.AudraApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AudraDeepLinkBus.handleIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            AudraApp()
        }
    }

    override fun onResume() {
        super.onResume()
        AppUpdateInstallBus.notifyAppResumed()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AudraDeepLinkBus.handleIntent(intent)
    }
}
