package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.model.ExcelSheet
import com.example.model.ExcelWorkbook
import com.example.model.PptPresentation
import com.example.model.PptSlide
import com.example.model.TextDocument
import com.example.model.WordDocument
import com.example.model.WordElement
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object OfficeEngine {

    private fun newParser(xmlContent: String): XmlPullParser {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = true
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xmlContent))
        return parser
    }

    private fun getAttr(parser: XmlPullParser, localName: String): String? {
        parser.getAttributeValue(null, localName)?.let { return it }
        for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i) == localName) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }

    private fun escapeXml(input: String): String {
        return input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun extractNumericSuffix(path: String): Int {
        val match = Regex("(\\d+)\\.xml$", RegexOption.IGNORE_CASE).find(path)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE
    }

    private fun columnRefToIndex(ref: String?): Int {
        if (ref.isNullOrBlank()) return -1
        var col = 0
        var hasLetters = false
        for (ch in ref) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                hasLetters = true
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return if (hasLetters) col - 1 else -1
    }

    private fun indexToColumnLetters(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A' + rem))
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun extractReadableTextFromBinary(file: File): List<String> {
        val bytes = try {
            file.readBytes()
        } catch (_: Exception) {
            return emptyList()
        }
        if (bytes.isEmpty()) return emptyList()

        val result = linkedSetOf<String>()

        // 1. Check if text/HTML disguised as .xls/.doc
        val head = String(bytes, 0, minOf(bytes.size, 2048), Charsets.UTF_8)
        if (head.contains("<table", ignoreCase = true) || head.contains("<html", ignoreCase = true)) {
            val cleaned = String(bytes, Charsets.UTF_8)
                .replace(Regex("(?is)<style.*?</style>"), " ")
                .replace(Regex("(?is)<script.*?</script>"), " ")
                .replace(Regex("(?i)<tr[^>]*>"), "\n")
                .replace(Regex("(?i)</t[dh]>"), "\t")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&nbsp;", " ")
            return cleaned.lines().map { it.trim() }.filter { it.isNotBlank() }
        }

        // 2. Check RTF
        if (head.trimStart().startsWith("{\\rtf", ignoreCase = true)) {
            val text = String(bytes, Charsets.UTF_8)
                .replace(Regex("\\\\par\\b"), "\n")
                .replace(Regex("\\\\tab\\b"), "\t")
                .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
                .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
                .replace("{", "")
                .replace("}", "")
            return text.lines().map { it.trim() }.filter { it.isNotBlank() }
        }

        // 3. Extract UTF-16LE readable strings (common in legacy OLE2 .doc / .xls / .ppt)
        val utf16Buf = StringBuilder()
        var i = 0
        while (i + 1 < bytes.size) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt() and 0xFF
            val code = lo or (hi shl 8)
            val isPrintable = (code in 32..126) || code == 9 || code == 10 || code == 13 || (code in 0x00A0..0x024F)
            if (isPrintable && hi == 0) {
                utf16Buf.append(code.toChar())
                i += 2
            } else {
                if (utf16Buf.length >= 4) {
                    val s = utf16Buf.toString().trim()
                    if (isMeaningfulText(s)) result.add(s)
                }
                utf16Buf.clear()
                i += 2
            }
        }
        if (utf16Buf.length >= 4) {
            val s = utf16Buf.toString().trim()
            if (isMeaningfulText(s)) result.add(s)
        }

        // 4. Extract ASCII printable runs as fallback
        if (result.size < 3) {
            val asciiBuf = StringBuilder()
            for (b in bytes) {
                val c = b.toInt() and 0xFF
                if (c in 32..126 || c == 9 || c == 10 || c == 13) {
                    asciiBuf.append(c.toChar())
                } else {
                    if (asciiBuf.length >= 5) {
                        val s = asciiBuf.toString().trim()
                        if (isMeaningfulText(s)) result.add(s)
                    }
                    asciiBuf.clear()
                }
            }
            if (asciiBuf.length >= 5) {
                val s = asciiBuf.toString().trim()
                if (isMeaningfulText(s)) result.add(s)
            }
        }

        return result.toList()
    }

    private fun isMeaningfulText(s: String): Boolean {
        if (s.length < 3) return false
        val oleNoise = listOf(
            "Root Entry", "SummaryInformation", "DocumentSummaryInformation",
            "WordDocument", "Workbook", "PowerPoint Document", "Current User",
            "Pictures", "1Table", "0Table", "CompObj", "MsoDataStore"
        )
        if (oleNoise.any { s.equals(it, ignoreCase = true) }) return false
        val alphaNumCount = s.count { it.isLetterOrDigit() }
        return alphaNumCount >= 3 && alphaNumCount.toFloat() / s.length > 0.4f
    }

    // --- EXCEL & CSV ---

    fun parseExcelWorkbook(file: File): ExcelWorkbook {
        val fileName = file.name
        if (file.extension.lowercase() == "csv" || file.extension.lowercase() == "tsv") {
            return parseCsvWorkbook(file)
        }

        return try {
            ZipFile(file).use { zip ->
                val sharedStrings = parseSharedStrings(zip)
                val sheetTargets = resolveWorkbookSheets(zip)
                val sheets = mutableListOf<ExcelSheet>()

                for ((sheetName, entryPath) in sheetTargets) {
                    val entry = zip.getEntry(entryPath) ?: continue
                    val xmlContent = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    val (headers, rows) = parseSheetXml(xmlContent, sharedStrings)
                    sheets.add(ExcelSheet(sheetName, headers, rows))
                }

                if (sheets.isEmpty()) {
                    ExcelWorkbook(
                        fileName,
                        listOf(ExcelSheet("Sheet 1", listOf("Column A", "Column B"), emptyList()))
                    )
                } else {
                    ExcelWorkbook(fileName, sheets)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Check HTML-disguised-as-.xls or legacy binary .xls
            val extracted = extractReadableTextFromBinary(file)
            if (extracted.isNotEmpty()) {
                val rows = extracted.map { line ->
                    when {
                        line.contains("\t") -> line.split("\t").map { it.trim() }
                        line.contains(",") -> line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)".toRegex()).map { it.trim(' ', '"') }
                        else -> listOf(line)
                    }
                }
                val maxCols = rows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                val headers = rows.first().let { first ->
                    if (first.size < maxCols) first + List(maxCols - first.size) { "" } else first
                }
                val dataRows = if (rows.size > 1) {
                    rows.drop(1).map { r -> if (r.size < maxCols) r + List(maxCols - r.size) { "" } else r }
                } else emptyList()
                ExcelWorkbook(fileName, listOf(ExcelSheet("Sheet 1", headers, dataRows)))
            } else {
                ExcelWorkbook(fileName, listOf(ExcelSheet("Sheet 1", listOf("Column A"), listOf(listOf("Unable to decode legacy spreadsheet")))))
            }
        }
    }

    private fun resolveWorkbookSheets(zip: ZipFile): List<Pair<String, String>> {
        val result = mutableListOf<Pair<String, String>>()
        try {
            val relMap = mutableMapOf<String, String>()
            zip.getEntry("xl/_rels/workbook.xml.rels")?.let { relsEntry ->
                val relXml = zip.getInputStream(relsEntry).bufferedReader().use { it.readText() }
                val parser = newParser(relXml)
                var ev = parser.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && parser.name == "Relationship") {
                        val id = getAttr(parser, "Id")
                        val target = getAttr(parser, "Target")
                        if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                            val normalized = if (target.startsWith("/")) target.drop(1)
                            else if (target.startsWith("xl/")) target
                            else "xl/$target"
                            relMap[id] = normalized
                        }
                    }
                    ev = parser.next()
                }
            }

            zip.getEntry("xl/workbook.xml")?.let { wbEntry ->
                val wbXml = zip.getInputStream(wbEntry).bufferedReader().use { it.readText() }
                val parser = newParser(wbXml)
                var ev = parser.eventType
                var idx = 1
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && parser.name == "sheet") {
                        val name = getAttr(parser, "name") ?: "Sheet $idx"
                        val rId = getAttr(parser, "id")
                        val path = if (rId != null && relMap.containsKey(rId)) {
                            relMap[rId]!!
                        } else {
                            "xl/worksheets/sheet$idx.xml"
                        }
                        if (zip.getEntry(path) != null) {
                            result.add(name to path)
                        }
                        idx++
                    }
                    ev = parser.next()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (result.isEmpty()) {
            val entries = zip.entries().asSequence()
                .filter { it.name.startsWith("xl/worksheets/sheet", ignoreCase = true) && it.name.endsWith(".xml", ignoreCase = true) }
                .sortedBy { extractNumericSuffix(it.name) }
                .toList()
            entries.forEachIndexed { idx, entry ->
                result.add("Sheet ${idx + 1}" to entry.name)
            }
        }
        return result
    }

    private fun parseSharedStrings(zip: ZipFile): List<String> {
        val strings = mutableListOf<String>()
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return strings
        val xmlContent = zip.getInputStream(entry).bufferedReader().use { it.readText() }
        val parser = newParser(xmlContent)

        var eventType = parser.eventType
        var inText = false
        var inPhonetic = false
        val currentStr = StringBuilder()

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> currentStr.clear()
                        "rPh" -> inPhonetic = true
                        "t" -> if (!inPhonetic) inText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText && !inPhonetic) currentStr.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inText = false
                        "rPh" -> inPhonetic = false
                        "si" -> strings.add(currentStr.toString())
                    }
                }
            }
            eventType = parser.next()
        }
        return strings
    }

    private fun parseSheetXml(xmlContent: String, sharedStrings: List<String>): Pair<List<String>, List<List<String>>> {
        val parser = newParser(xmlContent)

        val allRows = mutableListOf<MutableList<String>>()
        var currentRow = mutableListOf<String>()
        var inRow = false
        var inCell = false
        var inValue = false
        var inInlineStr = false
        var inInlineText = false
        var cellType: String? = null
        var targetColIdx = -1
        var cellValue = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            inRow = true
                            currentRow = mutableListOf()
                        }
                        "c" -> {
                            inCell = true
                            inValue = false
                            inInlineStr = false
                            inInlineText = false
                            cellType = getAttr(parser, "t")
                            val ref = getAttr(parser, "r")
                            targetColIdx = columnRefToIndex(ref)
                            cellValue = StringBuilder()
                        }
                        "v" -> if (inCell) inValue = true
                        "is" -> if (inCell) inInlineStr = true
                        "t" -> if (inCell && inInlineStr) inInlineText = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) {
                        cellValue.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "is" -> inInlineStr = false
                        "c" -> {
                            inCell = false
                            val raw = cellValue.toString().trim()
                            val parsed = when (cellType) {
                                "s" -> {
                                    val idx = raw.toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                                }
                                "b" -> if (raw == "1") "TRUE" else "FALSE"
                                else -> raw
                            }
                            if (targetColIdx >= 0) {
                                while (currentRow.size < targetColIdx) {
                                    currentRow.add("")
                                }
                                if (currentRow.size == targetColIdx) {
                                    currentRow.add(parsed)
                                } else {
                                    currentRow[targetColIdx] = parsed
                                }
                            } else {
                                currentRow.add(parsed)
                            }
                        }
                        "row" -> {
                            inRow = false
                            if (currentRow.isNotEmpty() && currentRow.any { it.isNotBlank() }) {
                                allRows.add(currentRow)
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        if (allRows.isEmpty()) {
            return Pair(listOf("Column A", "Column B"), emptyList())
        }

        val maxCols = allRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val normalized = allRows.map { row ->
            if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row.toList()
        }

        val headers = normalized.first().mapIndexed { idx, h ->
            h.ifBlank { "Column ${indexToColumnLetters(idx)}" }
        }
        val dataRows = if (normalized.size > 1) normalized.drop(1) else emptyList()
        return Pair(headers, dataRows)
    }

    private fun parseCsvWorkbook(file: File): ExcelWorkbook {
        val lines = file.readLines().filter { it.isNotBlank() }
        if (lines.isEmpty()) {
            return ExcelWorkbook(file.name, listOf(ExcelSheet("Sheet 1", listOf("Column A"), emptyList())))
        }
        val firstLine = lines.first()
        val delimiter = when {
            file.extension.lowercase() == "tsv" || firstLine.count { it == '\t' } > firstLine.count { it == ',' } -> '\t'
            firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
            else -> ','
        }
        val regex = Regex("$delimiter(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")
        val parsedRows = lines.map { line ->
            line.split(regex).map { it.trim().removeSurrounding("\"").replace("\"\"", "\"") }
        }
        val maxCols = parsedRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
        val normalized = parsedRows.map { r ->
            if (r.size < maxCols) r + List(maxCols - r.size) { "" } else r
        }
        val headers = normalized.first()
        val dataRows = if (normalized.size > 1) normalized.drop(1) else emptyList()
        return ExcelWorkbook(file.name, listOf(ExcelSheet("Sheet 1", headers, dataRows)))
    }

    fun saveExcelWorkbook(workbook: ExcelWorkbook, outputFile: File): Boolean {
        return try {
            if (outputFile.extension.lowercase() == "csv") {
                val firstSheet = workbook.sheets.firstOrNull() ?: return false
                return exportExcelToCsv(firstSheet, outputFile)
            }

            val sheets = workbook.sheets.ifEmpty {
                listOf(ExcelSheet("Sheet 1", listOf("Column A"), emptyList()))
            }

            val contentTypesOverrides = sheets.indices.joinToString("\n") { i ->
                """  <Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$contentTypesOverrides
</Types>"""

            val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

            val wbSheetsXml = sheets.mapIndexed { idx, s ->
                """    <sheet name="${escapeXml(s.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
            }.joinToString("\n")

            val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$wbSheetsXml
  </sheets>
</workbook>"""

            val wbRelsEntries = sheets.indices.joinToString("\n") { idx ->
                """  <Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
            }
            val wbRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$wbRelsEntries
</Relationships>"""

            FileOutputStream(outputFile).use { fos ->
                ZipOutputStream(fos).use { zos ->
                    zos.putNextEntry(ZipEntry("[Content_Types].xml"))
                    zos.write(contentTypesXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("_rels/.rels"))
                    zos.write(rootRelsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("xl/workbook.xml"))
                    zos.write(workbookXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
                    zos.write(wbRelsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    sheets.forEachIndexed { idx, sheet ->
                        val allRows = listOf(sheet.headers) + sheet.rows
                        val sheetXml = buildString {
                            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                            append("\n<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">\n<sheetData>\n")
                            allRows.forEachIndexed { rIdx, row ->
                                val rowNum = rIdx + 1
                                append("<row r=\"$rowNum\">")
                                row.forEachIndexed { cIdx, cellVal ->
                                    val cellRef = "${indexToColumnLetters(cIdx)}$rowNum"
                                    val num = cellVal.toDoubleOrNull()
                                    if (num != null && !cellVal.startsWith("0") && cellVal.isNotEmpty()) {
                                        append("<c r=\"$cellRef\"><v>${escapeXml(cellVal)}</v></c>")
                                    } else {
                                        append("<c r=\"$cellRef\" t=\"inlineStr\"><is><t>${escapeXml(cellVal)}</t></is></c>")
                                    }
                                }
                                append("</row>\n")
                            }
                            append("</sheetData>\n</worksheet>")
                        }
                        zos.putNextEntry(ZipEntry("xl/worksheets/sheet${idx + 1}.xml"))
                        zos.write(sheetXml.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun exportExcelToCsv(sheet: ExcelSheet, outputFile: File): Boolean {
        return try {
            outputFile.printWriter().use { writer ->
                writer.println(sheet.headers.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" })
                for (row in sheet.rows) {
                    writer.println(row.joinToString(",") { "\"${it.replace("\"", "\"\"")}\"" })
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun exportExcelToPdf(sheet: ExcelSheet, outputFile: File): Boolean {
        val document = PdfDocument()
        try {
            val pageWidth = 842
            val pageHeight = 595
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val titlePaint = Paint().apply {
                color = Color.rgb(79, 70, 229)
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val headerPaint = Paint().apply {
                color = Color.BLACK
                textSize = 11f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val cellPaint = Paint().apply {
                color = Color.DKGRAY
                textSize = 10f
                isAntiAlias = true
            }
            val bgPaint = Paint().apply {
                color = Color.rgb(238, 242, 255)
            }
            val linePaint = Paint().apply {
                color = Color.LTGRAY
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }

            canvas.drawText("DocMaster Export: ${sheet.name}", 40f, 40f, titlePaint)

            var startY = 70f
            val colCount = sheet.headers.size.coerceAtLeast(1)
            val colWidth = (pageWidth - 80f) / colCount
            val rowHeight = 24f

            canvas.drawRect(40f, startY, pageWidth - 40f, startY + rowHeight, bgPaint)
            for ((colIdx, header) in sheet.headers.withIndex()) {
                val x = 45f + (colIdx * colWidth)
                val truncated = if (header.length > 20) header.take(18) + "…" else header
                canvas.drawText(truncated, x, startY + 16f, headerPaint)
            }
            canvas.drawRect(40f, startY, pageWidth - 40f, startY + rowHeight, linePaint)
            startY += rowHeight

            for (row in sheet.rows.take(20)) {
                for (colIdx in 0 until colCount) {
                    val cellText = if (colIdx in row.indices) row[colIdx] else ""
                    val x = 45f + (colIdx * colWidth)
                    val truncated = if (cellText.length > 20) cellText.take(18) + "…" else cellText
                    canvas.drawText(truncated, x, startY + 16f, cellPaint)
                }
                canvas.drawRect(40f, startY, pageWidth - 40f, startY + rowHeight, linePaint)
                startY += rowHeight
            }

            document.finishPage(page)
            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            document.close()
        }
    }

    // --- WORD (DOCX & DOC) ---

    fun parseWordDocument(file: File): WordDocument {
        val fileName = file.name
        val elements = mutableListOf<WordElement>()
        try {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry("word/document.xml")
                if (entry != null) {
                    val xmlContent = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    val parser = newParser(xmlContent)

                    var eventType = parser.eventType
                    var inParagraph = false
                    var inRunText = false
                    var isHeading = false
                    var isBullet = false
                    var currentText = StringBuilder()

                    // Table tracking
                    var inTable = false
                    var currentTableRows = mutableListOf<MutableList<String>>()
                    var currentRowCells = mutableListOf<String>()
                    var currentCellText = StringBuilder()

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                when (parser.name) {
                                    "tbl" -> {
                                        inTable = true
                                        currentTableRows = mutableListOf()
                                    }
                                    "tr" -> if (inTable) {
                                        currentRowCells = mutableListOf()
                                    }
                                    "tc" -> if (inTable) {
                                        currentCellText = StringBuilder()
                                    }
                                    "p" -> {
                                        inParagraph = true
                                        isHeading = false
                                        isBullet = false
                                        currentText = StringBuilder()
                                    }
                                    "pStyle" -> {
                                        val styleVal = getAttr(parser, "val") ?: ""
                                        if (styleVal.contains("Heading", ignoreCase = true) ||
                                            styleVal.contains("Title", ignoreCase = true) ||
                                            styleVal.contains("Subtitle", ignoreCase = true)
                                        ) {
                                            isHeading = true
                                        }
                                        if (styleVal.contains("List", ignoreCase = true)) {
                                            isBullet = true
                                        }
                                    }
                                    "numPr" -> {
                                        isBullet = true
                                    }
                                    "t" -> inRunText = true
                                    "tab" -> if (inParagraph) {
                                        if (inTable) currentCellText.append(" ") else currentText.append("  ")
                                    }
                                    "br" -> if (inParagraph) {
                                        if (inTable) currentCellText.append("\n") else currentText.append("\n")
                                    }
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (inRunText) {
                                    if (inTable) currentCellText.append(parser.text)
                                    else currentText.append(parser.text)
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                when (parser.name) {
                                    "t" -> inRunText = false
                                    "p" -> {
                                        inParagraph = false
                                        if (inTable) {
                                            if (currentCellText.isNotEmpty() && !currentCellText.endsWith("\n")) {
                                                currentCellText.append(" ")
                                            }
                                        } else {
                                            val text = currentText.toString().trim()
                                            if (text.isNotEmpty()) {
                                                elements.add(WordElement.Paragraph(text, isHeading = isHeading, isBullet = isBullet))
                                            }
                                        }
                                    }
                                    "tc" -> if (inTable) {
                                        currentRowCells.add(currentCellText.toString().trim())
                                    }
                                    "tr" -> if (inTable && currentRowCells.isNotEmpty()) {
                                        currentTableRows.add(currentRowCells)
                                    }
                                    "tbl" -> {
                                        inTable = false
                                        if (currentTableRows.isNotEmpty()) {
                                            val maxCols = currentTableRows.maxOfOrNull { it.size }?.coerceAtLeast(1) ?: 1
                                            val normalized = currentTableRows.map { r ->
                                                if (r.size < maxCols) r + List(maxCols - r.size) { "" } else r.toList()
                                            }
                                            val headers = normalized.first()
                                            val rows = if (normalized.size > 1) normalized.drop(1) else emptyList()
                                            elements.add(WordElement.Table(headers, rows))
                                        }
                                    }
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            val extracted = extractReadableTextFromBinary(file)
            if (extracted.isNotEmpty()) {
                extracted.forEachIndexed { idx, line ->
                    elements.add(WordElement.Paragraph(line, isHeading = idx == 0 && line.length < 80))
                }
            }
        }

        if (elements.isEmpty()) {
            elements.add(WordElement.Paragraph(file.nameWithoutExtension, isHeading = true))
            elements.add(WordElement.Paragraph("This document contains no text paragraphs yet. Tap Edit to start writing."))
        }
        return WordDocument(fileName, elements)
    }

    fun saveWordDocx(doc: WordDocument, outputFile: File): Boolean {
        return try {
            val bodyXml = buildString {
                for (el in doc.elements) {
                    when (el) {
                        is WordElement.Paragraph -> {
                            append("    <w:p>")
                            if (el.isHeading) {
                                append("<w:pPr><w:pStyle w:val=\"Heading1\"/></w:pPr>")
                            } else if (el.isBullet) {
                                append("<w:pPr><w:pStyle w:val=\"ListParagraph\"/><w:numPr><w:ilvl w:val=\"0\"/><w:numId w:val=\"1\"/></w:numPr></w:pPr>")
                            }
                            append("<w:r><w:t xml:space=\"preserve\">${escapeXml(el.text)}</w:t></w:r>")
                            append("</w:p>\n")
                        }
                        is WordElement.Table -> {
                            append("    <w:tbl>\n")
                            val allRows = listOf(el.headers) + el.rows
                            for (row in allRows) {
                                append("      <w:tr>")
                                for (cell in row) {
                                    append("<w:tc><w:p><w:r><w:t xml:space=\"preserve\">${escapeXml(cell)}</w:t></w:r></w:p></w:tc>")
                                }
                                append("</w:tr>\n")
                            }
                            append("    </w:tbl>\n")
                        }
                    }
                }
            }

            val docXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
$bodyXml    <w:sectPr/>
  </w:body>
</w:document>"""

            val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

            val relsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

            FileOutputStream(outputFile).use { fos ->
                ZipOutputStream(fos).use { zos ->
                    zos.putNextEntry(ZipEntry("[Content_Types].xml"))
                    zos.write(contentTypesXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("_rels/.rels"))
                    zos.write(relsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("word/document.xml"))
                    zos.write(docXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun exportWordToPdf(doc: WordDocument, outputFile: File): Boolean {
        val pdf = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val margin = 50f
            var pageNum = 1

            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            var page = pdf.startPage(pageInfo)
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val headingPaint = Paint().apply {
                color = Color.rgb(37, 99, 235)
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 12f
                isAntiAlias = true
            }

            var currentY = margin + 20f

            for (element in doc.elements) {
                when (element) {
                    is WordElement.Paragraph -> {
                        val paint = if (element.isHeading) headingPaint else bodyPaint
                        val lineHeight = if (element.isHeading) 28f else 18f
                        val prefix = if (element.isBullet && !element.text.startsWith("•")) "• " else ""
                        val words = (prefix + element.text).split(" ")
                        var line = StringBuilder()
                        for (word in words) {
                            val testLine = if (line.isEmpty()) word else "$line $word"
                            if (paint.measureText(testLine) > (pageWidth - (margin * 2))) {
                                if (currentY > pageHeight - margin) {
                                    pdf.finishPage(page)
                                    pageNum++
                                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                                    page = pdf.startPage(pageInfo)
                                    canvas = page.canvas
                                    canvas.drawColor(Color.WHITE)
                                    currentY = margin + 20f
                                }
                                canvas.drawText(line.toString(), margin, currentY, paint)
                                currentY += lineHeight
                                line = StringBuilder(word)
                            } else {
                                line = StringBuilder(testLine)
                            }
                        }
                        if (line.isNotEmpty()) {
                            if (currentY > pageHeight - margin) {
                                pdf.finishPage(page)
                                pageNum++
                                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                                page = pdf.startPage(pageInfo)
                                canvas = page.canvas
                                canvas.drawColor(Color.WHITE)
                                currentY = margin + 20f
                            }
                            canvas.drawText(line.toString(), margin, currentY, paint)
                            currentY += lineHeight + 6f
                        }
                    }
                    is WordElement.Table -> {
                        val tableRows = listOf(element.headers) + element.rows
                        for (row in tableRows) {
                            if (currentY > pageHeight - margin) {
                                pdf.finishPage(page)
                                pageNum++
                                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                                page = pdf.startPage(pageInfo)
                                canvas = page.canvas
                                canvas.drawColor(Color.WHITE)
                                currentY = margin + 20f
                            }
                            canvas.drawText(row.joinToString("  |  "), margin, currentY, bodyPaint)
                            currentY += 18f
                        }
                        currentY += 8f
                    }
                }
            }

            pdf.finishPage(page)
            FileOutputStream(outputFile).use { out ->
                pdf.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            pdf.close()
        }
    }

    // --- POWERPOINT (PPTX & PPT) ---

    fun parsePptPresentation(file: File): PptPresentation {
        val fileName = file.name
        val slides = mutableListOf<PptSlide>()

        try {
            ZipFile(file).use { zip ->
                val slideEntries = zip.entries().asSequence()
                    .filter {
                        it.name.startsWith("ppt/slides/slide", ignoreCase = true) &&
                            it.name.endsWith(".xml", ignoreCase = true)
                    }
                    .sortedBy { extractNumericSuffix(it.name) }
                    .toList()

                for ((index, entry) in slideEntries.withIndex()) {
                    val xmlContent = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    val parser = newParser(xmlContent)

                    var titleCandidate: String? = null
                    val otherLines = mutableListOf<String>()
                    var currentLine = StringBuilder()
                    var inText = false
                    var inShape = false
                    var isTitleShape = false
                    val shapeParagraphs = mutableListOf<String>()
                    var eventType = parser.eventType

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                when (parser.name) {
                                    "sp" -> {
                                        inShape = true
                                        isTitleShape = false
                                        shapeParagraphs.clear()
                                    }
                                    "ph" -> if (inShape) {
                                        val phType = getAttr(parser, "type") ?: ""
                                        if (phType.equals("title", ignoreCase = true) ||
                                            phType.equals("ctrTitle", ignoreCase = true)
                                        ) {
                                            isTitleShape = true
                                        }
                                    }
                                    "p" -> currentLine = StringBuilder()
                                    "t" -> inText = true
                                    "br" -> currentLine.append("\n")
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (inText) currentLine.append(parser.text)
                            }
                            XmlPullParser.END_TAG -> {
                                when (parser.name) {
                                    "t" -> inText = false
                                    "p" -> {
                                        val line = currentLine.toString().trim()
                                        if (line.isNotEmpty()) {
                                            if (inShape) shapeParagraphs.add(line) else otherLines.add(line)
                                        }
                                    }
                                    "sp" -> {
                                        inShape = false
                                        if (shapeParagraphs.isNotEmpty()) {
                                            if (isTitleShape && titleCandidate == null) {
                                                titleCandidate = shapeParagraphs.joinToString(" ")
                                            } else {
                                                otherLines.addAll(shapeParagraphs)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        eventType = parser.next()
                    }

                    val finalTitle = titleCandidate ?: otherLines.firstOrNull() ?: "Slide ${index + 1}"
                    val bullets = if (titleCandidate != null) {
                        otherLines.toList()
                    } else if (otherLines.size > 1) {
                        otherLines.drop(1)
                    } else {
                        emptyList()
                    }
                    slides.add(PptSlide(index + 1, finalTitle, bullets))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            val extracted = extractReadableTextFromBinary(file)
            if (extracted.isNotEmpty()) {
                val chunks = extracted.chunked(6)
                chunks.forEachIndexed { idx, chunk ->
                    slides.add(
                        PptSlide(
                            slideNumber = idx + 1,
                            title = chunk.firstOrNull() ?: "Slide ${idx + 1}",
                            contentLines = if (chunk.size > 1) chunk.drop(1) else emptyList()
                        )
                    )
                }
            }
        }

        if (slides.isEmpty()) {
            slides.add(
                PptSlide(
                    1,
                    file.nameWithoutExtension,
                    listOf("No readable text blocks found in this slide deck", "Tap Edit to add slide title or bullet points")
                )
            )
        }

        return PptPresentation(fileName, slides)
    }

    fun savePptPresentation(ppt: PptPresentation, outputFile: File): Boolean {
        return try {
            val slides = ppt.slides.ifEmpty {
                listOf(PptSlide(1, ppt.fileName.substringBeforeLast("."), listOf("Slide 1")))
            }

            val slideOverrides = slides.indices.joinToString("\n") { i ->
                """  <Override PartName="/ppt/slides/slide${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
            }

            val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
  <Override PartName="/ppt/slideMasters/slideMaster1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"/>
  <Override PartName="/ppt/slideLayouts/slideLayout1.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"/>
$slideOverrides
</Types>"""

            val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

            val sldIdEntries = slides.indices.joinToString("\n") { i ->
                """    <p:sldId id="${256 + i}" r:id="rId${i + 2}"/>"""
            }
            val presentationXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:sldMasterIdLst><p:sldMasterId id="2147483648" r:id="rId1"/></p:sldMasterIdLst>
  <p:sldIdLst>
$sldIdEntries
  </p:sldIdLst>
  <p:sldSz cx="9144000" cy="5143500" type="screen16x9"/>
  <p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""

            val presRelsEntries = slides.indices.joinToString("\n") { i ->
                """  <Relationship Id="rId${i + 2}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i + 1}.xml"/>"""
            }
            val presRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="slideMasters/slideMaster1.xml"/>
$presRelsEntries
</Relationships>"""

            val slideMasterXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldMaster xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
  <p:sldLayoutIdLst><p:sldLayoutId id="2147483649" r:id="rId1"/></p:sldLayoutIdLst>
</p:sldMaster>"""

            val slideMasterRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""

            val slideLayoutXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sldLayout xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main" type="obj" preserve="1">
  <p:cSld name="Title and Content"><p:spTree><p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree></p:cSld>
</p:sldLayout>"""

            val slideLayoutRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideMaster" Target="../slideMasters/slideMaster1.xml"/>
</Relationships>"""

            val slideRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slideLayout" Target="../slideLayouts/slideLayout1.xml"/>
</Relationships>"""

            FileOutputStream(outputFile).use { fos ->
                ZipOutputStream(fos).use { zos ->
                    zos.putNextEntry(ZipEntry("[Content_Types].xml"))
                    zos.write(contentTypesXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("_rels/.rels"))
                    zos.write(rootRelsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("ppt/presentation.xml"))
                    zos.write(presentationXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("ppt/_rels/presentation.xml.rels"))
                    zos.write(presRelsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("ppt/slideMasters/slideMaster1.xml"))
                    zos.write(slideMasterXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("ppt/slideMasters/_rels/slideMaster1.xml.rels"))
                    zos.write(slideMasterRelsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("ppt/slideLayouts/slideLayout1.xml"))
                    zos.write(slideLayoutXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("ppt/slideLayouts/_rels/slideLayout1.xml.rels"))
                    zos.write(slideLayoutRelsXml.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    slides.forEachIndexed { idx, slide ->
                        val bulletsXml = slide.contentLines.joinToString("\n") { line ->
                            "        <a:p><a:r><a:t>${escapeXml(line)}</a:t></a:r></a:p>"
                        }
                        val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree>
    <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
    <p:grpSpPr/>
    <p:sp>
      <p:nvSpPr><p:cNvPr id="2" name="Title 1"/><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
      <p:spPr><a:xfrm><a:off x="457200" y="274638"/><a:ext cx="8229600" cy="1143000"/></a:xfrm></p:spPr>
      <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r><a:t>${escapeXml(slide.title)}</a:t></a:r></a:p></p:txBody>
    </p:sp>
    <p:sp>
      <p:nvSpPr><p:cNvPr id="3" name="Content Placeholder 2"/><p:cNvSpPr><a:spLocks noGrp="1"/></p:cNvSpPr><p:nvPr><p:ph idx="1"/></p:nvPr></p:nvSpPr>
      <p:spPr><a:xfrm><a:off x="457200" y="1600200"/><a:ext cx="8229600" cy="3100000"/></a:xfrm></p:spPr>
      <p:txBody><a:bodyPr/><a:lstStyle/>
$bulletsXml
      </p:txBody>
    </p:sp>
  </p:spTree></p:cSld>
</p:sld>"""
                        zos.putNextEntry(ZipEntry("ppt/slides/slide${idx + 1}.xml"))
                        zos.write(slideXml.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()

                        zos.putNextEntry(ZipEntry("ppt/slides/_rels/slide${idx + 1}.xml.rels"))
                        zos.write(slideRelsXml.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun exportPptToPdf(ppt: PptPresentation, outputFile: File): Boolean {
        val doc = PdfDocument()
        try {
            val width = 842
            val height = 595
            val titlePaint = Paint().apply {
                color = Color.rgb(249, 115, 22)
                textSize = 28f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val bulletPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 16f
                isAntiAlias = true
            }
            val footerPaint = Paint().apply {
                color = Color.GRAY
                textSize = 10f
                isAntiAlias = true
            }

            for (slide in ppt.slides) {
                val pageInfo = PdfDocument.PageInfo.Builder(width, height, slide.slideNumber).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val barPaint = Paint().apply { color = Color.rgb(249, 115, 22) }
                canvas.drawRect(0f, 0f, width.toFloat(), 12f, barPaint)
                canvas.drawText(slide.title, 60f, 80f, titlePaint)

                var y = 140f
                for (line in slide.contentLines) {
                    canvas.drawCircle(70f, y - 6f, 4f, barPaint)
                    canvas.drawText(line, 90f, y, bulletPaint)
                    y += 36f
                }

                canvas.drawText("DocMaster Presentation Export • Slide ${slide.slideNumber} of ${ppt.slides.size}", 60f, height - 30f, footerPaint)
                doc.finishPage(page)
            }

            FileOutputStream(outputFile).use { out ->
                doc.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            doc.close()
        }
    }

    // --- TEXT (TXT, MD, JSON, XML, LOG) ---

    fun parseTextDocument(file: File): TextDocument {
        val text = try {
            file.readText()
        } catch (_: Exception) {
            ""
        }
        val lines = text.lines()
        val words = text.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
        return TextDocument(
            fileName = file.name,
            text = text,
            lines = lines,
            lineCount = lines.size,
            wordCount = words,
            charCount = text.length
        )
    }

    fun saveTextDocument(text: String, outputFile: File): Boolean {
        return try {
            outputFile.writeText(text, Charsets.UTF_8)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
