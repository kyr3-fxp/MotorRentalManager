package com.motorrental.feature.reports

import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.RentalStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipInputStream

class ReportFileGeneratorTest {
    private val zone = ZoneId.of("America/Bogota")
    private val first = rental("r1", "2026-12-19T05:00:00Z", RentalStatus.COMPLETED, 1_500L)
    private val second = rental("r2", "2026-12-20T05:00:00Z", RentalStatus.ACTIVE, 0L)

    @Test
    fun `filter uses selected local start dates inclusively`() {
        val selected = ReportFileGenerator.filterByStartDate(
            listOf(first, second), LocalDate.parse("2026-12-19"), LocalDate.parse("2026-12-19"), zone,
        )
        assertEquals(listOf("r1"), selected.map { it.id })
    }

    @Test
    fun `summary counts completed revenue and additional amount exactly`() {
        val summary = ReportFileGenerator.summary(listOf(first, second))
        assertEquals(2, summary.rentalCount)
        assertEquals(11_500L, summary.generatedCop)
        assertEquals(1_500L, summary.additionalCop)
        assertEquals(1, summary.completedCount)
    }

    @Test
    fun `csv contains itemized amounts and report totals`() {
        val csv = ReportFileGenerator.csv(listOf(first, second), zone).toString(Charsets.UTF_8)
        assertTrue(csv.contains("Naranja 7"))
        assertTrue(csv.contains("1500"))
        assertTrue(csv.contains("Total generado (COP)"))
        assertTrue(csv.contains("11500"))
    }

    @Test
    fun `xlsx is a valid zip workbook with report sheet`() {
        val entries = mutableSetOf<String>()
        ZipInputStream(ByteArrayInputStream(ReportFileGenerator.xlsx(listOf(first), zone))).use { zip ->
            while (true) entries += zip.nextEntry?.name ?: break
        }
        assertTrue("xl/worksheets/sheet1.xml" in entries)
        assertTrue("xl/workbook.xml" in entries)
    }

    @Test
    fun `pdf starts with PDF signature`() {
        val bytes = ReportFileGenerator.pdf(listOf(first), zone)
        assertEquals("%PDF-", bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII))
    }

    private fun rental(id: String, started: String, status: RentalStatus, extraCop: Long) = Rental(
        id = id,
        motorcycleId = id,
        motorcycleReferenceSnapshot = "Naranja 7",
        motorcycleColorNameSnapshot = "Naranja",
        motorcycleColorHexSnapshot = 0xFFEA580C,
        startedAt = Instant.parse(started),
        contractedMinutes = 20,
        plannedEndAt = Instant.parse(started).plusSeconds(1_200),
        returnedAt = if (status == RentalStatus.COMPLETED) Instant.parse(started).plusSeconds(1_320) else null,
        extraMinutes = if (extraCop > 0) 3 else 0,
        initialAmountCop = 10_000,
        additionalAmountCop = extraCop,
        totalAmountCop = 10_000 + extraCop,
        status = status,
    )
}
