package app.kino.player

import android.content.ContentUris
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
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

class VideoAdapter(
    private val context: Context,
    private val onClick: (VideoItem) -> Unit,
    private val isFavorite: (String) -> Boolean,
    private val onFavorite: (VideoItem) -> Unit,
    private var gridMode: Boolean = true
) : RecyclerView.Adapter<VideoAdapter.Holder>() {
    private val items = mutableListOf<VideoItem>()
    private val executor = Executors.newFixedThreadPool(2)
    private val main = Handler(Looper.getMainLooper())
    private val ink = 0xFF14213D.toInt()
    private val muted = 0xFF7B879B.toInt()

    fun setGridMode(value: Boolean) {
        if (gridMode != value) { gridMode = value; notifyDataSetChanged() }
    }
    fun submit(list: List<VideoItem>) { items.clear(); items.addAll(list); notifyDataSetChanged() }

    inner class Holder(
        val root: LinearLayout, val media: FrameLayout, val thumb: ImageView,
        val title: TextView, val meta: TextView, val fav: TextView, val overlay: TextView
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val root = LinearLayout(context).apply {
            orientation = if (gridMode) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(8), dp(8), dp(9))
            background = rounded(0xFFFFFFFF.toInt(), 22)
            elevation = dp(3).toFloat()
        }
        val media = FrameLayout(context).apply {
            background = rounded(0xFFE5EDF8.toInt(), 17)
            clipToOutline = true
        }
        val image = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(0xFFE5EDF8.toInt(), 17)
        }
        media.addView(image, FrameLayout.LayoutParams(-1, -1))
        val overlay = TextView(context).apply {
            text = "▶"; gravity = Gravity.CENTER; textSize = 19f; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { setColor(0x66304E86); shape = GradientDrawable.OVAL }
        }
        media.addView(overlay, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
        root.addView(media, if (gridMode) LinearLayout.LayoutParams(-1, dp(126)) else LinearLayout.LayoutParams(dp(122), dp(83)))
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(if (gridMode) dp(3) else dp(11), dp(8), dp(2), 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val title = TextView(context).apply {
            textSize = 12.5f; setTextColor(ink); maxLines = 2
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        }
        val meta = TextView(context).apply { textSize = 10f; setTextColor(muted); setPadding(0, dp(5), 0, 0); maxLines = 2 }
        info.addView(title); info.addView(meta); root.addView(info)
        val fav = TextView(context).apply { textSize = 18f; gravity = Gravity.CENTER; setPadding(dp(3), dp(2), dp(3), dp(2)) }
        root.addView(fav, LinearLayout.LayoutParams(if (gridMode) dp(27) else dp(32), if (gridMode) dp(27) else dp(43)))
        return Holder(root, media, image, title, meta, fav, overlay)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val isFolder = item.uri.startsWith("folder:")
        holder.title.text = item.title
        holder.meta.text = if (isFolder) item.folder else "${formatTime(item.duration)}  ·  ${formatSize(item.size)}\n${item.folder}"
        holder.fav.visibility = if (isFolder) View.GONE else View.VISIBLE
        holder.fav.text = if (isFavorite(item.uri)) "♥" else "♡"
        holder.fav.setTextColor(if (isFavorite(item.uri)) 0xFFE45C86.toInt() else muted)
        holder.overlay.text = if (isFolder) "▤" else "▶"
        holder.overlay.textSize = if (isFolder) 24f else 19f
        holder.thumb.setImageDrawable(null)
        if (isFolder) {
            holder.thumb.setImageDrawable(GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFD8E8FA.toInt(), 0xFFB9D3F2.toInt())).apply { cornerRadius = dp(15).toFloat() })
        } else {
            holder.thumb.tag = item.uri
            executor.execute {
                val bitmap: Bitmap? = try {
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, item.id)
                    if (android.os.Build.VERSION.SDK_INT >= 29)
                        context.contentResolver.loadThumbnail(uri, android.util.Size(420, 260), null)
                    else MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, item.id,
                        MediaStore.Video.Thumbnails.MINI_KIND, null)
                } catch (_: Exception) { null }
                if (bitmap != null) main.post {
                    if (holder.thumb.tag == item.uri) holder.thumb.setImageBitmap(bitmap)
                }
            }
        }
        holder.root.orientation = if (gridMode) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        holder.media.layoutParams = if (gridMode) LinearLayout.LayoutParams(-1, dp(112))
            else LinearLayout.LayoutParams(dp(122), dp(83))
        val info = holder.root.getChildAt(1) as LinearLayout
        info.setPadding(if (gridMode) dp(3) else dp(11), dp(8), dp(2), 0)
        holder.fav.layoutParams = LinearLayout.LayoutParams(if (gridMode) dp(27) else dp(32),
            if (gridMode) dp(27) else dp(43))
        holder.root.layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
            if (gridMode) dp(208) else dp(101)).apply { setMargins(dp(3), dp(4), dp(3), dp(7)) }
        holder.root.setOnClickListener { onClick(item) }
        holder.fav.setOnClickListener { onFavorite(item) }
    }

    override fun getItemCount() = items.size
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
}
