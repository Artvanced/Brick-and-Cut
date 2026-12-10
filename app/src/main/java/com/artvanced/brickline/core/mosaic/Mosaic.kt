package com.artvanced.brickline.core.mosaic

import com.artvanced.brickline.core.color.LegoColor
import com.artvanced.brickline.core.color.PartType

/** 1 stud = 8 mm. */
const val STUD_MM = 8.0

/** Raster definition: either baseplates of [plateSize] or a free stud count. */
data class GridSpec(
    /** 16, 32 or 48; null = free size. */
    val plateSize: Int? = 32,
    val platesX: Int = 2,
    val platesY: Int = 2,
    val freeWidth: Int = 64,
    val freeHeight: Int = 64,
) {
    val width: Int get() = plateSize?.let { it * platesX } ?: freeWidth
    val height: Int get() = plateSize?.let { it * platesY } ?: freeHeight

    /** Plate size used for building instructions; free grids are split into 16×16 sections. */
    val sectionSize: Int get() = plateSize ?: FREE_SECTION
    val sectionsX: Int get() = (width + sectionSize - 1) / sectionSize
    val sectionsY: Int get() = (height + sectionSize - 1) / sectionSize

    val widthCm: Double get() = width * STUD_MM / 10.0
    val heightCm: Double get() = height * STUD_MM / 10.0
    val partCount: Int get() = width * height

    companion object {
        val PRESETS = listOf(16, 32, 48)
        const val FREE_SECTION = 16
        const val MAX_PLATES = 12
        const val MIN_FREE = 4
        const val MAX_FREE = 256
    }
}

/** A finished mosaic: one palette index per stud, row-major. */
class Mosaic(
    val width: Int,
    val height: Int,
    val indices: IntArray,
    val colors: List<LegoColor>,
    val partType: PartType,
    val grid: GridSpec,
) {
    fun colorAt(x: Int, y: Int): LegoColor = colors[indices[y * width + x]]

    val billOfMaterials: BillOfMaterials by lazy { BillOfMaterials.from(this) }
}

data class BomEntry(
    val color: LegoColor,
    /** Short code used on the building plan (A, B, …, Z, AA, AB, …). */
    val code: String,
    val count: Int,
)

class BillOfMaterials(val partType: PartType, val entries: List<BomEntry>) {
    val total: Int get() = entries.sumOf { it.count }
    private val codeByColor = entries.associate { it.color.rebrickableId to it.code }
    fun codeOf(color: LegoColor): String = codeByColor[color.rebrickableId] ?: "?"

    companion object {
        fun from(m: Mosaic): BillOfMaterials {
            val counts = IntArray(m.colors.size)
            for (i in m.indices) counts[i]++
            val entries = m.colors.indices
                .filter { counts[it] > 0 }
                .sortedWith(compareByDescending<Int> { counts[it] }.thenBy { m.colors[it].name })
                .mapIndexed { rank, ci -> BomEntry(m.colors[ci], codeFor(rank), counts[ci]) }
            return BillOfMaterials(m.partType, entries)
        }

        /** 0 → A, 25 → Z, 26 → AA, … */
        fun codeFor(index: Int): String {
            var n = index
            val sb = StringBuilder()
            do {
                sb.insert(0, ('A' + n % 26))
                n = n / 26 - 1
            } while (n >= 0)
            return sb.toString()
        }
    }
}
