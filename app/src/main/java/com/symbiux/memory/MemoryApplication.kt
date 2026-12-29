package com.symbiux.memory

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.symbiux.memory.data.MemoryAppContainer

// Application entry point owning the encrypted DB container and tuned Coil thumbnail cache.
class MemoryApplication : Application(), ImageLoaderFactory {
    lateinit var container: MemoryAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = MemoryAppContainer(this)
        com.symbiux.memory.data.trash.TrashCleanupWorker.scheduleDaily(this)
    }

    // Configures Coil for silky 90Hz/120Hz local scrolling across thousands of photos and videos.
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.28)
                    .strongReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("thumbnail_cache"))
                    .maxSizeBytes(256L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(false)
            .allowHardware(true)
            .allowRgb565(true)
            .build()
    }
}
