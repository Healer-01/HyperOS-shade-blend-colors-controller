package com.healer.hyperos.shadeblendcontroller.policy

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadeDimPolicyTest {

    @Test
    fun bionicsSoftLightInterpolatesMode106LabWithOpaqueAlphaAndScalesMode21() {
        val stock = ShadeDimPolicy.STOCK_BIONICS_BLEND_COLORS

        val zero = ShadeDimPolicy.buildBlendColors(stock, 0f, DimStrategy.BIONICS_SOFT_LIGHT)
        assertArrayEquals(intArrayOf(0x00999999, 21, 0xFF00FF00.toInt(), 106), zero)

        val twenty = ShadeDimPolicy.buildBlendColors(stock, 20f)
        assertArrayEquals(intArrayOf(0x33999999, 21, 0xFF03E600.toInt(), 106), twenty)

        val fifty = ShadeDimPolicy.buildBlendColors(stock, 50f, DimStrategy.BIONICS_SOFT_LIGHT)
        assertArrayEquals(intArrayOf(0x80999999.toInt(), 21, 0xFF07C000.toInt(), 106), fifty)

        val eighty = ShadeDimPolicy.buildBlendColors(stock, 80f, DimStrategy.BIONICS_SOFT_LIGHT)
        assertArrayEquals(intArrayOf(0xCC999999.toInt(), 21, 0xFF0A9900.toInt(), 106), eighty)

        val hundred = ShadeDimPolicy.buildBlendColors(stock, 100f, DimStrategy.BIONICS_SOFT_LIGHT)
        assertArrayEquals(stock, hundred)
        assertFalse(hundred === stock)
    }

    @Test
    fun bionicsSoftLightSanitizesHyperLightCorruptedMode106AndInvalidBounds() {
        // HyperLight mutates stock #FF0D8000 into #80007300 (alpha < 0xFF)
        val hyperLightCorrupted = intArrayOf(
            0xFF999999.toInt(), ShadeDimPolicy.BLEND_MODE_BIONICS_TINT,
            0x80007300.toInt(), ShadeDimPolicy.BLEND_MODE_BIONICS_LAB,
        )
        assertArrayEquals(
            intArrayOf(0x00999999, 21, 0xFF00FF00.toInt(), 106),
            ShadeDimPolicy.buildBlendColors(hyperLightCorrupted, 0f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertArrayEquals(
            intArrayOf(0x80999999.toInt(), 21, 0xFF07C000.toInt(), 106),
            ShadeDimPolicy.buildBlendColors(hyperLightCorrupted, 50f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertArrayEquals(
            intArrayOf(0xFF999999.toInt(), 21, 0xFF0D8000.toInt(), 106),
            ShadeDimPolicy.buildBlendColors(hyperLightCorrupted, 100f, DimStrategy.BIONICS_SOFT_LIGHT),
        )

        // Invalid bounds where origM >= origN should also fall back to clean stock bounds
        val invertedBounds = intArrayOf(0xFF901000.toInt(), 106)
        assertArrayEquals(
            intArrayOf(0xFF0D8000.toInt(), 106),
            ShadeDimPolicy.buildBlendColors(invertedBounds, 100f, DimStrategy.BIONICS_SOFT_LIGHT),
        )

        // Valid custom opaque Lab bounds (m < n) with non-zero B channel are honored
        val customBounds = intArrayOf(0xFF109020.toInt(), 106)
        assertArrayEquals(
            intArrayOf(0xFF00FF20.toInt(), 106),
            ShadeDimPolicy.buildBlendColors(customBounds, 0f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertArrayEquals(
            intArrayOf(0xFF109020.toInt(), 106),
            ShadeDimPolicy.buildBlendColors(customBounds, 100f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
    }

    @Test
    fun bionicsSoftLightScalesClassicAndForcePassBlurRecipes() {
        val classic = ShadeDimPolicy.STOCK_CLASSIC_BLEND_COLORS
        assertArrayEquals(
            intArrayOf(0x00808080, 28),
            ShadeDimPolicy.buildBlendColors(classic, 0f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        val classicHalf = ShadeDimPolicy.buildBlendColors(classic, 50f, DimStrategy.BIONICS_SOFT_LIGHT)
        assertArrayEquals(intArrayOf(0x29808080, 28), classicHalf)
        assertFalse(classicHalf === classic)
        assertArrayEquals(
            classic,
            ShadeDimPolicy.buildBlendColors(classic, 100f, DimStrategy.BIONICS_SOFT_LIGHT),
        )

        val forcePassBlurDim = intArrayOf(0x59555555, 9)
        assertArrayEquals(
            intArrayOf(0x00555555, 9),
            ShadeDimPolicy.buildBlendColors(forcePassBlurDim, 0f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertArrayEquals(
            intArrayOf(0x12555555, 9),
            ShadeDimPolicy.buildBlendColors(forcePassBlurDim, 20f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        val forcePassHundred = ShadeDimPolicy.buildBlendColors(
            forcePassBlurDim,
            100f,
            DimStrategy.BIONICS_SOFT_LIGHT,
        )
        assertArrayEquals(forcePassBlurDim, forcePassHundred)
        assertFalse(forcePassHundred === forcePassBlurDim)
    }

    @Test
    fun buildBlendColorsFallsBackToStockBionicsWhenInputNullOrTooShort() {
        val fromNull = ShadeDimPolicy.buildBlendColors(null, 20f)
        assertArrayEquals(intArrayOf(0x33999999, 21, 0xFF03E600.toInt(), 106), fromNull)

        val fromShort = ShadeDimPolicy.buildBlendColors(intArrayOf(0xFF999999.toInt()), 0f)
        assertArrayEquals(intArrayOf(0x00999999, 21, 0xFF00FF00.toInt(), 106), fromShort)
    }

    @Test
    fun linearScrimStripsNonSaturationModesAndAppendsBlackSrcOverScrim() {
        val stock = ShadeDimPolicy.STOCK_BIONICS_BLEND_COLORS
        assertArrayEquals(
            intArrayOf(0x00000000, ShadeDimPolicy.BLEND_MODE_SRC_OVER),
            ShadeDimPolicy.buildBlendColors(stock, 0f, DimStrategy.LINEAR_SCRIM),
        )
        assertArrayEquals(
            intArrayOf(0x33000000, ShadeDimPolicy.BLEND_MODE_SRC_OVER),
            ShadeDimPolicy.buildBlendColors(stock, 20f, DimStrategy.LINEAR_SCRIM),
        )
        assertArrayEquals(
            intArrayOf(0xCC000000.toInt(), ShadeDimPolicy.BLEND_MODE_SRC_OVER),
            ShadeDimPolicy.buildBlendColors(stock, 80f, DimStrategy.LINEAR_SCRIM),
        )
        assertArrayEquals(
            intArrayOf(0xFF000000.toInt(), ShadeDimPolicy.BLEND_MODE_SRC_OVER),
            ShadeDimPolicy.buildBlendColors(stock, 100f, DimStrategy.LINEAR_SCRIM),
        )

        // Classic mode 28 and forcePassBlur mode 9 are stripped too
        assertArrayEquals(
            intArrayOf(0x33000000, 3),
            ShadeDimPolicy.buildBlendColors(
                ShadeDimPolicy.STOCK_CLASSIC_BLEND_COLORS,
                20f,
                DimStrategy.LINEAR_SCRIM,
            ),
        )
        assertArrayEquals(
            intArrayOf(0x33000000, 3),
            ShadeDimPolicy.buildBlendColors(intArrayOf(0x59555555, 9), 20f, DimStrategy.LINEAR_SCRIM),
        )
    }

    @Test
    fun linearScrimRetainsSaturationModesWhileBionicsScalesOtherModes() {
        assertTrue(ShadeDimPolicy.preservesSaturation(26))
        assertTrue(ShadeDimPolicy.preservesSaturation(201))
        assertFalse(ShadeDimPolicy.preservesSaturation(ShadeDimPolicy.BLEND_MODE_SRC_OVER))
        assertFalse(ShadeDimPolicy.preservesSaturation(9))
        assertFalse(ShadeDimPolicy.preservesSaturation(ShadeDimPolicy.BLEND_MODE_BIONICS_TINT))
        assertFalse(ShadeDimPolicy.preservesSaturation(28))
        assertFalse(ShadeDimPolicy.preservesSaturation(ShadeDimPolicy.BLEND_MODE_BIONICS_LAB))

        val mixed = intArrayOf(
            0xFF808080.toInt(), 26,
            0xFF999999.toInt(), 21,
            0xFF0D8000.toInt(), 106,
            0xCC445566.toInt(), 201,
        )
        assertArrayEquals(
            intArrayOf(
                0xFF808080.toInt(), 26,
                0xCC445566.toInt(), 201,
                0x33000000, 3,
            ),
            ShadeDimPolicy.buildBlendColors(mixed, 20f, DimStrategy.LINEAR_SCRIM),
        )
        assertArrayEquals(
            intArrayOf(
                0x80808080.toInt(), 26,
                0x80999999.toInt(), 21,
                0xFF07C000.toInt(), 106,
                0x66445566, 201,
            ),
            ShadeDimPolicy.buildBlendColors(mixed, 50f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
    }

    @Test
    fun windowDimColorSupportsBothStrategiesAndNormalizesOutOfRangeInputs() {
        // Default strategy remains LINEAR_SCRIM for backward compatibility
        assertEquals(0, ShadeDimPolicy.computeWindowDimColor(0x66000000, 0x66, 0f))
        assertEquals(0x33000000, ShadeDimPolicy.computeWindowDimColor(0x66000000, 0x66, 20f))
        assertEquals(0x19000000, ShadeDimPolicy.computeWindowDimColor(0x33000000, 0x66, 20f))
        assertEquals(
            0xFF000000.toInt(),
            ShadeDimPolicy.computeWindowDimColor(0x66112233, 0x66, 100f, DimStrategy.LINEAR_SCRIM),
        )
        assertEquals(0, ShadeDimPolicy.computeWindowDimColor(0, 0x66, 100f))

        // BIONICS_SOFT_LIGHT scales original alpha proportionally and preserves stock RGB
        assertEquals(
            0x00112233,
            ShadeDimPolicy.computeWindowDimColor(0x66112233, 0x66, 0f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertEquals(
            0x33112233,
            ShadeDimPolicy.computeWindowDimColor(0x66112233, 0x66, 50f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertEquals(
            0x66112233,
            ShadeDimPolicy.computeWindowDimColor(0x66112233, 0x66, 100f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertEquals(
            0x1A112233,
            ShadeDimPolicy.computeWindowDimColor(0x33112233, 0x66, 50f, DimStrategy.BIONICS_SOFT_LIGHT),
        )
        assertEquals(
            0,
            ShadeDimPolicy.computeWindowDimColor(0, 0x66, 100f, DimStrategy.BIONICS_SOFT_LIGHT),
        )

        assertEquals(0f, ShadeDimPolicy.normalizePercent(-12f), 0.001f)
        assertEquals(100f, ShadeDimPolicy.normalizePercent(250f), 0.001f)
        assertEquals(20f, ShadeDimPolicy.normalizePercent(Float.NaN), 0.001f)
        assertEquals(20f, ShadeDimPolicy.normalizePercent(Float.POSITIVE_INFINITY), 0.001f)
    }

    @Test
    fun dimStrategyFromStorageAndSanitizedSettingsMaintainBackwardCompatibility() {
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, DimStrategy.fromStorage("BIONICS_SOFT_LIGHT"))
        assertEquals(DimStrategy.LINEAR_SCRIM, DimStrategy.fromStorage("LINEAR_SCRIM"))
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, DimStrategy.fromStorage(null))
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, DimStrategy.fromStorage(""))
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, DimStrategy.fromStorage("SCALE_STOCK_ALPHA"))
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, DimStrategy.fromStorage("LEGACY_UNKNOWN"))

        val defaults = DimSettings()
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, defaults.dimStrategy)
        assertEquals("dim_strategy", SettingsContract.KEY_DIM_STRATEGY)

        val clampedLow = DimSettings(
            enabled = true,
            dimPercent = -5f,
            dimStrategy = DimStrategy.LINEAR_SCRIM,
        ).sanitized()
        assertEquals(0f, clampedLow.dimPercent, 0.001f)
        assertEquals(DimStrategy.LINEAR_SCRIM, clampedLow.dimStrategy)

        val clampedHigh = DimSettings(enabled = true, dimPercent = 120f).sanitized()
        assertEquals(100f, clampedHigh.dimPercent, 0.001f)
        assertEquals(DimStrategy.BIONICS_SOFT_LIGHT, clampedHigh.dimStrategy)

        val recipe = ShadeDimPolicy.buildBlendColors(
            ShadeDimPolicy.STOCK_BIONICS_BLEND_COLORS,
            20f,
        )
        assertEquals(
            "[#33999999 (mode 21), #FF03E600 (mode 106)]",
            ShadeDimPolicy.formatRecipeHex(recipe),
        )
        assertEquals("[]", ShadeDimPolicy.formatRecipeHex(null))
    }

    @Test
    fun effectiveAnimationDimPercentClampsAndFoldsRatioCleanly() {
        assertEquals(100f, ShadeDimPolicy.effectiveAnimationDimPercent(100f, 1.0f), 0.001f)
        assertEquals(50f, ShadeDimPolicy.effectiveAnimationDimPercent(100f, 0.5f), 0.001f)
        assertEquals(10f, ShadeDimPolicy.effectiveAnimationDimPercent(20f, 0.5f), 0.001f)
        assertEquals(0.2f, ShadeDimPolicy.effectiveAnimationDimPercent(20f, 0.01f), 0.001f)
        assertEquals(0f, ShadeDimPolicy.effectiveAnimationDimPercent(100f, 0.0f), 0.001f)
        assertEquals(0f, ShadeDimPolicy.effectiveAnimationDimPercent(80f, -0.5f), 0.001f)
        assertEquals(80f, ShadeDimPolicy.effectiveAnimationDimPercent(80f, 1.5f), 0.001f)
        assertEquals(0f, ShadeDimPolicy.effectiveAnimationDimPercent(80f, Float.NaN), 0.001f)
        assertEquals(0f, ShadeDimPolicy.effectiveAnimationDimPercent(80f, Float.POSITIVE_INFINITY), 0.001f)
        assertEquals(20f, ShadeDimPolicy.effectiveAnimationDimPercent(Float.NaN, 1.0f), 0.001f)
        assertEquals(100f, ShadeDimPolicy.effectiveAnimationDimPercent(150f, 1.0f), 0.001f)
    }

    @Test
    fun closingAnimationRampKeepsMode106OpaqueInBionicsAndFadesLinearScrim() {
        val stock = ShadeDimPolicy.STOCK_BIONICS_BLEND_COLORS
        val ratios = floatArrayOf(1.0f, 0.5f, 0.1f, 0.01f, 0.0f)

        val expectedBionicsAt100 = arrayOf(
            intArrayOf(0xFF999999.toInt(), 21, 0xFF0D8000.toInt(), 106),
            intArrayOf(0x80999999.toInt(), 21, 0xFF07C000.toInt(), 106),
            intArrayOf(0x1A999999, 21, 0xFF01F200.toInt(), 106),
            intArrayOf(0x03999999, 21, 0xFF00FE00.toInt(), 106),
            intArrayOf(0x00999999, 21, 0xFF00FF00.toInt(), 106),
        )
        val expectedLinearAt100 = arrayOf(
            intArrayOf(0xFF000000.toInt(), 3),
            intArrayOf(0x80000000.toInt(), 3),
            intArrayOf(0x1A000000, 3),
            intArrayOf(0x03000000, 3),
            intArrayOf(0x00000000, 3),
        )

        var prevM = 255
        var prevN = 0
        for (i in ratios.indices) {
            val effectiveDim = ShadeDimPolicy.effectiveAnimationDimPercent(100f, ratios[i])
            val bionics = ShadeDimPolicy.buildBlendColors(
                original = stock,
                dimPercent = effectiveDim,
                strategy = DimStrategy.BIONICS_SOFT_LIGHT,
            )
            assertArrayEquals("bionics mismatch at ratio=${ratios[i]}", expectedBionicsAt100[i], bionics)

            val labColor = bionics[2]
            assertEquals(0xFF, (labColor ushr 24) and 0xFF)
            val m = (labColor ushr 16) and 0xFF
            val n = (labColor ushr 8) and 0xFF
            assertTrue("m should not increase while closing", m <= prevM)
            assertTrue("n should not decrease while closing", n >= prevN)
            prevM = m
            prevN = n

            val linear = ShadeDimPolicy.buildBlendColors(
                original = stock,
                dimPercent = effectiveDim,
                strategy = DimStrategy.LINEAR_SCRIM,
            )
            assertArrayEquals("linear mismatch at ratio=${ratios[i]}", expectedLinearAt100[i], linear)
        }

        // Also verify typical user setting (20%) keeps mode 106 opaque across the entire closing ramp
        for (ratio in ratios) {
            val effectiveDim = ShadeDimPolicy.effectiveAnimationDimPercent(20f, ratio)
            val bionics = ShadeDimPolicy.buildBlendColors(stock, effectiveDim, DimStrategy.BIONICS_SOFT_LIGHT)
            assertEquals(0xFF, (bionics[2] ushr 24) and 0xFF)
            if (ratio == 0.0f) {
                assertArrayEquals(intArrayOf(0x00999999, 21, 0xFF00FF00.toInt(), 106), bionics)
            }
        }
    }
}
