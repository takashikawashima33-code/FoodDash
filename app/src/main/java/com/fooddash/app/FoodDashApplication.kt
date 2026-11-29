package com.fooddash.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy

class FoodDashApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25) // Allocates 25% of phone RAM for instant image memory caching
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("fooddash_image_cache"))
                    .maxSizeBytes(100 * 1024 * 1024) // 100 MB permanent disk cache so images persist on phone
                    .build()
            }
            .respectCacheHeaders(false) // Ensures Firebase Storage URLs stay cached on disk permanently
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .crossfade(false) // Disables fade-in delay for instantaneous 0ms rendering
            .build()
    }
}