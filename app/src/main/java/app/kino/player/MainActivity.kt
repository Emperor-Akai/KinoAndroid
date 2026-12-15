package app.kino.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var adapter: VideoAdapter
    private lateinit var list: RecyclerView
    private lateinit var empty: TextView
    private lateinit var search: EditText
    private lateinit var searchWrap: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var historyStrip: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences
    private var allVideos: List<VideoItem> = emptyList()
    private var selectedTab = "Folders"
    private var selectedFolder: String? = null
    private var sortMode = "newest"
    private var searching = false
    private val requestCode = 71
    private val io = Executors.newFixedThreadPool(2)
    private val bg = 0xFF08090D.toInt()
    private val panel = 0xFF11141C.toInt()
    private val ink = 0xFFF3F5FA.toInt()
    private val muted = 0xFF9299A8.toInt()
    private val blue = 0xFF168FE5.toInt()
    private val font = android.graphics.Typeface.create("sans-serif-condensed", 0)
    private val medium = android.graphics.Typeface.create("sans-serif-condensed", 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("kino", MODE_PRIVATE)
        sortMode = prefs.getString("sort_mode", "newest") ?: "newest"
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildUi()
        if (hasPermission()) loadVideos() else requestPermission()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = 1; setBackgroundColor(bg) }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(8), dp(14), dp(5)) }
        val menu = TextView(this).apply {
            text = "☰"; textSize = 23f; gravity = Gravity.CENTER
            setTextColor(0xFFD8D2E5.toInt()); setOnClickListener { showSettings() }
        }
        top.addView(menu, LinearLayout.LayoutParams(dp(42), dp(52)))
        val brand = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val mark = TextView(this).apply {
            text = "▶"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(0xFF100E16.toInt())
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFC5A5FF.toInt()); setStroke(dp(1), 0xFFE5D6FF.toInt()) }
        }
        brand.addView(mark, LinearLayout.LayoutParams(dp(36), dp(36)))
        brand.addView(TextView(this).apply {
            text = "kino"; textSize = 29f; letterSpacing = .015f; setTextColor(0xFFF5F0FA.toInt())
            typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD_ITALIC)
            setPadding(dp(9), 0, 0, 0)
        })
        top.addView(brand, LinearLayout.LayoutParams(0, -1, 1f))
        top.addView(actionIcon("⌕") { toggleSearch() })
        top.addView(actionIcon("☷") { showSortMenu() })
        root.addView(top)

        val historyHeader = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(21), dp(8), dp(20), dp(8)) }
        historyHeader.addView(TextView(this).apply {
            text = "History"; textSize = 21f; setTextColor(0xFFF0EAF7.toInt())
            typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        historyHeader.addView(TextView(this).apply {
            text = "RECENT"; textSize = 10f; letterSpacing = .16f; setTextColor(0xFF9B8BAF.toInt())
            typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
        })
        root.addView(historyHeader)
        val historyScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; clipToPadding = false; setPadding(dp(20), dp(1), dp(12), dp(15))
        }
        historyStrip = LinearLayout(this).apply { orientation = 0 }
        historyScroll.addView(historyStrip)
        root.addView(historyScroll, LinearLayout.LayoutParams(-1, dp(108)))

        searchWrap = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE; setPadding(dp(17), dp(1), dp(17), dp(9)) }
        search = EditText(this).apply {
            hint = "Find a video or folder"; textSize = 14f; setSingleLine(true)
            setTextColor(0xFFF5F0FA.toInt()); setHintTextColor(0xFF81798C.toInt())
            background = GradientDrawable().apply { setColor(0xFF17141F.toInt()); cornerRadius = dp(13).toFloat(); setStroke(dp(1), 0xFF30283B.toInt()) }
            setPadding(dp(15), 0, dp(15), 0); typeface = android.graphics.Typeface.create("sans-serif", 0)
        }
        searchWrap.addView(search, LinearLayout.LayoutParams(-1, dp(44)))
        root.addView(searchWrap)

        tabs = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(13), 0, dp(13), 0) }
        listOf("Folders", "Videos").forEach { label ->
            val cell = LinearLayout(this).apply {
                orientation = 1; gravity = Gravity.CENTER
                background = GradientDrawable().apply { setColor(0xFF111019.toInt()); cornerRadius = dp(12).toFloat() }
            }
            val title = TextView(this).apply {
                text = if (label == "Videos") "VIDEOS  0" else "FOLDERS"; textSize = 14f; letterSpacing = .08f
                typeface = android.graphics.Typeface.create("sans-serif-medium", 0); gravity = Gravity.CENTER; tag = label
                setPadding(dp(5), dp(10), dp(5), dp(10))
            }
            cell.addView(title, LinearLayout.LayoutParams(-1, dp(42)))
            cell.addView(View(this).apply {
                background = GradientDrawable().apply { setColor(0xFFC5A5FF.toInt()); cornerRadius = dp(2).toFloat() }
                visibility = View.INVISIBLE
            }, LinearLayout.LayoutParams(dp(38), dp(3)))
            cell.tag = label
            cell.setOnClickListener { selectedTab = label; selectedFolder = null; updateTabs(); render() }
            tabs.addView(cell, LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(5); rightMargin = dp(5) })
        }
        root.addView(tabs)
        list = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity); clipToPadding = false
            setPadding(dp(13), dp(9), dp(13), dp(18)); overScrollMode = View.OVER_SCROLL_NEVER
        }
        adapter = VideoAdapter(this, ::play, { isFavorite(it) }, ::toggleFavorite, false)
        list.adapter = adapter
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        empty = TextView(this).apply {
            text = "Your video library will appear here."; gravity = Gravity.CENTER; textSize = 14f
            setTextColor(0xFF8C8498.toInt()); typeface = android.graphics.Typeface.create("sans-serif", 0); visibility = View.GONE
        }
        root.addView(empty, LinearLayout.LayoutParams(-1, dp(100)))
        setContentView(root); updateTabs()
        search.addTextChangedListener(SimpleTextWatcher { render() })
    }

    private fun actionIcon(glyph: String, action: () -> Unit) = TextView(this).apply {
        text = glyph; textSize = 25f; gravity = Gravity.CENTER; setTextColor(0xFFE9E2F2.toInt())
        layoutParams = LinearLayout.LayoutParams(dp(43), dp(49)); setOnClickListener { action() }
    }
    private fun toggleSearch() {
        searching = !searching
        searchWrap.visibility = if (searching) View.VISIBLE else View.GONE
        if (searching) search.requestFocus() else search.setText("")
    }

    private fun updateTabs() {
        if (!::tabs.isInitialized) return
        for (i in 0 until tabs.childCount) {
            val cell = tabs.getChildAt(i) as LinearLayout
            val label = cell.tag as String
            val active = label == selectedTab
            val title = cell.getChildAt(0) as TextView
            title.text = if (label == "Videos") "VIDEOS  " + allVideos.size else "FOLDERS"
            title.setTextColor(if (active) ink else 0xFF777E8D.toInt())
            cell.getChildAt(1).visibility = if (active) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun hasPermission() = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    private fun requestPermission() = ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), requestCode)
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == this.requestCode && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) loadVideos()
        else { empty.visibility = View.VISIBLE; empty.text = "Kino needs storage permission to scan videos saved on your phone." }
    }
    override fun onResume() { super.onResume(); if (::adapter.isInitialized && hasPermission()) loadVideos() }

    private fun loadVideos() {
        val found = LinkedHashMap<String, VideoItem>()
        try {
            val projection = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.TITLE, MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.DATA)
            contentResolver.query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, projection, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")?.use { c ->
                val id = c.getColumnIndex(MediaStore.Video.Media._ID)
                val title = c.getColumnIndex(MediaStore.Video.Media.TITLE)
                val display = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val duration = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                val size = c.getColumnIndex(MediaStore.Video.Media.SIZE)
                val date = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val data = c.getColumnIndex(MediaStore.Video.Media.DATA)
                while (c.moveToNext()) {
                    val videoId = c.getLong(id)
                    val name = (if (title >= 0) c.getString(title) else null)?.takeIf { it.isNotBlank() }
                        ?: (if (display >= 0) c.getString(display) else null) ?: "Video " + videoId
                    val path = if (data >= 0) c.getString(data) else null
                    val folder = path?.substringBeforeLast('/', "Videos")?.substringAfterLast('/') ?: "Videos"
                    val uri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, videoId.toString()).toString()
                    found[uri] = VideoItem(videoId, uri, name, folder,
                        if (duration >= 0) c.getLong(duration) else 0,
                        if (size >= 0) c.getLong(size) else 0,
                        if (date >= 0) c.getLong(date) else 0L)
                }
            }
        } catch (_: Exception) { }
        // Fallback for Android 6 devices where files exist but the media index is incomplete.
        if (found.isEmpty()) scanDirectory(Environment.getExternalStorageDirectory(), 0, found)
        allVideos = found.values.sortedByDescending { it.dateAdded }
        updateTabs()
        render()
        buildHistory()
    }

    private fun scanDirectory(dir: File, depth: Int, found: MutableMap<String, VideoItem>) {
        if (depth > 8 || !dir.isDirectory || dir.name.startsWith(".")) return
        val children = try { dir.listFiles() ?: return } catch (_: Exception) { return }
        for (file in children) {
            if (file.isDirectory) {
                if (file.name != "Android" && file.name != "obb") scanDirectory(file, depth + 1, found)
            } else if (file.isFile && file.length() > 0 && file.extension.toLowerCase(Locale.ROOT) in
                setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "m4v", "ts", "mpeg", "mpg")) {
                val uri = Uri.fromFile(file).toString()
                found[uri] = VideoItem(-1, uri, file.name, file.parentFile?.name ?: "Videos", 0, file.length(), file.lastModified() / 1000)
            }
        }
    }

    private fun buildHistory() {
        if (!::historyStrip.isInitialized) return
        historyStrip.removeAllViews()
        allVideos.filter { prefs.getLong("recent_" + it.uri, 0) > 0 }
            .sortedByDescending { prefs.getLong("recent_" + it.uri, 0) }.take(12).forEach { item ->
                val tile = FrameLayout(this).apply { background = rounded(panel, 11); clipToOutline = true; setOnClickListener { play(item) } }
                val image = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                tile.addView(image, FrameLayout.LayoutParams(dp(148), dp(82)))
                val duration = TextView(this).apply {
                    text = formatTime(item.duration); textSize = 10f; setTextColor(-1); setPadding(dp(5), dp(3), dp(5), dp(3))
                    background = rounded(0xCC000000.toInt(), 5)
                }
                tile.addView(duration, FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT or Gravity.BOTTOM))
                historyStrip.addView(tile, LinearLayout.LayoutParams(dp(148), dp(82)).apply { rightMargin = dp(11) })
                loadThumbnail(item, image)
            }
    }
    private fun loadThumbnail(item: VideoItem, image: ImageView) {
        io.execute {
            val bitmap = try {
                if (item.id >= 0 && android.os.Build.VERSION.SDK_INT >= 29)
                    contentResolver.loadThumbnail(Uri.parse(item.uri), android.util.Size(420, 240), null)
                else if (item.id >= 0)
                    MediaStore.Video.Thumbnails.getThumbnail(contentResolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                else android.media.ThumbnailUtils.createVideoThumbnail(Uri.parse(item.uri).path.orEmpty(), MediaStore.Video.Thumbnails.MINI_KIND)
            } catch (_: Exception) { null }
            if (bitmap != null) runOnUiThread { image.setImageBitmap(bitmap) }
        }
    }

    private fun render() {
        if (!::adapter.isInitialized) return
        val query = search.text.toString().trim().toLowerCase(Locale.getDefault())
        val filtered = allVideos.filter { it.title.toLowerCase(Locale.getDefault()).contains(query) || it.folder.toLowerCase(Locale.getDefault()).contains(query) }
        var shown: List<VideoItem> = if (selectedTab == "Folders" && selectedFolder == null) {
            filtered.groupBy { it.folder }.map { entry ->
                VideoItem(-2, "folder:" + entry.key, entry.key, entry.value.size.toString() + " Videos", 0, 0, 0)
            }
        } else if (selectedTab == "Folders") filtered.filter { it.folder == selectedFolder } else filtered
        if (selectedTab == "Videos" || selectedFolder != null) shown = when (sortMode) {
            "oldest" -> shown.sortedBy { it.dateAdded }
            "name_az" -> shown.sortedBy { it.title.toLowerCase(Locale.getDefault()) }
            "name_za" -> shown.sortedByDescending { it.title.toLowerCase(Locale.getDefault()) }
            "largest" -> shown.sortedByDescending { it.size }
            "smallest" -> shown.sortedBy { it.size }
            "longest" -> shown.sortedByDescending { it.duration }
            "shortest" -> shown.sortedBy { it.duration }
            else -> shown.sortedByDescending { it.dateAdded }
        }
        adapter.submit(shown)
        empty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        empty.text = if (!hasPermission()) "Allow storage access to scan your phone." else if (allVideos.isEmpty())
            "No videos found. Check storage permission, then tap refresh." else "No videos in this folder."
    }

    private fun play(item: VideoItem) {
        if (item.uri.startsWith("folder:")) { selectedFolder = item.title; updateTabs(); render(); return }
        prefs.edit().putLong("recent_" + item.uri, System.currentTimeMillis()).apply()
        buildHistory()
        startActivity(Intent(this, PlayerActivity::class.java).putExtra("uri", item.uri).putExtra("title", item.title)
            .putExtra("position", prefs.getLong("pos_" + item.uri, 0)))
    }
    private fun isFavorite(uri: String) = prefs.getBoolean("fav_" + uri, false)
    private fun toggleFavorite(item: VideoItem) { prefs.edit().putBoolean("fav_" + item.uri, !isFavorite(item.uri)).apply(); render() }
    private fun showSettings() {
        val options = arrayOf("Refresh video library", "Sort videos", "Favorites", "All videos")
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Kino").setItems(options) { _, which ->
            when (which) {
                0 -> if (hasPermission()) loadVideos() else requestPermission()
                1 -> showSortMenu()
                2 -> { selectedTab = "Videos"; allVideos = allVideos.filter { isFavorite(it.uri) }; updateTabs(); render() }
                3 -> { selectedTab = "Videos"; updateTabs(); loadVideos() }
            }
        }.show()
    }
    private fun showSortMenu() {
        val labels = arrayOf("Newest first", "Oldest first", "Name · A to Z", "Name · Z to A", "Largest files first",
            "Smallest files first", "Longest videos first", "Shortest videos first")
        val modes = arrayOf("newest", "oldest", "name_az", "name_za", "largest", "smallest", "longest", "shortest")
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Sort videos")
            .setSingleChoiceItems(labels, modes.indexOf(sortMode).coerceAtLeast(0)) { dialog, which ->
                sortMode = modes[which]; prefs.edit().putString("sort_mode", sortMode).apply(); render(); dialog.dismiss()
            }.setNegativeButton("Cancel", null).show()
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    override fun onBackPressed() {
        if (selectedTab == "Folders" && selectedFolder != null) { selectedFolder = null; render() }
        else if (selectedTab != "Folders") { selectedTab = "Folders"; selectedFolder = null; updateTabs(); render() }
        else super.onBackPressed()
    }
}
class SimpleTextWatcher(private val changed: (String) -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed(s?.toString().orEmpty()) }
    override fun afterTextChanged(s: android.text.Editable?) {}
}