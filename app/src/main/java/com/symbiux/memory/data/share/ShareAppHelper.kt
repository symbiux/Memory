package com.symbiux.memory.data.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.symbiux.memory.data.media.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

// Helper for sharing selected media to other apps AND sharing ONLY the Memory APK file itself.
// Never includes user photos, database, keys, or Vault files when sharing the app.
object ShareAppHelper {
    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val SHARED_APK_DIR = "shared_apk"

    // Prepares a clean copy of the installed app APK inside cacheDir/shared_apk/.
    suspend fun prepareAppApkUri(context: Context): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val sourceApk = File(context.applicationInfo.sourceDir)
            if (!sourceApk.exists()) return@runCatching null

            val outDir = File(context.cacheDir, SHARED_APK_DIR).apply {
                mkdirs()
                listFiles()?.forEach { it.delete() }
            }
            val safeVersion = BuildConfig.VERSION_NAME.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destApk = File(outDir, "Memory-$safeVersion.apk")

            FileInputStream(sourceApk).use { input ->
                FileOutputStream(destApk).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                    }
                    output.fd.sync()
                }
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destApk
            )
        }.getOrNull()
    }

    fun launchShareApk(
        context: Context,
        apkUri: Uri,
        targetPackage: String? = null,
        chooserTitle: String
    ): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = APK_MIME
            putExtra(Intent.EXTRA_STREAM, apkUri)
            putExtra(Intent.EXTRA_SUBJECT, "Memory ${BuildConfig.VERSION_NAME}")
            clipData = ClipData.newRawUri("Memory APK", apkUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) setPackage(targetPackage)
        }
        return if (targetPackage != null) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        } else {
            val chooser = Intent.createChooser(intent, chooserTitle)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }.isSuccess
        }
    }

    // Standard Android share sheet for sending selected photos/videos to other apps.
    fun launchShareMedia(
        context: Context,
        items: List<MediaItem>,
        chooserTitle: String
    ): Boolean {
        if (items.isEmpty()) return false
        val uris = ArrayList<Uri>(items.map { it.uri })
        val allImages = items.all { !it.isVideo }
        val allVideos = items.all { it.isVideo }
        val mimeType = when {
            allImages -> "image/*"
            allVideos -> "video/*"
            else -> "*/*"
        }

        val shareIntent = if (items.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = items.first().mimeType.ifBlank { mimeType }
                putExtra(Intent.EXTRA_STREAM, uris.first())
                clipData = ClipData.newUri(context.contentResolver, "Memory item", uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                val clip = ClipData.newUri(context.contentResolver, "Memory items", uris.first())
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(chooser) }.isSuccess
    }
}
