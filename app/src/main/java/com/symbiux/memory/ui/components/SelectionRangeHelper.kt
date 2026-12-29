package com.symbiux.memory.ui.components

/**
 * Shared gesture math for continuous in-line drag range selection
 * and bottom-half hold-to-open Vault swipe-down rules.
 */
object SelectionRangeHelper {

    /** User must hold the pull-down gesture for a full second to open the Vault. */
    const val VAULT_PULL_HOLD_MILLIS = 1000L

    /** Pull-down gesture only arms when started in the bottom 50% of the screen. */
    const val VAULT_PULL_MIN_START_FRACTION = 0.5f

    /**
     * Selects every item between [anchorId] and [currentId] (inclusive) in [orderedIds],
     * working both downwards (forward) and upwards (backward) across rows, photos, and videos,
     * while preserving items already in [baseSelection].
     */
    fun computeRangeSelection(
        orderedIds: List<Long>,
        baseSelection: Set<Long>,
        anchorId: Long,
        currentId: Long
    ): Set<Long> {
        val startIndex = orderedIds.indexOf(anchorId)
        val endIndex = orderedIds.indexOf(currentId)
        if (startIndex < 0 || endIndex < 0) {
            return if (endIndex >= 0) baseSelection + currentId else baseSelection
        }
        val from = minOf(startIndex, endIndex)
        val to = maxOf(startIndex, endIndex)
        val result = LinkedHashSet<Long>(baseSelection.size + (to - from + 1))
        result.addAll(baseSelection)
        for (i in from..to) {
            result.add(orderedIds[i])
        }
        return result
    }

    /**
     * Returns true only when the initial touch-down Y coordinate lies in the
     * bottom 50% of the container. Swiping down from the upper half is rejected.
     */
    fun isVaultPullStartAllowed(downY: Float, containerHeightPx: Float): Boolean {
        if (containerHeightPx <= 0f) return false
        return downY >= containerHeightPx * VAULT_PULL_MIN_START_FRACTION
    }
}
