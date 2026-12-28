package com.symbiux.memory

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.symbiux.memory.data.MemoryAppContainer

// Application entry point owning the encrypted DB container and Coil thumbnail cache.
class MemoryApplication : Application(), ImageLoaderFactory {
    lateinit var container: MemoryAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = MemoryAppContainer(this)
        com.symbiux.memory.data.trash.TrashCleanupWorker.scheduleDaily(this)
    }

    // Configures Coil for fast local thumbnails: HEIC, JPEG, PNG, WebP, GIF, and MP4 video frames.
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(ImageDecoderDecoder.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("thumbnail_cache"))
                    .maxSizeBytes(150L * 1024L * 1024L)
                    .build()
            }
            // Keep scrolling snappy with thousands of local photos.
            .crossfade(false)
            .allowHardware(true)
            .build()
    }
}
