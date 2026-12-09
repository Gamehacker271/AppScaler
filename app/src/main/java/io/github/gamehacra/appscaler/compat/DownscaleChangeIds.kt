package io.github.gamehacra.appscaler.compat

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * AOSP PlatformCompat Change IDs read by WindowManager's CompatModePackages.
 *
 * Unlike GameManagerService, CompatModePackages evaluates these flags for ANY
 * package regardless of ApplicationInfo.category across Android 12–17 (API 31–37)
 * and across any SoC (Snapdragon, MediaTek, Exynos, Tensor, etc.).
 */
object DownscaleChangeIds {
    /** Master gatekeeper Change ID for per-app buffer downscaling. */
    const val DOWNSCALED: Long = 168419799L

    /** Inverse scaling gatekeeper (disabled explicitly so downscaling takes precedence). */
    const val DOWNSCALED_INVERSE: Long = 273564678L

    /** Native AOSP scale steps from 30% to 90% in 5% increments. */
    val SCALE_PERCENT_TO_CHANGE_ID: Map<Int, Long> = linkedMapOf(
        30 to 189970040L,
        35 to 189969749L,
        40 to 189970038L,
        45 to 189969782L,
        50 to 176926741L,
        55 to 189970036L,
        60 to 176926771L,
        65 to 189969744L,
        70 to 176926829L,
        75 to 189969779L,
        80 to 176926753L,
        85 to 189969734L,
        90 to 182811243L
    )

    /**
     * Ordered list of scales supported by the UI.
     * Note: 95% does not exist in AOSP CompatModePackages and is intentionally omitted.
     */
    val SUPPORTED_SCALES_PERCENT: List<Int> = listOf(
        30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 100
    )

    /** All Change IDs managed by AppScaler (gatekeeper + all percentages). */
    val ALL_MANAGED_CHANGE_IDS: Set<Long> = buildSet {
        add(DOWNSCALED)
        addAll(SCALE_PERCENT_TO_CHANGE_ID.values)
    }

    /** Descending list of (percent, changeId) used when querying active scale. */
    val DESCENDING_SCALE_ENTRIES: List<Pair<Int, Long>> =
        SCALE_PERCENT_TO_CHANGE_ID.entries
            .sortedByDescending { it.key }
            .map { it.key to it.value }

    fun percentToChangeId(percent: Int): Long? = SCALE_PERCENT_TO_CHANGE_ID[percent]

    fun snapToSupportedPercent(percent: Int): Int {
        if (percent in SUPPORTED_SCALES_PERCENT) return percent
        return SUPPORTED_SCALES_PERCENT.minBy { abs(it - percent) }
    }

    fun scaledDimensions(nativeWidth: Int, nativeHeight: Int, scalePercent: Int): Pair<Int, Int> {
        if (scalePercent >= 100) return nativeWidth to nativeHeight
        val factor = scalePercent / 100.0
        val w = (nativeWidth * factor).roundToInt().coerceAtLeast(1)
        val h = (nativeHeight * factor).roundToInt().coerceAtLeast(1)
        return w to h
    }

    /**
     * Approximate GPU fragment/pixel reduction percentage: 1 - (scale^2).
     * For example, 70% resolution renders 49% of pixels -> 51% reduction.
     */
    fun gpuPixelReductionPercent(scalePercent: Int): Int {
        if (scalePercent >= 100) return 0
        val factor = scalePercent / 100.0
        return ((1.0 - factor * factor) * 100.0).roundToInt().coerceIn(0, 99)
    }
}
