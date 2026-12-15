package app.kino.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class VideoAdapter(
    private val context: Context,
    private val onClick: (VideoItem) -> Unit,
    private val isFavorite: (String) -> Boolean,
    private val onFavorite: (VideoItem) -> Unit,
    private var gridMode: Boolean = false
) : RecyclerView.Adapter<VideoAdapter.Holder>() {
    private val items = mutableListOf<VideoItem>()
    private val executor = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val ink = 0xFFF3EFF8.toInt()
    private val muted = 0xFF9B93A7.toInt()
    private val font = android.graphics.Typeface.create("sans-serif", 0)
    private val medium = android.graphics.Typeface.create("sans-serif-medium", 0)

    fun setGridMode(value: Boolean) { if (gridMode != value) { gridMode = value; notifyDataSetChanged() } }
    fun submit(list: List<VideoItem>) { items.clear(); items.addAll(list); notifyDataSetChanged() }

    inner class Holder(
        val root: LinearLayout, val media: FrameLayout, val thumb: ImageView,
        val folderGlyph: TextView, val title: TextView, val meta: TextView,
        val more: TextView, val duration: TextView, val separator: View
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(9), dp(6), dp(9))
            background = rounded(0xFF111019.toInt(), 15)
        }
        val media = FrameLayout(context).apply {
            background = rounded(0xFF211B2A.toInt(), 12)
            clipToOutline = true
        }
        val thumb = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        media.addView(thumb, FrameLayout.LayoutParams(-1, -1))
        val folderGlyph = TextView(context).apply {
            text = "▱"; textSize = 37f; gravity = Gravity.CENTER
            setTextColor(0xFFE4D3FF.toInt())
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF51406A.toInt(), 0xFF292136.toInt())
            ).apply { cornerRadius = dp(12).toFloat() }
            visibility = View.GONE
        }
        media.addView(folderGlyph, FrameLayout.LayoutParams(-1, -1))
        val duration = TextView(context).apply {
            textSize = 11f; setTextColor(Color.WHITE); typeface = medium
            setPadding(dp(6), dp(3), dp(6), dp(3))
            background = rounded(0xD9000000.toInt(), 5)
        }
        media.addView(duration, FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT or Gravity.BOTTOM)
            .apply { rightMargin = dp(5); bottomMargin = dp(5) })
        root.addView(media, LinearLayout.LayoutParams(dp(112), dp(76)))

        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(1), dp(3), dp(1))
        }
        val title = TextView(context).apply {
            textSize = 16f; setTextColor(ink); maxLines = 2; typeface = medium
            ellipsize = android.text.TextUtils.TruncateAt.END
            letterSpacing = .005f
        }
        val meta = TextView(context).apply {
            textSize = 12f; setTextColor(muted); setPadding(0, dp(6), 0, 0)
            typeface = font; maxLines = 1
        }
        info.addView(title); info.addView(meta)
        root.addView(info, LinearLayout.LayoutParams(0, -1, 1f))
        val more = TextView(context).apply {
            text = "⋮"; textSize = 23f; gravity = Gravity.CENTER
            setTextColor(0xFFB5AFC0.toInt())
        }
        root.addView(more, LinearLayout.LayoutParams(dp(30), dp(48)))
        val separator = View(context).apply { setBackgroundColor(0xFF26212E.toInt()) }
        return Holder(root, media, thumb, folderGlyph, title, meta, more, duration, separator)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val folder = item.uri.startsWith("folder:")
        holder.title.text = item.title
        holder.title.typeface = medium
        holder.thumb.tag = item.uri
        holder.thumb.visibility = if (folder) View.GONE else View.VISIBLE
        holder.folderGlyph.visibility = if (folder) View.VISIBLE else View.GONE
        holder.duration.visibility = if (folder) View.GONE else View.VISIBLE
        holder.duration.text = formatTime(item.duration)
        holder.media.layoutParams = LinearLayout.LayoutParams(
            if (folder) dp(58) else dp(112), if (folder) dp(58) else dp(76)
        )

        if (folder) {
            holder.title.textSize = 17f
            holder.meta.textSize = 12f
            holder.meta.setTextColor(muted)
            holder.meta.text = item.folder.uppercase(Locale.getDefault())
            holder.root.setPadding(dp(10), dp(10), dp(8), dp(10))
            holder.root.background = rounded(0xFF111019.toInt(), 14)
            holder.more.text = "›"
            holder.more.setOnClickListener { onClick(item) }
            holder.root.setOnClickListener { onClick(item) }
        } else {
            holder.title.textSize = 15.5f
            holder.meta.textSize = 12f
            holder.meta.setTextColor(muted)
            val date = if (item.dateAdded > 0)
                SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(item.dateAdded * 1000))
            else "On this device"
            holder.meta.text = date + if (item.dateAdded > 0 &&
                System.currentTimeMillis() / 1000 - item.dateAdded < 7 * 86400) "   ·   NEW" else ""
            holder.root.setPadding(dp(8), dp(9), dp(6), dp(9))
            holder.root.background = rounded(0xFF0D0C12.toInt(), 13)
            loadThumbnail(item, holder)
            holder.root.setOnClickListener { onClick(item) }
            holder.more.text = if (isFavorite(item.uri)) "♥" else "⋮"
            holder.more.setTextColor(if (isFavorite(item.uri)) 0xFFC5A5FF.toInt() else 0xFFB5AFC0.toInt())
            holder.more.setOnClickListener { view ->
                val popup = PopupMenu(context, view)
                popup.menu.add(if (isFavorite(item.uri)) "Remove from favorites" else "Add to favorites")
                popup.setOnMenuItemClickListener {
                    onFavorite(item)
                    true
                }
                popup.show()
            }
        }
        holder.separator.visibility = if (position == items.lastIndex) View.GONE else View.VISIBLE
    }

    private fun loadThumbnail(item: VideoItem, holder: Holder) {
        executor.execute {
            val bitmap: Bitmap? = try {
                if (item.id >= 0 && android.os.Build.VERSION.SDK_INT >= 29)
                    context.contentResolver.loadThumbnail(android.net.Uri.parse(item.uri), android.util.Size(420, 260), null)
                else if (item.id >= 0)
                    MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                else android.media.ThumbnailUtils.createVideoThumbnail(
                    android.net.Uri.parse(item.uri).path.orEmpty(), MediaStore.Video.Thumbnails.MINI_KIND
                )
            } catch (_: Exception) { null }
            if (bitmap != null) main.post {
                if (holder.thumb.tag == item.uri) holder.thumb.setImageBitmap(bitmap)
            }
        }
    }

    override fun getItemCount() = items.size
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
}