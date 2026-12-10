package com.artvanced.brickline.export

import com.artvanced.brickline.core.mosaic.BillOfMaterials

/** Bill of materials as RFC-4180 CSV (comma separated, UTF-8, CRLF line ends). */
object CsvExporter {

    val HEADER = listOf("Teilenummer", "Teilname", "Farbname", "BrickLink-Farb-ID", "Rebrickable-Farb-ID", "Anzahl")

    fun toCsv(bom: BillOfMaterials): String {
        val sb = StringBuilder()
        sb.appendRow(HEADER)
        for (e in bom.entries) {
            sb.appendRow(
                listOf(
                    bom.partType.partNumber,
                    bom.partType.partName,
                    e.color.name,
                    e.color.bricklinkId?.toString().orEmpty(),
                    e.color.rebrickableId.toString(),
                    e.count.toString(),
                ),
            )
        }
        return sb.toString()
    }

    private fun StringBuilder.appendRow(cells: List<String>) {
        cells.forEachIndexed { i, c ->
            if (i > 0) append(',')
            append(escape(c))
        }
        append("\r\n")
    }

    fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}
