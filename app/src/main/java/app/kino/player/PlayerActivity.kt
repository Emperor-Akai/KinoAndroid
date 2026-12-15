package app.kino.player

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

@UnstableApi
class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var speedButton: TextView
    private lateinit var lockButton: TextView
    private lateinit var chromeTop: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences
    private var uriString = ""
    private var titleText = "Video"
    private var startPosition = 0L
    private var locked = false
    private var resumeAfterPicker = false
    private val saveHandler = Handler(Looper.getMainLooper())
    private val savePositionTask = object : Runnable {
        override fun run() {
            savePosition()
            if (!isFinishing && player != null) saveHandler.postDelayed(this, 900)
        }
    }

    private val subtitlePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attachSubtitle(uri)
        resumeAfterPicker = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uriString = intent.getStringExtra("uri") ?: ""
        titleText = intent.getStringExtra("title") ?: "Video"
        startPosition = intent.getLongExtra("position", 0L)
        prefs = getSharedPreferences("kino", MODE_PRIVATE)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        enterImmersivePlayback()
        buildPlayerUi()
        initializePlayer()
    }

    private fun buildPlayerUi() {
        val root = FrameLayout(this).apply { setBackgroundColor(0xFF05080F.toInt()) }
        playerView = PlayerView(this).apply {
            useController = true
            controllerShowTimeoutMs = 3200
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setShutterBackgroundColor(0xFF05080F.toInt())
        }
        root.addView(playerView, FrameLayout.LayoutParams(-1, -1))

        chromeTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = android.graphics.drawable.GradientDrawable().apply {
                orientation = android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM
                colors = intArrayOf(0xB9000000.toInt(), 0x00000000)
            }
        }
        val back = TextView(this).apply {
            text = "‹"; textSize = 34f; setTextColor(-1); gravity = Gravity.CENTER
            setOnClickListener { finish() }
        }
        chromeTop.addView(back, LinearLayout.LayoutParams(dp(42), dp(48)))
        val title = TextView(this).apply {
            text = titleText; textSize = 13f; setTextColor(-1); maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
        }
        title.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        chromeTop.addView(title, LinearLayout.LayoutParams(0, dp(48), 1f))
        speedButton = TextView(this).apply {
            text = "1.0×"; textSize = 13f; setTextColor(-1); gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { showSpeedMenu() }
        }
        chromeTop.addView(speedButton)
        val subtitle = TextView(this).apply {
            text = "CC"; textSize = 13f; setTextColor(-1); gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener {
                resumeAfterPicker = player?.isPlaying == true
                subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/octet-stream"))
            }
        }
        chromeTop.addView(subtitle)
        val full = TextView(this).apply {
            text = "⛶"; textSize = 21f; setTextColor(-1); gravity = Gravity.CENTER
            setOnClickListener {
                requestedOrientation = if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
        }
        chromeTop.addView(full, LinearLayout.LayoutParams(dp(42), dp(48)))
        root.addView(chromeTop, FrameLayout.LayoutParams(-1, dp(76), Gravity.TOP))

        lockButton = TextView(this).apply {
            text = "⌑"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(-1)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xAA14213D.toInt()); cornerRadius = dp(24).toFloat()
            }
            setOnClickListener { toggleLock() }
        }
        root.addView(lockButton, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.RIGHT or Gravity.CENTER_VERTICAL)
            .apply { rightMargin = dp(16) })
        playerView.setOnLongClickListener { toggleLock(); true }
        setContentView(root)
    }

    @Suppress("DEPRECATION")
    private fun enterImmersivePlayback() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersivePlayback()
    }

    private fun initializePlayer() {
        if (uriString.isBlank()) { showError("The video location is missing."); return }
        try {
            val renderers = DefaultRenderersFactory(this)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                .setEnableDecoderFallback(true)
            player = ExoPlayer.Builder(this, renderers).build().also { exo ->
                exo.setHandleAudioBecomingNoisy(true)
                playerView.player = exo
                exo.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        showError("This video could not be decoded on this device. Try another file or a compatible MP4/H.264 video.\n\n${error.errorCodeName}")
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED) savePosition(0L)
                    }
                })
                exo.setMediaItem(MediaItem.fromUri(Uri.parse(uriString)))
                exo.prepare()
                if (startPosition > 0) exo.seekTo(startPosition)
                exo.playWhenReady = true
            }
        } catch (e: Exception) {
            showError("Kino could not open this file: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    private fun attachSubtitle(uri: Uri) {
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        catch (_: Exception) { }
        val current = player ?: return
        val subtitle = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType("application/x-subrip")
            .setLanguage("und")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val item = MediaItem.Builder().setUri(Uri.parse(uriString))
            .setSubtitleConfigurations(listOf(subtitle)).build()
        val position = current.currentPosition
        current.setMediaItem(item)
        current.prepare()
        current.seekTo(position)
        current.playWhenReady = resumeAfterPicker
        Toast.makeText(this, "Subtitle loaded", Toast.LENGTH_SHORT).show()
    }

    private fun toggleLock() {
        locked = !locked
        playerView.useController = !locked
        chromeTop.visibility = if (locked) View.GONE else View.VISIBLE
        lockButton.alpha = if (locked) 1f else .72f
        Toast.makeText(this, if (locked) "Controls locked · tap the lock to unlock" else "Controls unlocked", Toast.LENGTH_SHORT).show()
    }

    private fun showSpeedMenu() {
        val speeds = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
        val labels = speeds.map { "${it}×" }.toTypedArray()
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Playback speed")
            .setItems(labels) { _, which ->
                player?.setPlaybackSpeed(speeds[which])
                speedButton.text = labels[which]
            }.show()
    }

    private fun showError(message: String) {
        runOnUiThread {
            androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Can't play this video")
                .setMessage(message)
                .setPositiveButton("Close") { _, _ -> finish() }
                .setNegativeButton("Retry") { _, _ -> player?.prepare(); player?.play() }
                .show()
        }
    }

    private fun savePosition(position: Long = player?.currentPosition ?: 0L) {
        if (uriString.isNotBlank()) prefs.edit().putLong("pos_$uriString", position.coerceAtLeast(0L)).apply()
    }

    override fun onResume() {
        super.onResume()
        saveHandler.removeCallbacks(savePositionTask)
        saveHandler.post(savePositionTask)
    }

    override fun onPause() {
        savePosition()
        saveHandler.removeCallbacks(savePositionTask)
        if (isFinishing || !resumeAfterPicker) player?.pause()
        super.onPause()
    }

    override fun onStop() { savePosition(); saveHandler.removeCallbacks(savePositionTask); super.onStop() }

    override fun onDestroy() {
        savePosition()
        saveHandler.removeCallbacks(savePositionTask)
        playerView.player = null
        player?.release()
        player = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() { savePosition(); super.onBackPressed() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
