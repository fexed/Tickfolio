package com.fexed.checklist.ui.components

import com.fexed.checklist.data.model.tagKey
import com.fexed.checklist.data.preferences.TagColorRecord
import kotlin.math.pow
import kotlin.math.sqrt

val TagColorPalette = listOf(
    0xFF795548.toInt(),
    0xFF557A55.toInt(),
    0xFFB85C38.toInt(),
    0xFF8A6D3B.toInt(),
    0xFF4E6A89.toInt(),
    0xFF775477.toInt(),
    0xFF36796F.toInt(),
    0xFF9A5360.toInt(),
    0xFF6F7040.toInt(),
    0xFF4F7176.toInt(),
    0xFFA24E3F.toInt(),
    0xFF5B6D8A.toInt(),
    0xFF80649A.toInt(),
    0xFF8A7032.toInt(),
    0xFF6F4E7C.toInt(),
    0xFF5D7052.toInt(),
    0xFFB26A4A.toInt(),
    0xFF56798F.toInt(),
    0xFF9C6B8C.toInt(),
    0xFF728F6A.toInt(),
    0xFFB07D36.toInt(),
    0xFF4D7777.toInt(),
    0xFF9B584B.toInt(),
    0xFF6472A0.toInt(),
    0xFF866F47.toInt(),
    0xFF4E6B58.toInt(),
    0xFFAA5967.toInt(),
    0xFF6B7F45.toInt()
)

val TagColorPaletteChromatic = TagColorPalette.sortedBy(::tagColorHue)

internal fun tagColorHue(color: Int): Double {
    val red = ((color shr 16) and 0xFF) / 255.0
    val green = ((color shr 8) and 0xFF) / 255.0
    val blue = (color and 0xFF) / 255.0
    val maximum = maxOf(red, green, blue)
    val minimum = minOf(red, green, blue)
    val delta = maximum - minimum
    if (delta == 0.0) return 0.0

    val hue = when (maximum) {
        red -> 60.0 * (((green - blue) / delta) % 6.0)
        green -> 60.0 * ((blue - red) / delta + 2.0)
        else -> 60.0 * ((red - green) / delta + 4.0)
    }
    return if (hue < 0.0) hue + 360.0 else hue
}

internal fun nextTagColor(existingColors: Collection<Int>, lastAddedColor: Int?): Int {
    val candidates = TagColorPalette.filter { it != lastAddedColor }
        .ifEmpty { TagColorPalette }
    if (existingColors.isEmpty()) return candidates.first()

    return candidates.maxByOrNull { candidate ->
        existingColors.minOf { existing ->
            perceptualColorDistance(candidate, existing)
        }
    } ?: candidates.first()
}

internal fun perceptualColorDistance(first: Int, second: Int): Double {
    val firstLab = colorToLab(first)
    val secondLab = colorToLab(second)
    return sqrt(
        (firstLab.first - secondLab.first) * (firstLab.first - secondLab.first) +
            (firstLab.second - secondLab.second) * (firstLab.second - secondLab.second) +
            (firstLab.third - secondLab.third) * (firstLab.third - secondLab.third)
    )
}

private fun colorToLab(color: Int): Triple<Double, Double, Double> {
    fun linearize(channel: Int): Double {
        val value = channel / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

    val red = linearize((color shr 16) and 0xFF)
    val green = linearize((color shr 8) and 0xFF)
    val blue = linearize(color and 0xFF)
    val x = (red * 0.4124 + green * 0.3576 + blue * 0.1805) / 0.95047
    val y = red * 0.2126 + green * 0.7152 + blue * 0.0722
    val z = (red * 0.0193 + green * 0.1192 + blue * 0.9505) / 1.08883

    fun pivot(value: Double): Double =
        if (value > 0.008856) value.pow(1.0 / 3.0) else 7.787 * value + 16.0 / 116.0

    val xPivot = pivot(x)
    val yPivot = pivot(y)
    val zPivot = pivot(z)
    return Triple(
        116.0 * yPivot - 16.0,
        500.0 * (xPivot - yPivot),
        200.0 * (yPivot - zPivot)
    )
}

fun tagColorFor(tag: String, tagColors: Map<String, TagColorRecord>): Int {
    val key = tagKey(tag)
    return tagColors[key]?.colorArgb
        ?: TagColorPalette[Math.floorMod(key.hashCode(), TagColorPalette.size)]
}
