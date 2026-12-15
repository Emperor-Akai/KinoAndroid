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
    private val ink = 0xFFF1F4EF.toInt()
    private val muted = 0xFF89958D.toInt()
    private val accent = 0xFFC8F078.toInt()
    private val font = android.graphics.Typeface.create("sans-serif", 0)
    private val medium = android.graphics.Typeface.create("sans-serif-medium", 0)

    fun setGridMode(value: Boolean) {
        if (gridMode != value) {
            gridMode = value
            notifyDataSetChanged()
        }
    }

    fun submit(list: List<VideoItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    inner class Holder(
        val root: LinearLayout,
        val media: FrameLayout,
        val thumb: ImageView,
        val folderIcon: ImageView,
        val title: TextView,
        val meta: TextView,
        val more: ImageView,
        val duration: TextView,
        val separator: View
    ) : RecyclerView.ViewHolder(root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(9), dp(5), dp(9))
            setBackgroundColor(Color.TRANSPARENT)
        }

        val media = FrameLayout(context).apply {
            background = rounded(0xFF1A241E.toInt(), 10)
            clipToOutline = true
        }
        val thumb = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF1A241E.toInt())
        }
        media.addView(thumb, FrameLayout.LayoutParams(-1, -1))

        val folderIcon = ImageView(context).apply {
            setImageResource(R.drawable.ic_folder_kino)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(0xFF1B271E.toInt(), 12)
            visibility = View.GONE
        }
        media.addView(folderIcon, FrameLayout.LayoutParams(-1, -1))

        val duration = TextView(context).apply {
            textSize = 10f
            setTextColor(Color.WHITE)
            typeface = medium
            setPadding(dp(6), dp(3), dp(6), dp(3))
            background = rounded(0xD9000000.toInt(), 5)
        }
        media.addView(duration, FrameLayout.LayoutParams(-2, -2, Gravity.RIGHT or Gravity.BOTTOM)
            .apply { rightMargin = dp(5); bottomMargin = dp(5) })
        root.addView(media, LinearLayout.LayoutParams(dp(116), dp(78)))

        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(1), dp(3), dp(1))
        }
        val title = TextView(context).apply {
            textSize = 16f
            setTextColor(ink)
            maxLines = 2
            typeface = medium
            ellipsize = android.text.TextUtils.TruncateAt.END
            letterSpacing = .005f
        }
        val meta = TextView(context).apply {
            textSize = 12f
            setTextColor(muted)
            setPadding(0, dp(6), 0, 0)
            typeface = font
            maxLines = 1
        }
        info.addView(title)
        info.addView(meta)
        root.addView(info, LinearLayout.LayoutParams(0, -1, 1f))

        val more = ImageView(context).apply {
            setImageResource(R.drawable.ic_more_kino)
            scaleType = ImageView.ScaleType.CENTER
            setPadding(dp(5), dp(8), dp(5), dp(8))
            contentDescription = "More options"
        }
        root.addView(more, LinearLayout.LayoutParams(dp(34), dp(48)))

        val separator = View(context).apply {
            setBackgroundColor(0xFF202A23.toInt())
        }
        val outer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(root, LinearLayout.LayoutParams(-1, -2))
            addView(separator, LinearLayout.LayoutParams(-1, dp(1)).apply {
                leftMargin = dp(8)
                rightMargin = dp(8)
            })
        }
        return Holder(outer, media, thumb, folderIcon, title, meta, more, duration, separator)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        val folder = item.uri.startsWith("folder:")
        holder.title.text = item.title
        holder.thumb.tag = item.uri
        holder.thumb.visibility = if (folder) View.GONE else View.VISIBLE
        holder.folderIcon.visibility = if (folder) View.VISIBLE else View.GONE
        holder.duration.visibility = if (folder) View.GONE else View.VISIBLE
        holder.duration.text = formatTime(item.duration)

        holder.media.layoutParams = LinearLayout.LayoutParams(
            if (folder) dp(60) else dp(116),
            if (folder) dp(60) else dp(78)
        )

        if (folder) {
            holder.title.textSize = 17f
            holder.meta.textSize = 12f
            holder.meta.setTextColor(muted)
            holder.meta.text = item.folder
            holder.more.visibility = View.GONE
            holder.root.setOnClickListener { onClick(item) }
            holder.media.background = rounded(0xFF1B271E.toInt(), 12)
        } else {
            holder.title.textSize = 15.5f
            holder.meta.textSize = 12f
            val date = if (item.dateAdded > 0)
                SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(item.dateAdded * 1000))
            else "On this device"
            val isNew = item.dateAdded > 0 &&
                System.currentTimeMillis() / 1000 - item.dateAdded < 7 * 86400
            holder.meta.text = date + if (isNew) "    ·    NEW" else ""
            holder.meta.setTextColor(if (isNew) accent else muted)
            holder.more.visibility = View.VISIBLE
            holder.root.setOnClickListener { onClick(item) }
            holder.more.setImageResource(R.drawable.ic_more_kino)
            holder.more.setColorFilter(if (isFavorite(item.uri)) accent else 0xFFA8B3A9.toInt())
            loadThumbnail(item, holder)
            holder.more.setOnClickListener { view ->
                val popup = PopupMenu(context, view)
                popup.menu.add(if (isFavorite(item.uri)) "Remove from favorites" else "Add to favorites")
                popup.menu.add("Video information")
                popup.setOnMenuItemClickListener { menuItem ->
                    if (menuItem.title.toString().contains("favorites")) {
                        onFavorite(item)
                    } else {
                        android.app.AlertDialog.Builder(context)
                            .setTitle(item.title)
                            .setMessage("${formatSize(item.size)}  ·  ${formatTime(item.duration)}")
                            .setPositiveButton("Close", null)
                            .show()
                    }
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
                    context.contentResolver.loadThumbnail(
                        android.net.Uri.parse(item.uri), android.util.Size(420, 260), null
                    )
                else if (item.id >= 0)
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null
                    )
                else android.media.ThumbnailUtils.createVideoThumbnail(
                    android.net.Uri.parse(item.uri).path.orEmpty(),
                    MediaStore.Video.Thumbnails.MINI_KIND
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
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
}