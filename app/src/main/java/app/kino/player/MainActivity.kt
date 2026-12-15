package app.kino.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var adapter: VideoAdapter
    private lateinit var list: RecyclerView
    private lateinit var count: TextView
    private lateinit var empty: TextView
    private lateinit var search: EditText
    private lateinit var tabs: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences
    private var allVideos: List<VideoItem> = emptyList()
    private var selectedTab = "All"
    private var selectedFolder: String? = null
    private var sortMode = "newest"
    private var gridMode = true
    private val requestCode = 71
    private val ink = 0xFF14213D.toInt()
    private val muted = 0xFF7B879B.toInt()
    private val blue = 0xFF527CCB.toInt()
    private val canvas = 0xFFF4F6FA.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("kino", MODE_PRIVATE)
        sortMode = prefs.getString("sort_mode", "newest") ?: "newest"
        window.statusBarColor = canvas
        window.navigationBarColor = canvas
        if (android.os.Build.VERSION.SDK_INT >= 23) window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        buildUi()
        if (hasPermission()) loadVideos() else requestPermission()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(canvas)
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        brand.addView(TextView(this).apply {
            text = "kino"; textSize = 31f; letterSpacing = -.035f; setTextColor(ink)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        })
        brand.addView(TextView(this).apply { text = "YOUR PERSONAL CINEMA"; textSize = 8f; letterSpacing = .2f; setTextColor(muted) })
        top.addView(brand, LinearLayout.LayoutParams(0, dp(58), 1f))
        top.addView(iconButton("↻") { if (hasPermission()) loadVideos() else requestPermission() })
        top.addView(iconButton("⇅") { showSortMenu() })
        top.addView(iconButton(if (gridMode) "☷" else "▦") {
            gridMode = !gridMode; list.layoutManager = layoutManager(); render()
        })
        root.addView(top)

        val hero = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF203D79.toInt(), 0xFF4779C8.toInt(), 0xFF9DC9E9.toInt())).apply { cornerRadius = dp(28).toFloat() }
            elevation = dp(4).toFloat()
        }
        val heroText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(21), dp(18), dp(18), dp(17)) }
        heroText.addView(TextView(this).apply { text = "YOUR PRIVATE CINEMA"; textSize = 9f; letterSpacing = .2f; setTextColor(0xFFD6E7FF.toInt()) })
        heroText.addView(TextView(this).apply {
            text = "Every story,\nready to play."; textSize = 27f; setTextColor(-1)
            typeface = Typeface.create("sans-serif", Typeface.BOLD); setPadding(0, dp(6), 0, dp(7))
        })
        count = TextView(this).apply { text = "A beautiful home for everything you watch."; textSize = 11f; setTextColor(0xFFE5F0FF.toInt()) }
        heroText.addView(count)
        hero.addView(heroText)
        root.addView(hero, LinearLayout.LayoutParams(-1, dp(158)).apply { topMargin = dp(10); bottomMargin = dp(17) })

        val searchWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; background = rounded(-1, 17); elevation = dp(1).toFloat()
            setPadding(dp(14), 0, dp(10), 0)
        }
        searchWrap.addView(TextView(this).apply { text = "⌕"; textSize = 25f; setTextColor(muted) })
        search = EditText(this).apply {
            hint = "Search videos or folders"; textSize = 13f; setSingleLine(true)
            setTextColor(ink); setHintTextColor(0xFF9AA6BA.toInt()); background = null
            setPadding(dp(9), 0, dp(5), 0)
        }
        searchWrap.addView(search, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(searchWrap, LinearLayout.LayoutParams(-1, dp(49)).apply { bottomMargin = dp(13) })

        tabs = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        listOf("All", "Folders", "Favorites", "Recent").forEach { label ->
            val b = TextView(this).apply {
                text = label; textSize = 11f; gravity = Gravity.CENTER; setPadding(dp(7), dp(8), dp(7), dp(8))
                setOnClickListener { selectedTab = label; selectedFolder = null; updateTabs(); render() }
            }
            b.tag = label
            tabs.addView(b, LinearLayout.LayoutParams(0, dp(37), 1f))
        }
        root.addView(tabs)

        val section = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(7), 0, dp(5)) }
        section.addView(TextView(this).apply {
            text = "YOUR LIBRARY"; textSize = 10f; letterSpacing = .17f; setTextColor(muted)
            typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, dp(29), 1f))
        section.addView(TextView(this).apply {
            text = "ON THIS DEVICE"; textSize = 8f; letterSpacing = .12f; setTextColor(0xFF6383B8.toInt())
            background = rounded(0xFFE5EDFA.toInt(), 20); setPadding(dp(9), dp(5), dp(9), dp(5))
        })
        root.addView(section)

        list = RecyclerView(this).apply {
            layoutManager = layoutManager(); clipToPadding = false; setPadding(0, dp(3), 0, dp(14))
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        adapter = VideoAdapter(this, ::play, { isFavorite(it) }, ::toggleFavorite, gridMode)
        list.adapter = adapter
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        empty = TextView(this).apply {
            text = "Your cinema is waiting.\nVideos stored on this phone will appear here."
            gravity = Gravity.CENTER; textSize = 13f; setTextColor(muted); visibility = View.GONE
        }
        root.addView(empty, LinearLayout.LayoutParams(-1, dp(105)))
        val bottom = LinearLayout(this).apply {
            gravity = Gravity.CENTER; setPadding(dp(4), dp(6), dp(4), dp(10))
            background = rounded(-1, 22); elevation = dp(3).toFloat()
        }
        listOf("⌂\nHome", "▦\nLibrary", "▤\nFolders", "⚙\nSettings").forEachIndexed { i, label ->
            val b = TextView(this).apply {
                text = label; gravity = Gravity.CENTER; textSize = 10f; setLineSpacing(0f, .9f)
                setTextColor(if (i == 1) blue else muted)
                setOnClickListener { when (i) {
                    0, 1 -> { selectedTab = "All"; selectedFolder = null; updateTabs(); render() }
                    2 -> { selectedTab = "Folders"; selectedFolder = null; updateTabs(); render() }
                    3 -> showSettings()
                } }
            }
            bottom.addView(b, LinearLayout.LayoutParams(0, dp(43), 1f))
        }
        root.addView(bottom, LinearLayout.LayoutParams(-1, dp(55)).apply { topMargin = dp(5); bottomMargin = dp(5) })
        setContentView(root)
        updateTabs()
        search.addTextChangedListener(SimpleTextWatcher { render() })
    }

    private fun layoutManager(): RecyclerView.LayoutManager =
        if (gridMode) GridLayoutManager(this, 2) else LinearLayoutManager(this)

    private fun updateTabs() {
        if (!::tabs.isInitialized) return
        for (i in 0 until tabs.childCount) {
            val v = tabs.getChildAt(i) as TextView
            val active = v.tag == selectedTab
            v.setTextColor(if (active) -1 else muted)
            v.background = rounded(if (active) ink else 0x00000000, 16)
        }
    }

    private fun hasPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    private fun requestPermission() = ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), requestCode)

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == this.requestCode && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) loadVideos()
        else if (::empty.isInitialized) { empty.visibility = View.VISIBLE; empty.text = "Allow storage access to find videos saved on your phone." }
    }

    override fun onResume() {
        super.onResume()
        if (::adapter.isInitialized && hasPermission()) loadVideos()
    }

    private fun loadVideos() {
        val result = mutableListOf<VideoItem>()
        val projection = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.DATA)
        try {
            contentResolver.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection, null, null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { c ->
                val id = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val title = c.getColumnIndex(MediaStore.Video.Media.TITLE)
                val display = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val duration = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                val size = c.getColumnIndex(MediaStore.Video.Media.SIZE)
                val date = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val data = c.getColumnIndex(MediaStore.Video.Media.DATA)
                while (c.moveToNext()) {
                    val videoId = c.getLong(id)
                    val name = (if (title >= 0) c.getString(title) else null)?.takeIf { it.isNotBlank() }
                        ?: (if (display >= 0) c.getString(display) else null) ?: "Video $videoId"
                    val path = if (data >= 0) c.getString(data) else null
                    val folder = path?.substringBeforeLast('/', "Videos")?.substringAfterLast('/') ?: "Videos"
                    val uri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, videoId.toString()).toString()
                    result.add(VideoItem(videoId, uri, name, folder,
                        if (duration >= 0) c.getLong(duration) else 0,
                        if (size >= 0) c.getLong(size) else 0,
                        if (date >= 0) c.getLong(date) else 0))
                }
            }
        } catch (_: SecurityException) { requestPermission(); return } catch (_: Exception) { }
        allVideos = result
        render()
    }

    private fun render() {
        if (!::adapter.isInitialized) return
        val q = search.text.toString().trim().lowercase(Locale.getDefault())
        var shown = allVideos.filter {
            it.title.lowercase(Locale.getDefault()).contains(q) || it.folder.lowercase(Locale.getDefault()).contains(q)
        }
        shown = when (selectedTab) {
            "Favorites" -> shown.filter { isFavorite(it.uri) }
            "Recent" -> shown.filter { prefs.getLong("recent_${it.uri}", 0) > 0 }
                .sortedByDescending { prefs.getLong("recent_${it.uri}", 0) }
            "Folders" -> if (selectedFolder == null) shown.distinctBy { it.folder }.map { folder ->
                VideoItem(-1, "folder:${folder.folder}", folder.folder,
                    "${shown.count { it.folder == folder.folder }} videos", 0, 0, 0)
            } else shown.filter { it.folder == selectedFolder }
            else -> shown
        }
        if (selectedTab != "Recent") {
            shown = when (sortMode) {
                "oldest" -> shown.sortedBy { it.dateAdded }
                "name_az" -> shown.sortedBy { it.title.lowercase(Locale.getDefault()) }
                "name_za" -> shown.sortedByDescending { it.title.lowercase(Locale.getDefault()) }
                "largest" -> shown.sortedByDescending { it.size }
                "smallest" -> shown.sortedBy { it.size }
                "longest" -> shown.sortedByDescending { it.duration }
                "shortest" -> shown.sortedBy { it.duration }
                else -> shown.sortedByDescending { it.dateAdded }
            }
        }
        adapter.setGridMode(gridMode)
        adapter.submit(shown)
        count.text = "${allVideos.size} videos  ·  ${allVideos.map { it.folder }.distinct().size} folders"
        empty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        empty.text = when {
            allVideos.isEmpty() -> "Your cinema is waiting.\nVideos stored on this phone will appear here."
            selectedTab == "Favorites" -> "No favorites yet.\nTap the heart on a video to save it here."
            else -> "Nothing to show here. Try another search or section."
        }
    }

    private fun play(item: VideoItem) {
        if (item.uri.startsWith("folder:")) { selectedFolder = item.title; render(); return }
        prefs.edit().putLong("recent_${item.uri}", System.currentTimeMillis()).apply()
        startActivity(Intent(this, PlayerActivity::class.java)
            .putExtra("uri", item.uri).putExtra("title", item.title)
            .putExtra("position", prefs.getLong("pos_${item.uri}", 0)))
    }

    private fun isFavorite(uri: String) = prefs.getBoolean("fav_$uri", false)
    private fun toggleFavorite(item: VideoItem) {
        prefs.edit().putBoolean("fav_${item.uri}", !isFavorite(item.uri)).apply()
        render()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (selectedTab == "Folders" && selectedFolder != null) { selectedFolder = null; render() }
        else if (selectedTab != "All") { selectedTab = "All"; selectedFolder = null; updateTabs(); render() }
        else super.onBackPressed()
    }

    private fun showSettings() {
        val options = arrayOf("Sort videos", "Refresh video library", "Clear playback history", "About Kino")
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Kino settings").setItems(options) { _, which ->
            when (which) {
                0 -> showSortMenu()
                1 -> loadVideos()
                2 -> {
                    prefs.all.keys.filter { it.startsWith("recent_") || it.startsWith("pos_") }
                        .forEach { prefs.edit().remove(it).apply() }
                    Toast.makeText(this, "Playback history cleared", Toast.LENGTH_SHORT).show()
                }
                3 -> androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Kino · 1.0.0")
                    .setMessage("A private, local-first video player for Android 6 and newer. Your videos are never uploaded; your library and viewing history stay on this device.")
                    .setPositiveButton("Done", null).show()
            }
        }.setNegativeButton("Close", null).show()
    }

    private fun showSortMenu() {
        val labels = arrayOf(
            "Newest first", "Oldest first", "Name · A to Z", "Name · Z to A",
            "Largest files first", "Smallest files first", "Longest videos first", "Shortest videos first"
        )
        val modes = arrayOf("newest", "oldest", "name_az", "name_za", "largest", "smallest", "longest", "shortest")
        val selected = modes.indexOf(sortMode).coerceAtLeast(0)
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Sort videos")
            .setSingleChoiceItems(labels, selected) { dialog, which ->
                sortMode = modes[which]
                prefs.edit().putString("sort_mode", sortMode).apply()
                render()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun iconButton(label: String, action: () -> Unit) = TextView(this).apply {
        text = label; textSize = 19f; gravity = Gravity.CENTER; setTextColor(ink); background = rounded(-1, 15)
        layoutParams = LinearLayout.LayoutParams(dp(39), dp(39)).apply { leftMargin = dp(6) }
        setOnClickListener { action() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
}
class SimpleTextWatcher(private val changed: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed(s?.toString().orEmpty()) }
    override fun afterTextChanged(s: android.text.Editable?) {}
}
