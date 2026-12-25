package com.example.roulettenotify

import android.app.Activity
import android.app.NotificationManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.WebView

/** ロック画面の上にも出る、文字だけの全画面表示。画面をタップすると閉じる。 */
class RouletteActivity : Activity() {

    companion object {
        const val EXTRA_TEXT = "text"
    }

    private lateinit var web: WebView
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)      // ロック画面の上に表示
        setTurnScreenOn(true)        // 画面が消えていたら点灯
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        web = WebView(this)
        web.setBackgroundColor(Color.BLACK)
        web.settings.javaScriptEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false   // 音を自動で鳴らすため
        web.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_UP) finish()      // タップで閉じる
            true
        }
        setContentView(web)
        start()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        start()
    }

    private fun start() {
        val prefs = Prefs(this)
        val text = intent.getStringExtra(EXTRA_TEXT) ?: "ORDER_07"

        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)

        val sound = if (prefs.soundMode == 1) 1 else 0
        web.loadUrl(
            "file:///android_asset/roulette.html?text=" + Uri.encode(text) +
                "&sound=" + sound + "&vol=" + prefs.volume
        )
        playFile(prefs)

        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ finish() }, prefs.seconds * 1000L)
    }

    /** 「音声ファイル」を選んでいる場合に、そのファイルを再生する */
    private fun playFile(prefs: Prefs) {
        player?.release()
        player = null
        if (prefs.soundMode != 2 || prefs.soundUri.isEmpty()) return
        try {
            val v = prefs.volume / 100f
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, Uri.parse(prefs.soundUri))
            mp.setVolume(v, v)
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            player = null   // 読み込めなければ無音で続ける
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        web.destroy()
        super.onDestroy()
    }
}
