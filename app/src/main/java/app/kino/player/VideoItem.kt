package app.kino.player

data class VideoItem(
    val id: Long,
    val uri: String,
    val title: String,
    val folder: String,
    val duration: Long,
    val size: Long,
    val dateAdded: Long
)

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> String.format("%.0f MB", bytes / (1024.0 * 1024))
    else -> String.format("%.0f KB", bytes / 1024.0)
}
