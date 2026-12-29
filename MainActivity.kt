package com.harshith.cretacockpit

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var audioManager: AudioManager

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            webViewClient = WebViewClient()
            addJavascriptInterface(CockpitBridge(), "Bridge")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(webView)
        hideSystemBars()
        startGpsSpeed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
    }

    private fun startGpsSpeed() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 101)
            return
        }
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = LocationListener { loc ->
            val kmh = loc.speed * 3.6f
            runOnUiThread {
                webView.evaluateJavascript("window.updateGPS && window.updateGPS($kmh);", null)
            }
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 1f, listener)
        } catch (_: Exception) { }
    }

    inner class CockpitBridge {
        @JavascriptInterface
        fun openApp(target: String) {
            runOnUiThread {
                val intent = when (target) {
                    "maps" -> Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q="))
                    "music" -> packageManager.getLaunchIntentForPackage("com.spotify.music")
                    "phone" -> Intent(Intent.ACTION_DIAL)
                    "apps" -> Intent(Settings.ACTION_SETTINGS)
                    else -> null
                }
                intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent != null && intent.resolveActivity(packageManager) != null) {
                    startActivity(intent)
                }
            }
        }

        @JavascriptInterface
        fun media(cmd: String) {
            val keyCode = when (cmd) {
                "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            }
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }

        @JavascriptInterface
        fun setVolume(percent: Int) {
            val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (max * percent.coerceIn(0, 100)) / 100
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }
}
