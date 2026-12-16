package com.dilan.liquidglass

import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ComponentName
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var island: LinearLayout
    private lateinit var islandText: TextView
    private lateinit var appGrid: GridLayout
    private lateinit var mediaTitle: TextView
    private lateinit var mediaSubtitle: TextView
    private lateinit var mediaArtwork: ImageView
    private lateinit var mediaPlay: TextView
    private var mediaController: MediaController? = null
    private var expanded = false
    private var fullTextPreview = true
    private var latestTitle = "Liquid Glass"
    private var latestText = "Notifications will appear here"
    private var latestPackage = ""
    private val notificationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            latestTitle = intent?.getStringExtra("title") ?: "Notification"
            latestText = intent?.getStringExtra("text") ?: ""
            latestPackage = intent?.getStringExtra("package") ?: ""
            updateIsland()
            island.animate().cancel()
            island.scaleX = .88f
            island.scaleY = .88f
            island.alpha = .2f
            island.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(320).start()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        window.setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        fullTextPreview = getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("full_text_preview", true)
        buildHome()
        val filter = IntentFilter(NotificationBridge.ACTION_NOTIFICATION)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(notificationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(notificationReceiver, filter)
        refreshApps()
        if (!hasNotificationAccess()) {
            island.post {
                AlertDialog.Builder(this)
                    .setTitle("Enable Liquid Glass notifications?")
                    .setMessage("Allow notification access to show incoming message previews in the expandable island. You can change this permission any time in Android Settings.")
                    .setPositiveButton("Enable") { _, _ -> requestNotificationAccess() }
                    .setNegativeButton("Not now", null)
                    .show()
            }
        }
    }

    private fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.contains(packageName)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(notificationReceiver) }
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun glassDrawable(radius: Int = 28, alpha: Int = 42): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radius).toFloat()
            setColor(Color.argb(alpha, 255, 255, 255))
            setStroke(dp(1), Color.argb(75, 255, 255, 255))
        }

    private fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }

    private fun buildHome() {
        root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(24, 35, 64), Color.rgb(76, 75, 120), Color.rgb(24, 42, 62)))
        }
        val glow = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.argb(95, 111, 191, 255), Color.TRANSPARENT))
        }
        root.addView(glow, FrameLayout.LayoutParams(-1, -1))
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(46), dp(20), dp(30))
        }
        root.addView(page, FrameLayout.LayoutParams(-1, -1))

        island = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = dp(30).toFloat()
                setColor(Color.rgb(8, 10, 17))
                setStroke(dp(1), Color.argb(110, 255, 255, 255))
            }
            setPadding(dp(18), dp(10), dp(18), dp(10))
            elevation = dp(12).toFloat()
            isClickable = true
            isFocusable = true
            setOnLongClickListener { showIslandOptions(); true }
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                expanded = !expanded
                updateIsland()
                animate().scaleX(.97f).scaleY(.97f).setDuration(90).withEndAction {
                    animate().scaleX(1f).scaleY(1f).setDuration(150).start()
                }.start()
            }
        }
        islandText = text("●   Liquid Glass", 13f, Color.WHITE, true)
        island.addView(islandText)
        val islandParams = LinearLayout.LayoutParams(dp(190), -2).apply { gravity = Gravity.CENTER_HORIZONTAL }
        page.addView(island, islandParams)

        val clock = text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), 48f, Color.WHITE, false)
        clock.setShadowLayer(18f, 0f, 4f, Color.argb(90, 0, 0, 0))
        page.addView(clock, LinearLayout.LayoutParams(-1, dp(68)).apply { topMargin = dp(24) })
        page.addView(text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 15f, Color.argb(220,255,255,255)), LinearLayout.LayoutParams(-1, dp(26)))
        buildMediaWidget(page)

        val search = TextView(this).apply {
            text = "⌕     Search apps"
            textSize = 15f
            setTextColor(Color.argb(225,255,255,255))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            background = glassDrawable(22, 48)
            setOnClickListener { showSearchDialog() }
        }
        page.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(20) })

        val scroll = ScrollView(this).apply { clipToPadding = false; isVerticalScrollBarEnabled = false }
        appGrid = GridLayout(this).apply { columnCount = 4; setPadding(0, dp(18), 0, dp(12)) }
        scroll.addView(appGrid)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = glassDrawable(30, 55)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            elevation = dp(14).toFloat()
        }
        page.addView(dock, LinearLayout.LayoutParams(-1, dp(78)).apply { topMargin = dp(10) })
        addDockItem(dock, "Phone", "☎")
        addDockItem(dock, "Messages", "●")
        addDockItem(dock, "Camera", "◉")
        addDockItem(dock, "Settings", "⚙")
        setContentView(root)
    }

    private fun updateIsland() {
        val preview = if (latestText.isBlank()) latestTitle else "$latestTitle  ·  $latestText"
        islandText.text = if (expanded) "●   $latestTitle\n$latestText\n\nTap to collapse" else "●   " + preview.take(42)
        islandText.maxLines = if (expanded) { if (fullTextPreview) 20 else 4 } else 1
        islandText.textSize = if (expanded) 13f else 12f
        island.setPadding(dp(18), dp(if (expanded) 15 else 10), dp(18), dp(if (expanded) 15 else 10))
        val params = island.layoutParams
        params.width = if (expanded) dp(310) else dp(190)
        island.layoutParams = params
    }

    private fun refreshApps() {
        appGrid.removeAllViews()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
        appGrid.columnCount = 4
        val cellWidth = (resources.displayMetrics.widthPixels - dp(40)) / 4
        apps.forEach { info ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(10), dp(3), dp(10))
                isClickable = true
                isFocusable = true
                background = android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(Color.argb(45,255,255,255)),
                    null, null)
                setOnClickListener { openApp(info.activityInfo.packageName) }
                setOnLongClickListener {
                    val launch = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${info.activityInfo.packageName}"))
                    startActivity(launch)
                    true
                }
            }
            val icon = ImageView(this).apply {
                setImageDrawable(info.loadIcon(packageManager))
                scaleType = ImageView.ScaleType.FIT_CENTER
                elevation = dp(5).toFloat()
            }
            cell.addView(icon, LinearLayout.LayoutParams(dp(54), dp(54)))
            val label = text(info.loadLabel(packageManager).toString(), 11f, Color.WHITE)
            label.maxLines = 1
            label.ellipsize = android.text.TextUtils.TruncateAt.END
            cell.addView(label, LinearLayout.LayoutParams(-1, dp(24)).apply { topMargin = dp(5) })
            appGrid.addView(cell, GridLayout.LayoutParams().apply {
                width = cellWidth
                height = dp(100)
                setGravity(Gravity.CENTER)
            })
        }
        if (apps.isEmpty()) Toast.makeText(this, "No launchable apps found", Toast.LENGTH_SHORT).show()
    }

    private fun openApp(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
        try {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        } catch (_: Exception) {
            Toast.makeText(this, "Couldn't open this app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addDockItem(dock: LinearLayout, label: String, glyph: String) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val target = packageManager.queryIntentActivities(intent, 0)
                    .firstOrNull { it.loadLabel(packageManager).toString().contains(label, true) }
                if (target != null) openApp(target.activityInfo.packageName)
                else if (label == "Settings") startActivity(Intent(Settings.ACTION_SETTINGS))
                else Toast.makeText(this@MainActivity, "$label app not found", Toast.LENGTH_SHORT).show()
            }
        }
        item.addView(text(glyph, 24f), LinearLayout.LayoutParams(-1, dp(35)))
        item.addView(text(label, 10f), LinearLayout.LayoutParams(-1, dp(20)))
        dock.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
    }

    private fun showSearchDialog() {
        val input = android.widget.EditText(this).apply { hint = "Type an app name" }
        AlertDialog.Builder(this).setTitle("Search apps").setView(input)
            .setPositiveButton("Search") { _, _ ->
                val query = input.text.toString().trim()
                val found = (0 until appGrid.childCount).map { appGrid.getChildAt(it) }
                    .firstOrNull { (it as? LinearLayout)?.let { cell ->
                        (cell.getChildAt(1) as? TextView)?.text?.contains(query, true) == true
                    } == true }
                if (found != null) found.performClick()
                else Toast.makeText(this, "No matching app on this page", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showIslandOptions() {
        val choices = arrayOf(
            if (fullTextPreview) "Use compact notification previews" else "Show full notification text",
            "Manage notification access"
        )
        AlertDialog.Builder(this)
            .setTitle("Liquid Island settings")
            .setItems(choices) { _, which ->
                if (which == 0) {
                    fullTextPreview = !fullTextPreview
                    getSharedPreferences("launcher", MODE_PRIVATE).edit()
                        .putBoolean("full_text_preview", fullTextPreview).apply()
                    updateIsland()
                } else requestNotificationAccess()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun requestNotificationAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    override fun onResume() {
        super.onResume()
        if (::appGrid.isInitialized) refreshApps()
        if (::mediaTitle.isInitialized) refreshMediaWidget()
    }

    private fun buildMediaWidget(page: LinearLayout) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDrawable(24, 62)
            setPadding(dp(12), dp(10), dp(8), dp(10))
            elevation = dp(5).toFloat()
        }
        mediaArtwork = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_media_play)
            setColorFilter(Color.WHITE)
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.argb(65,255,255,255)) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        card.addView(mediaArtwork, LinearLayout.LayoutParams(dp(50), dp(50)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        mediaTitle = TextView(this).apply { text = "Nothing playing"; textSize = 13f; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        mediaSubtitle = TextView(this).apply { text = "Play music in any app"; textSize = 11f; setTextColor(Color.argb(190,255,255,255)); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        info.addView(mediaTitle); info.addView(mediaSubtitle)
        card.addView(info, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(10); rightMargin = dp(3) })
        val previous = text("‹", 27f).apply { setOnClickListener { mediaController?.transportControls?.skipToPrevious(); postDelayed({ refreshMediaWidget() }, 250) } }
        mediaPlay = text("▶", 18f, Color.WHITE, true).apply {
            setOnClickListener {
                val controller = mediaController
                if (controller == null) openMusicApp() else {
                    if (controller.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING) controller.transportControls.pause()
                    else controller.transportControls.play()
                    postDelayed({ refreshMediaWidget() }, 250)
                }
            }
        }
        val next = text("›", 27f).apply { setOnClickListener { mediaController?.transportControls?.skipToNext(); postDelayed({ refreshMediaWidget() }, 250) } }
        listOf(previous, mediaPlay, next).forEach { card.addView(it, LinearLayout.LayoutParams(dp(30), dp(44))) }
        card.setOnClickListener {
            val pkg = mediaController?.packageName
            val launch = if (pkg == null) null else packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) startActivity(launch) else openMusicApp()
        }
        page.addView(card, LinearLayout.LayoutParams(-1, dp(74)).apply { topMargin = dp(10) })
    }

    private fun refreshMediaWidget() {
        if (!::mediaTitle.isInitialized) return
        if (!hasNotificationAccess()) {
            mediaController = null
            mediaTitle.text = "Music player"
            mediaSubtitle.text = "Enable notification access to connect"
            mediaPlay.text = "▶"
            mediaArtwork.setImageResource(android.R.drawable.ic_media_play)
            return
        }
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(this, NotificationBridge::class.java))
            val controller = sessions.firstOrNull { it.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
            mediaController = controller
            if (controller == null) {
                mediaTitle.text = "Nothing playing"; mediaSubtitle.text = "Play music in any app"; mediaPlay.text = "▶"
                mediaArtwork.setImageResource(android.R.drawable.ic_media_play); return
            }
            val metadata = controller.metadata
            mediaTitle.text = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE) ?: controller.packageName
            mediaSubtitle.text = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST) ?: "Now playing"
            val playing = controller.playbackState?.state == android.media.session.PlaybackState.STATE_PLAYING
            mediaPlay.text = if (playing) "Ⅱ" else "▶"
            val art = metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART) ?: metadata?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
            if (art != null) mediaArtwork.setImageBitmap(art) else mediaArtwork.setImageResource(android.R.drawable.ic_media_play)
        } catch (_: SecurityException) {
            mediaTitle.text = "Music player"; mediaSubtitle.text = "Grant notification access in Settings"
        } catch (_: Exception) {
            mediaTitle.text = "Music player"; mediaSubtitle.text = "No active media session"
        }
    }

    private fun openMusicApp() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val target = packageManager.queryIntentActivities(intent, 0).firstOrNull {
            val label = it.loadLabel(packageManager).toString()
            label.contains("Spotify", true) || label.contains("YouTube Music", true) || label.contains("Music", true)
        }
        if (target != null) openApp(target.activityInfo.packageName)
        else Toast.makeText(this, "Start music in your preferred player", Toast.LENGTH_SHORT).show()
    }
}
