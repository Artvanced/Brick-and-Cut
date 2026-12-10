package com.artvanced.brickline.core.color

import java.io.File

/** Loads the real, checked-in palette.json (unit tests run with the module dir as working dir). */
object TestPalette {
    val palette: Palette by lazy {
        val candidates = listOf(File("src/main/assets/palette.json"), File("app/src/main/assets/palette.json"))
        Palette.parse(candidates.first { it.exists() }.readText())
    }
}
