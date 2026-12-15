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
    private val ink = 0xFFF1F3F7.toInt()
    private val muted = 0xFF969EAD.toInt()
    private val font = android.graphics.Typeface.create("sans-serif-condensed", 0)
    private val medium = android.graphics.Typeface.create("sans-serif-condensed", 1)

    fun setGridMode(value: Boolean) { if (gridMode != value) { gridMode = value; notifyDataSetChanged() } }
    fun submit(list: List<VideoItem>) { items.clear(); items.addAll(list); notifyDataSetChanged() }

    inner class Holder(
        val root: LinearLayout, val thumb: ImageView, val title: TextView,
        val meta: TextView, val fav: TextView, val duration: TextView
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = rounded(0xFF08090D.toInt(), 12)
        }
        val media = FrameLayout(context).apply { background = rounded(0xFF151A24.toInt(), 9); clipToOutline = true }
        val thumb = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        media.addView(thumb, FrameLayout.LayoutParams(-1, -1))
        val duration = TextView(context).apply {
            textSize = 10f; setTextColor(Color.WHITE); typeface = medium
            setPadding(dp(5), dp(3), dp(5), dp(3)); background = rounded(0xD9000000.toInt(), 4)
        }
        media.addView(duration, FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT or Gravity.BOTTOM))
        root.addView(media, LinearLayout.LayoutParams(dp(122), dp(82)))

        val info = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(11), 0, dp(3), 0) }
        val title = TextView(context).apply {
            textSize = 17f; setTextColor(ink); maxLines = 2; typeface = medium
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val meta = TextView(context).apply { textSize = 13f; setTextColor(muted); setPadding(0, dp(3), 0, 0); typeface = font; maxLines = 1 }
        info.addView(title); info.addView(meta)
        root.addView(info, LinearLayout.LayoutParams(0, -1, 1f))
        val fav = TextView(context).apply { text = "⋮"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(0xFFE3E6ED.toInt()) }
        root.addView(fav, LinearLayout.LayoutParams(dp(30), dp(50)))
        return Holder(root, thumb, title, meta, fav, duration)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val folder = item.uri.startsWith("folder:")
        holder.title.text = item.title
        holder.title.typeface = medium
        holder.meta.text = if (folder) item.folder else {
            val date = if (item.dateAdded > 0) SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(item.dateAdded * 1000)) else "On this device"
            date + if (item.dateAdded > 0 && System.currentTimeMillis()/1000 - item.dateAdded < 7*86400) "   NEW" else ""
        }
        holder.duration.visibility = if (folder) View.GONE else View.VISIBLE
        holder.duration.text = formatTime(item.duration)
        holder.fav.text = if (folder) "›" else "⋮"
        holder.fav.setTextColor(0xFFE3E6ED.toInt())
        holder.thumb.setImageDrawable(null)
        holder.thumb.tag = item.uri
        if (folder) {
            val folderShape = GradientDrawable().apply {
                setColor(0xFF079DEB.toInt())
                cornerRadius = dp(11).toFloat()
            }
            holder.thumb.setImageDrawable(folderShape)
            holder.duration.visibility = View.GONE
            holder.title.textSize = 20f
            holder.meta.textSize = 14f
            holder.meta.setTextColor(0xFFA6ABB5.toInt())
            holder.meta.text = item.folder
            holder.root.setPadding(dp(5), dp(12), dp(5), dp(12))
            holder.root.layoutParams = RecyclerView.LayoutParams(-1, dp(108)).apply { bottomMargin = dp(4) }
        } else {
            holder.title.textSize = 17f
            holder.meta.textSize = 13f
            holder.meta.setTextColor(if (holder.meta.text.toString().contains("NEW")) 0xFFFF7777.toInt() else muted)
            holder.root.setPadding(dp(7), dp(7), dp(7), dp(7))
            holder.root.layoutParams = RecyclerView.LayoutParams(-1, dp(99)).apply { bottomMargin = dp(1) }
            executor.execute {
                val bitmap: Bitmap? = try {
                    if (item.id >= 0 && android.os.Build.VERSION.SDK_INT >= 29)
                        context.contentResolver.loadThumbnail(android.net.Uri.parse(item.uri), android.util.Size(420, 260), null)
                    else if (item.id >= 0)
                        MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                    else android.media.ThumbnailUtils.createVideoThumbnail(android.net.Uri.parse(item.uri).path.orEmpty(), MediaStore.Video.Thumbnails.MINI_KIND)
                } catch (_: Exception) { null }
                if (bitmap != null) main.post {
                    if (holder.thumb.tag == item.uri) holder.thumb.setImageBitmap(bitmap)
                }
            }
        }
        holder.root.setOnClickListener { onClick(item) }
        holder.fav.setOnClickListener {
            if (folder) onClick(item) else onFavorite(item)
        }
    }

    override fun getItemCount() = items.size
    private fun dp(v: Int) = (v * context.resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
}