package com.symbiux.memory.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import coil.request.CachePolicy
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.abs

/**
 * Tracks whether a LazyGridState is currently being flung/scrubbed quickly.
 * While true, already-cached thumbnails remain instant from memory while cold disk
 * and video-frame decodes pause briefly until scroll settles (~90ms), eliminating
 * frame drops on 90Hz/120Hz displays.
 */
@Composable
fun rememberFastScrollActive(
    gridState: LazyGridState,
    itemJumpThreshold: Int = 5,
    settleDelayMs: Long = 90L
): Boolean {
    var isFastScrolling by remember(gridState) { mutableStateOf(false) }

    LaunchedEffect(gridState, itemJumpThreshold, settleDelayMs) {
        var lastIndex = gridState.firstVisibleItemIndex
        var lastOffset = gridState.firstVisibleItemScrollOffset
        var lastTimeMs = System.currentTimeMillis()

        snapshotFlow {
            Triple(
                gridState.isScrollInProgress,
                gridState.firstVisibleItemIndex,
                gridState.firstVisibleItemScrollOffset
            )
        }.collectLatest { (scrolling, index, offset) ->
            if (!scrolling) {
                isFastScrolling = false
                lastIndex = index
                lastOffset = offset
                lastTimeMs = System.currentTimeMillis()
                return@collectLatest
            }
            val now = System.currentTimeMillis()
            val dt = (now - lastTimeMs).coerceAtLeast(16L)
            val indexJump = abs(index - lastIndex)
            val offsetJump = abs(offset - lastOffset)
            val highSpeed = indexJump >= itemJumpThreshold || (indexJump == 0 && offsetJump > 650 && dt < 60L)
            lastIndex = index
            lastOffset = offset
            lastTimeMs = now

            if (highSpeed) {
                isFastScrolling = true
            }
            // Wait briefly for fling speed to drop before resuming cold decodes.
            delay(settleDelayMs)
            isFastScrolling = false
        }
    }

    return isFastScrolling
}

/**
 * Tracks whether a LazyListState is currently being flung/scrubbed quickly.
 */
@Composable
fun rememberFastScrollActive(
    listState: LazyListState,
    itemJumpThreshold: Int = 3,
    settleDelayMs: Long = 90L
): Boolean {
    var isFastScrolling by remember(listState) { mutableStateOf(false) }

    LaunchedEffect(listState, itemJumpThreshold, settleDelayMs) {
        var lastIndex = listState.firstVisibleItemIndex
        snapshotFlow {
            listState.isScrollInProgress to listState.firstVisibleItemIndex
        }.collectLatest { (scrolling, index) ->
            if (!scrolling) {
                isFastScrolling = false
                lastIndex = index
                return@collectLatest
            }
            val indexJump = abs(index - lastIndex)
            lastIndex = index
            if (indexJump >= itemJumpThreshold) {
                isFastScrolling = true
            }
            delay(settleDelayMs)
            isFastScrolling = false
        }
    }

    return isFastScrolling
}

/**
 * Applies fast-scroll throttling policy: keeps memory cache instant while skipping
 * expensive cold disk/video decodes during rapid flings.
 */
fun ImageRequest.Builder.applyScrollThrottle(throttleColdLoads: Boolean): ImageRequest.Builder {
    return if (throttleColdLoads) {
        memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .networkCachePolicy(CachePolicy.DISABLED)
    } else {
        memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
    }
}
