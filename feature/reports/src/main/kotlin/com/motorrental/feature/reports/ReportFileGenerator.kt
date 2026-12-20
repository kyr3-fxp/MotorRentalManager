package com.motorrental.feature.reports

import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.text.Normalizer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class RentalReportSummary(
    val rentalCount: Int,
    val generatedCop: Long,
    val additionalCop: Long,
    val completedCount: Int,
    val cancelledCount: Int,
)

object ReportFileGenerator {
    private val dateFormat = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val headers = listOf(
        "Fecha del alquiler", "Motocicleta", "Hora de inicio", "Duración contratada (min)",
        "Fin previsto", "Devolución real", "Minutos adicionales", "Precio base (COP)",
        "Valor adicional (COP)", "Total cobrado (COP)", "Estado",
    )

    fun filterByStartDate(rentals: List<Rental>, start: LocalDate, end: LocalDate, zone: ZoneId): List<Rental> =
        rentals.filter { rental ->
            val date = rental.startedAt.atZone(zone).toLocalDate()
            !date.isBefore(start) && !date.isAfter(end)
        }.sortedBy { it.startedAt }

    fun summary(rentals: List<Rental>): RentalReportSummary {
        val completed = rentals.filter { it.status == RentalStatus.COMPLETED }
        return RentalReportSummary(
            rentalCount = rentals.size,
            generatedCop = completed.sumOf { it.totalAmountCop },
            additionalCop = completed.sumOf { it.additionalAmountCop },
            completedCount = completed.size,
            cancelledCount = 0,
        )
    }

    fun csv(rentals: List<Rental>, zone: ZoneId): ByteArray {
        val output = StringBuilder("\uFEFF")
        output.appendLine(headers.joinToString(",") { csvCell(it) })
        rentals.forEach { rental -> output.appendLine(row(rental, zone).joinToString(",") { csvCell(it) }) }
        val sum = summary(rentals)
        output.appendLine()
        listOf(
            "Cantidad total de alquileres" to sum.rentalCount.toString(),
            "Total generado (COP)" to sum.generatedCop.toString(),
            "Total de cobros adicionales (COP)" to sum.additionalCop.toString(),
            "Alquileres finalizados" to sum.completedCount.toString(),
            "Alquileres cancelados" to sum.cancelledCount.toString(),
        ).forEach { (label, value) -> output.appendLine("${csvCell(label)},${csvCell(value)}") }
        return output.toString().toByteArray(Charsets.UTF_8)
    }

    fun xlsx(rentals: List<Rental>, zone: ZoneId): ByteArray {
        val rows = mutableListOf<List<String>>()
        rows.add(headers)
        rentals.forEach { rows.add(row(it, zone)) }
        val sum = summary(rentals)
        rows.add(emptyList())
        rows.add(listOf("Cantidad total de alquileres", sum.rentalCount.toString()))
        rows.add(listOf("Total generado (COP)", sum.generatedCop.toString()))
        rows.add(listOf("Total de cobros adicionales (COP)", sum.additionalCop.toString()))
        rows.add(listOf("Alquileres finalizados", sum.completedCount.toString()))
        rows.add(listOf("Alquileres cancelados", sum.cancelledCount.toString()))

        val xmlRows = rows.mapIndexed { r, cells ->
            val rowNum = r + 1
            val xmlCells = cells.mapIndexedNotNull { c, value ->
                if (value.isEmpty()) null else {
                    val ref = "${columnName(c + 1)}$rowNum"
                    val numeric = (r > 0 && r <= rentals.size && c in 3..3 || r > 0 && r <= rentals.size && c in 6..9 || r >= rentals.size + 3 && c == 1)
                    if (numeric && value.toLongOrNull() != null) {
                        "<c r=\"$ref\"><v>$value</v></c>"
                    } else {
                        "<c r=\"$ref\" t=\"inlineStr\"><is><t>${xml(value)}</t></is></c>"
                    }
                }
            }.joinToString("")
            "<row r=\"$rowNum\">$xmlCells</row>"
        }.joinToString("")
        val worksheet = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$xmlRows</sheetData></worksheet>"""
        val entries = mapOf(
            "[Content_Types].xml" to """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""",
            "_rels/.rels" to """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
            "xl/workbook.xml" to """<?xml version="1.0" encoding="UTF-8"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Reporte" sheetId="1" r:id="rId1"/></sheets></workbook>""",
            "xl/_rels/workbook.xml.rels" to """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""",
            "xl/worksheets/sheet1.xml" to worksheet,
        )
        return ByteArrayOutputStream().use { bytes ->
            ZipOutputStream(bytes).use { zip -> entries.forEach { (name, text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray(Charsets.UTF_8)); zip.closeEntry() } }
            bytes.toByteArray()
        }
    }

    fun pdf(rentals: List<Rental>, zone: ZoneId): ByteArray {
        val allLines = buildList {
            add("REPORTE DE ALQUILERES")
            add("Fecha | Moto | Inicio | Min | Prevista | Devolucion | Extra | Base | Adicional | Total | Estado")
            rentals.forEach { r -> add(row(r, zone).joinToString(" | ")) }
            val sum = summary(rentals)
            add("")
            add("Cantidad total de alquileres: ${sum.rentalCount}")
            add("Total generado: ${sum.generatedCop} COP")
            add("Total de cobros adicionales: ${sum.additionalCop} COP")
            add("Alquileres finalizados: ${sum.completedCount}")
            add("Alquileres cancelados: ${sum.cancelledCount}")
        }
        val pages = allLines.chunked(48).ifEmpty { listOf(listOf("REPORTE DE ALQUILERES", "Sin registros")) }
        val objects = mutableListOf<String>()
        objects += "<< /Type /Catalog /Pages 2 0 R >>"
        val pageObjectIds = pages.indices.map { 4 + it * 2 }
        objects += "<< /Type /Pages /Kids [${pageObjectIds.joinToString(" ") { "$it 0 R" }}] /Count ${pages.size} >>"
        objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"
        pages.forEachIndexed { pageIndex, lines ->
            val pageId = pageObjectIds[pageIndex]
            val contentId = pageId + 1
            val commands = lines.mapIndexed { lineIndex, line ->
                val safeLine = ascii(line).take(160)
                "BT /F1 9 Tf 24 ${565 - lineIndex * 11} Td (${pdfEscape(safeLine)}) Tj ET"
            }.joinToString("\n")
            objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] /Resources << /Font << /F1 3 0 R >> >> /Contents $contentId 0 R >>"
            objects += "<< /Length ${commands.toByteArray(Charsets.US_ASCII).size} >>\nstream\n$commands\nendstream"
        }
        val output = ByteArrayOutputStream()
        fun write(text: String) = output.write(text.toByteArray(Charsets.US_ASCII))
        write("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        objects.forEachIndexed { index, content ->
            offsets += output.size()
            write("${index + 1} 0 obj\n$content\nendobj\n")
        }
        val xrefOffset = output.size()
        write("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.drop(1).forEach { offset -> write("${offset.toString().padStart(10, '0')} 00000 n \n") }
        write("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF")
        return output.toByteArray()
    }

    private fun row(rental: Rental, zone: ZoneId): List<String> = listOf(
        rental.startedAt.atZone(zone).toLocalDate().format(dateFormat),
        rental.motorcycleReferenceSnapshot,
        time(rental.startedAt, zone),
        rental.contractedMinutes.toString(),
        time(rental.plannedEndAt, zone),
        rental.returnedAt?.let { time(it, zone) }.orEmpty(),
        rental.extraMinutes.toString(),
        rental.initialAmountCop.toString(),
        rental.additionalAmountCop.toString(),
        rental.totalAmountCop.toString(),
        when (rental.status) {
            RentalStatus.ACTIVE -> "ALQUILADA"
            RentalStatus.OVERDUE -> "VENCIDA"
            RentalStatus.COMPLETED -> "DEVUELTA"
        },
    )

    private fun time(instant: Instant, zone: ZoneId) = instant.atZone(zone).toLocalTime().format(timeFormat)
    private fun csvCell(value: String) = "\"${value.replace("\"", "\"\"")}\""
    private fun xml(value: String) = value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
    private fun ascii(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("[^\\x20-\\x7E]"), "?")
    private fun pdfEscape(value: String) = value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
    private fun columnName(number: Int): String {
        var n = number
        var result = ""
        while (n > 0) { val rem = (n - 1) % 26; result = ('A' + rem) + result; n = (n - 1) / 26 }
        return result
    }
}
