package com.abolfazl.accesstube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.abolfazl.accesstube.settings.AppSettings

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Usage.init(applicationContext)
        val settings = AppSettings(applicationContext)
        setContent { AccessTubeApp(settings) }
    }
}
