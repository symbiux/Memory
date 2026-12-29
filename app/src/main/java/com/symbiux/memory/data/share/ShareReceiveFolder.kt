package com.symbiux.memory.data.share

import android.os.Environment

/**
 * Preset and custom folder resolution for files received via offline Share.
 * Always resolves to Android Scoped-Storage-safe MediaStore RELATIVE_PATH values
 * for both images and videos without requiring broad storage permissions.
 */
object ShareReceiveFolder {

    const val DEFAULT_KEY = "Pictures/Memory"
    const val MAX_CUSTOM_NAME_LENGTH = 40

    data class Preset(
        val key: String,
        val label: String,
        val subtitle: String,
        val imageRelativePath: String,
        val videoRelativePath: String
    )

    val presets: List<Preset> = listOf(
        Preset(
            key = "Pictures/Memory",
            label = "Memory",
            subtitle = "Pictures/Memory · Movies/Memory",
            imageRelativePath = "${Environment.DIRECTORY_PICTURES}/Memory",
            videoRelativePath = "${Environment.DIRECTORY_MOVIES}/Memory"
        ),
        Preset(
            key = "Pictures/Memory Shared",
            label = "Memory Shared",
            subtitle = "Pictures/Memory Shared · Movies/Memory Shared",
            imageRelativePath = "${Environment.DIRECTORY_PICTURES}/Memory Shared",
            videoRelativePath = "${Environment.DIRECTORY_MOVIES}/Memory Shared"
        ),
        Preset(
            key = "DCIM/Memory",
            label = "DCIM / Memory",
            subtitle = "DCIM/Memory (photos & videos together)",
            imageRelativePath = "${Environment.DIRECTORY_DCIM}/Memory",
            videoRelativePath = "${Environment.DIRECTORY_DCIM}/Memory"
        ),
        Preset(
            key = "Download/Memory",
            label = "Download / Memory",
            subtitle = "Download/Memory (photos & videos together)",
            imageRelativePath = "${Environment.DIRECTORY_DOWNLOADS}/Memory",
            videoRelativePath = "${Environment.DIRECTORY_DOWNLOADS}/Memory"
        )
    )

    private val invalidCharsRegex = Regex("""[<>:"\\|?*\u0000-\u001F]""")
    private val multiSpaceRegex = Regex("""\s+""")

    /**
     * Normalizes a user-typed folder name or preset key into a safe canonical key.
     * Supports bare subfolder names (e.g. "Trips 2026" -> "Pictures/Trips 2026")
     * or explicit roots ("Pictures/...", "DCIM/...", "Download/...").
     * Rejects path traversal ("..") and falls back to [DEFAULT_KEY] when blank/invalid.
     */
    fun normalize(raw: String?): String {
        val cleaned = raw
            ?.replace('\\', '/')
            ?.trim()
            ?.trim('/')
            .orEmpty()
        if (cleaned.isEmpty()) return DEFAULT_KEY

        val parts = cleaned.split('/')
            .map { seg ->
                seg.replace("..", "")
                    .replace(invalidCharsRegex, "")
                    .replace(multiSpaceRegex, " ")
                    .trim()
                    .trim('.')
            }
            .filter { it.isNotEmpty() }

        if (parts.isEmpty()) return DEFAULT_KEY

        val firstLower = parts.first().lowercase()
        val allowedRoot = when (firstLower) {
            "pictures", "picture" -> Environment.DIRECTORY_PICTURES
            "dcim" -> Environment.DIRECTORY_DCIM
            "download", "downloads" -> Environment.DIRECTORY_DOWNLOADS
            "movies", "movie" -> Environment.DIRECTORY_PICTURES
            else -> null
        }

        return if (allowedRoot != null) {
            val subParts = parts.drop(1).map { it.take(MAX_CUSTOM_NAME_LENGTH).trim() }.filter { it.isNotEmpty() }
            if (subParts.isEmpty()) DEFAULT_KEY else "$allowedRoot/${subParts.joinToString("/")}"
        } else {
            val sub = parts.joinToString(" ").take(MAX_CUSTOM_NAME_LENGTH).trim()
            if (sub.isEmpty()) DEFAULT_KEY else "${Environment.DIRECTORY_PICTURES}/$sub"
        }
    }

    /**
     * Resolves the exact Scoped-Storage MediaStore RELATIVE_PATH for an incoming image or video.
     * Videos saved under a "Pictures/<sub >" choice are automatically placed in "Movies/<sub>"
     * because Android MediaStore disallows video files directly inside Pictures/.
     */
    fun resolveRelativePath(storedKey: String?, isVideo: Boolean): String {
        val normalized = normalize(storedKey)
        val slash = normalized.indexOf('/')
        val root = if (slash > 0) normalized.substring(0, slash) else Environment.DIRECTORY_PICTURES
        val sub = if (slash > 0) normalized.substring(slash + 1) else "Memory"

        return when (root) {
            Environment.DIRECTORY_DCIM -> "${Environment.DIRECTORY_DCIM}/$sub"
            Environment.DIRECTORY_DOWNLOADS -> "${Environment.DIRECTORY_DOWNLOADS}/$sub"
            else -> {
                if (isVideo) "${Environment.DIRECTORY_MOVIES}/$sub"
                else "${Environment.DIRECTORY_PICTURES}/$sub"
            }
        }
    }

    /** Short human-readable label for display on Share and Receive cards. */
    fun displayLabel(storedKey: String?): String {
        val normalized = normalize(storedKey)
        presets.firstOrNull { it.key == normalized }?.let { return it.label }
        val slash = normalized.indexOf('/')
        return if (slash > 0) {
            val root = normalized.substring(0, slash)
            val sub = normalized.substring(slash + 1)
            if (root == Environment.DIRECTORY_PICTURES) sub else "$root / $sub"
        } else {
            normalized
        }
    }

    /** Compact path summary shown under the destination folder label. */
    fun displaySubtitle(storedKey: String?): String {
        val normalized = normalize(storedKey)
        val img = resolveRelativePath(normalized, isVideo = false)
        val vid = resolveRelativePath(normalized, isVideo = true)
        return if (img == vid) img else "$img · $vid"
    }
}
