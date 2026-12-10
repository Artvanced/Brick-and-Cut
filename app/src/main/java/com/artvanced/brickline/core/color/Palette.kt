package com.artvanced.brickline.core.color

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The two supported 1×1 parts. */
enum class PartType(val partNumber: String, val partName: String) {
    TILE_SQUARE("3070b", "Tile 1 x 1 with Groove"),
    TILE_ROUND("98138", "Tile Round 1 x 1"),
}

@Serializable
data class PartAvailability(
    val firstYear: Int? = null,
    val lastYear: Int? = null,
    val current: Boolean = false,
    val elementIds: List<String> = emptyList(),
)

@Serializable
data class PaletteColorDto(
    val rebrickableId: Int,
    val name: String,
    val rgb: String,
    val bricklinkId: Int? = null,
    val legoId: Int? = null,
    val legoName: String? = null,
    val transparent: Boolean = false,
    val finish: String = "solid",
    val current: Boolean = false,
    val parts: Map<String, PartAvailability> = emptyMap(),
)

@Serializable
data class PartDto(val id: String, val type: String, val name: String)

@Serializable
data class PaletteDto(
    val schema: Int = 1,
    val generated: String = "",
    val source: String = "",
    val currentSince: Int = 0,
    val parts: List<PartDto> = emptyList(),
    val colors: List<PaletteColorDto> = emptyList(),
)

/** One LEGO colour with precomputed Lab values. RGB values are approximations. */
data class LegoColor(
    val rebrickableId: Int,
    val name: String,
    /** 0xRRGGBB */
    val rgb: Int,
    val bricklinkId: Int?,
    val legoId: Int?,
    val legoName: String?,
    val transparent: Boolean,
    val finish: String,
    val parts: Map<String, PartAvailability>,
) {
    val lab: FloatArray = Lab.fromRgb(rgb)
    val argb: Int get() = (0xFF shl 24) or rgb
    val isSolid: Boolean get() = finish == "solid"

    fun availableFor(part: PartType): Boolean = parts.containsKey(part.partNumber)
    fun currentFor(part: PartType): Boolean = parts[part.partNumber]?.current == true
}

class Palette(val colors: List<LegoColor>, val currentSince: Int) {

    private val byId = colors.associateBy { it.rebrickableId }

    operator fun get(rebrickableId: Int): LegoColor? = byId[rebrickableId]

    /** Colours in which [part] was produced; optionally only those still in current sets. */
    fun forPart(part: PartType, includeDiscontinued: Boolean): List<LegoColor> =
        colors.filter { it.availableFor(part) && (includeDiscontinued || it.currentFor(part)) }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): Palette {
            val dto = json.decodeFromString(PaletteDto.serializer(), text)
            return Palette(
                colors = dto.colors.map {
                    LegoColor(
                        rebrickableId = it.rebrickableId,
                        name = it.name,
                        rgb = it.rgb.toInt(16),
                        bricklinkId = it.bricklinkId,
                        legoId = it.legoId,
                        legoName = it.legoName,
                        transparent = it.transparent,
                        finish = it.finish,
                        parts = it.parts,
                    )
                },
                currentSince = dto.currentSince,
            )
        }
    }
}

/** Loads palette.json from the bundled assets once. */
class PaletteRepository(private val readAsset: (String) -> String) {
    @Volatile private var cached: Palette? = null

    fun palette(): Palette = cached ?: synchronized(this) {
        cached ?: Palette.parse(readAsset("palette.json")).also { cached = it }
    }
}
