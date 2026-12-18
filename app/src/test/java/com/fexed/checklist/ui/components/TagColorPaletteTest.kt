package com.fexed.checklist.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TagColorPaletteTest {
    @Test
    fun paletteContainsTwentyEightUniqueColors() {
        assertEquals(28, TagColorPalette.size)
        assertEquals(28, TagColorPalette.distinct().size)
    }

    @Test
    fun pickerPaletteIsOrderedByHue() {
        assertEquals(
            TagColorPaletteChromatic,
            TagColorPaletteChromatic.sortedBy(::tagColorHue)
        )
    }

    @Test
    fun nextTagColorAvoidsMostRecentlyAddedColor() {
        val lastAddedColor = TagColorPalette.first()

        val nextColor = nextTagColor(
            existingColors = listOf(lastAddedColor, TagColorPalette[1]),
            lastAddedColor = lastAddedColor
        )

        assertNotEquals(lastAddedColor, nextColor)
    }

    @Test
    fun nextTagColorMaximizesMinimumPerceptualDistanceAfterAvoidingLastColor() {
        val existingColors = listOf(TagColorPalette[0], TagColorPalette[3], TagColorPalette[7])
        val lastAddedColor = TagColorPalette[0]
        val candidates = TagColorPalette.filterNot { it == lastAddedColor }
        val expected = candidates.maxOf { candidate ->
            existingColors.minOf { existing ->
                perceptualColorDistance(candidate, existing)
            }
        }

        val selected = nextTagColor(existingColors, lastAddedColor)
        val selectedDistance = existingColors.minOf { existing ->
            perceptualColorDistance(selected, existing)
        }

        assertNotEquals(lastAddedColor, selected)
        assertEquals(expected, selectedDistance, 0.0001)
    }
}
