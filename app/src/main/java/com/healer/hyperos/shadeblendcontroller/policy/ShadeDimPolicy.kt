package com.healer.hyperos.shadeblendcontroller.policy

import kotlin.math.roundToInt

/**
 * Pure color and blend-recipe math for HyperOS 4 shade backdrops.
 * Supports bionics Lab soft-light interpolation (keeping mode 106 alpha locked at 0xFF)
 * and linear black scrim modes while keeping Android framework classes out so JVM unit
 * tests can verify every branch directly.
 */
object ShadeDimPolicy {
    const val BLEND_MODE_SRC_OVER = 3
    const val BLEND_MODE_BIONICS_TINT = 21
    const val BLEND_MODE_BIONICS_LAB = 106

    private const val STOCK_BIONICS_LAB_M = 0x0D
    private const val STOCK_BIONICS_LAB_N = 0x80
    private const val STOCK_BIONICS_LAB_B = 0x00

    /** Stock HyperOS 4 soft-light (bionics) array: shade_blend_colors_bionics. */
    val STOCK_BIONICS_BLEND_COLORS = intArrayOf(
        0xFF999999.toInt(), BLEND_MODE_BIONICS_TINT,
        0xFF0D8000.toInt(), BLEND_MODE_BIONICS_LAB,
    )

    /** Stock classic frosted blur array: shade_blend_colors. */
    val STOCK_CLASSIC_BLEND_COLORS = intArrayOf(
        0x52808080, 28,
    )

    fun preservesSaturation(mode: Int): Boolean = mode == 26 || mode == 201

    fun normalizePercent(percent: Float, fallback: Float = DimSettings.DEFAULT_DIM_PERCENT): Float {
        if (!percent.isFinite()) return fallback
        return percent.coerceIn(0f, 100f)
    }

    fun effectiveAnimationDimPercent(dimPercent: Float, animationRatio: Float): Float {
        val ratio = if (animationRatio.isFinite()) animationRatio.coerceIn(0f, 1f) else 0f
        return (normalizePercent(dimPercent) * ratio).coerceIn(0f, 100f)
    }

    fun blackScrimColor(percent: Float, animationRatio: Float = 1f): Int {
        val ratio = if (animationRatio.isFinite()) animationRatio.coerceIn(0f, 1f) else 0f
        val baseAlpha = (255f * normalizePercent(percent) / 100f).roundToInt()
        val alpha = (baseAlpha * ratio).toInt().coerceIn(0, 255)
        return alpha shl 24
    }

    fun scaleColorAlpha(color: Int, percent: Float): Int {
        val factor = normalizePercent(percent) / 100f
        val origAlpha = (color ushr 24) and 0xFF
        val scaledAlpha = (origAlpha * factor).roundToInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (scaledAlpha shl 24)
    }

    /**
     * Build the modified blend color recipe for the given [dimPercent] and [strategy].
     *
     * - [DimStrategy.BIONICS_SOFT_LIGHT]: Keeps mode 106 output alpha locked to 0xFF and
     *   linearly interpolates Lab bounds (R=m, G=n) from identity (0x00, 0xFF) to target
     *   bounds, sanitizing corrupted alpha < 0xFF entries back to stock (0x0D, 0x80, 0x00).
     *   All other modes have their alpha scaled proportionally.
     * - [DimStrategy.LINEAR_SCRIM]: Retains only saturation-preserving modes (26, 201) and
     *   appends a linear black SRC_OVER scrim.
     */
    fun buildBlendColors(
        original: IntArray?,
        dimPercent: Float,
        strategy: DimStrategy = DimStrategy.BIONICS_SOFT_LIGHT,
    ): IntArray {
        val normalized = normalizePercent(dimPercent)
        val source = if (original != null && original.size >= 2) {
            original
        } else {
            STOCK_BIONICS_BLEND_COLORS
        }
        val pairCount = source.size / 2
        return when (strategy) {
            DimStrategy.BIONICS_SOFT_LIGHT -> {
                val t = normalized / 100f
                val result = IntArray(pairCount * 2)
                for (pair in 0 until pairCount) {
                    val idx = pair * 2
                    val origColor = source[idx]
                    val mode = source[idx + 1]
                    result[idx] = if (mode == BLEND_MODE_BIONICS_LAB) {
                        interpolateBionicsLabColor(origColor, t)
                    } else {
                        scaleColorAlpha(origColor, normalized)
                    }
                    result[idx + 1] = mode
                }
                result
            }

            DimStrategy.LINEAR_SCRIM -> {
                val kept = ArrayList<Int>(pairCount * 2 + 2)
                for (pair in 0 until pairCount) {
                    val idx = pair * 2
                    val mode = source[idx + 1]
                    if (preservesSaturation(mode)) {
                        kept.add(source[idx])
                        kept.add(mode)
                    }
                }
                kept.add(blackScrimColor(normalized, 1f))
                kept.add(BLEND_MODE_SRC_OVER)
                kept.toIntArray()
            }
        }
    }

    private fun interpolateBionicsLabColor(origColor: Int, t: Float): Int {
        val origAlpha = (origColor ushr 24) and 0xFF
        val origM = (origColor ushr 16) and 0xFF
        val origN = (origColor ushr 8) and 0xFF
        val origB = origColor and 0xFF

        val useOriginalBounds = origAlpha == 0xFF && origM < origN
        val mTarget = if (useOriginalBounds) origM else STOCK_BIONICS_LAB_M
        val nTarget = if (useOriginalBounds) origN else STOCK_BIONICS_LAB_N
        val bTarget = if (useOriginalBounds) origB else STOCK_BIONICS_LAB_B

        val m = (mTarget * t).roundToInt().coerceIn(0, 255)
        val n = (255f + (nTarget - 255f) * t).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (m shl 16) or (n shl 8) or bTarget
    }

    fun computeWindowDimColor(
        originalColor: Int,
        stockMaxAlpha: Int,
        dimPercent: Float,
        strategy: DimStrategy = DimStrategy.LINEAR_SCRIM,
    ): Int = when (strategy) {
        DimStrategy.BIONICS_SOFT_LIGHT -> scaleColorAlpha(originalColor, dimPercent)
        DimStrategy.LINEAR_SCRIM -> {
            val ratio = if (stockMaxAlpha > 0) {
                ((originalColor ushr 24) and 0xFF).toFloat() / stockMaxAlpha.toFloat()
            } else {
                0f
            }
            blackScrimColor(dimPercent, ratio)
        }
    }

    fun formatRecipeHex(colors: IntArray?): String {
        if (colors == null || colors.isEmpty()) return "[]"
        val sb = StringBuilder("[")
        var i = 0
        while (i + 1 < colors.size) {
            if (i > 0) sb.append(", ")
            sb.append(String.format("#%08X", colors[i]))
            sb.append(" (mode ")
            sb.append(colors[i + 1])
            sb.append(')')
            i += 2
        }
        if (colors.size % 2 != 0) {
            if (colors.size > 1) sb.append(", ")
            sb.append(colors.last())
        }
        sb.append(']')
        return sb.toString()
    }
}
