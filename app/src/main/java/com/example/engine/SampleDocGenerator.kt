package com.example.engine

import android.content.Context
import com.example.model.DocumentItem
import java.io.File

object SampleDocGenerator {

    fun ensureSampleDocuments(context: Context): List<DocumentItem> {
        val docsDir = File(context.filesDir, "device_documents").apply { mkdirs() }
        val generatedItems = mutableListOf<DocumentItem>()

        // 1. PowerPoint Presentation (.pptx)
        try {
            val pptxFile = File(docsDir, "NextGen_AI_Strategy_2026.pptx")
            if (!pptxFile.exists() || pptxFile.length() < 100) {
                val slidesXml = mapOf(
                    "ppt/slides/slide1.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody>
    <p><t>DocMaster Next-Gen Productivity</t></p>
    <p><t>Private on-device document processing workstation</t></p>
    <p><t>Zero latency native Android conversion engines</t></p>
    <p><t>Built for security, speed and complete privacy</t></p>
  </p:txBody></p:sp></p:spTree></p:cSld>
</p:sld>""",
                    "ppt/slides/slide2.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody>
    <p><t>Universal Document Support</t></p>
    <p><t>Full-screen interactive PDF viewer with page jump and zoom</t></p>
    <p><t>Rich PowerPoint slide presentation engine with full-screen deck mode</t></p>
    <p><t>Word DOCX document viewer with formatted sections</t></p>
    <p><t>Interactive Excel multi-sheet grid viewer</t></p>
  </p:txBody></p:sp></p:spTree></p:cSld>
</p:sld>""",
                    "ppt/slides/slide3.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody>
    <p><t>Security Architecture & Privacy</t></p>
    <p><t>100% on-device local execution</t></p>
    <p><t>No files sent to external cloud servers</t></p>
    <p><t>Automatic post-conversion input file cleanup</t></p>
    <p><t>Persistent Room history for offline access</t></p>
  </p:txBody></p:sp></p:spTree></p:cSld>
</p:sld>""",
                    "ppt/slides/slide4.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld><p:spTree><p:sp><p:txBody>
    <p><t>Roadmap & Future Horizons</t></p>
    <p><t>Batch OCR document text extraction</t></p>
    <p><t>High-precision PDF digital signature stamping</t></p>
    <p><t>Seamless device files synchronization</t></p>
  </p:txBody></p:sp></p:spTree></p:cSld>
</p:sld>"""
                )
                ZipEngine.createZipFromEntries(slidesXml, pptxFile)
            }
            if (pptxFile.exists()) {
                generatedItems.add(
                    DocumentItem(
                        name = pptxFile.name,
                        sizeBytes = pptxFile.length(),
                        mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        pageCount = 4,
                        tempFilePath = pptxFile.absolutePath,
                        dateModified = pptxFile.lastModified()
                    )
                )
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        // 2. Multi-Page PDF Document (.pdf) with exact computed xref & stream lengths
        val pdfFile = File(docsDir, "DocMaster_System_Manual.pdf")
        val needsRegen = !pdfFile.exists() || pdfFile.length() < 100 || try {
            !pdfFile.readText(Charsets.ISO_8859_1).contains("% DocMaster PDF v3")
        } catch (_: Exception) {
            true
        }
        if (needsRegen) {
            try {
                val stream1 = buildString {
                    append("BT\n")
                    append("/F1 22 Tf\n")
                    append("50 780 Td\n")
                    append("(DocMaster Workstation Manual) Tj\n")
                    append("/F1 12 Tf\n")
                    append("0 -36 Td\n")
                    append("(1. Vertical PDF Reading: Smooth scroll through multi-page PDF documents.) Tj\n")
                    append("0 -26 Td\n")
                    append("(2. Privacy & On-Device Security: 100% private processing on CPU/GPU.) Tj\n")
                    append("0 -26 Td\n")
                    append("(3. High-Speed Conversion: Local native transformations without cloud servers.) Tj\n")
                    append("ET\n")
                }
                val stream2 = buildString {
                    append("BT\n")
                    append("/F1 22 Tf\n")
                    append("50 780 Td\n")
                    append("(DocMaster Security & Architecture) Tj\n")
                    append("/F1 12 Tf\n")
                    append("0 -36 Td\n")
                    append("(Zero external network requirements. Files are processed entirely local.) Tj\n")
                    append("0 -26 Td\n")
                    append("(All temporary input files are automatically wiped after conversion.) Tj\n")
                    append("ET\n")
                }

                val objs = listOf(
                    "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
                    "2 0 obj\n<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>\nendobj\n",
                    "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 5 0 R /Resources << /Font << /F1 7 0 R >> >> >>\nendobj\n",
                    "4 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 6 0 R /Resources << /Font << /F1 7 0 R >> >> >>\nendobj\n",
                    "5 0 obj\n<< /Length ${stream1.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n${stream1}endstream\nendobj\n",
                    "6 0 obj\n<< /Length ${stream2.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n${stream2}endstream\nendobj\n",
                    "7 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"
                )

                val sb = StringBuilder()
                sb.append("%PDF-1.4\n% DocMaster PDF v3\n")
                val offsets = ArrayList<Int>(objs.size)
                for (obj in objs) {
                    offsets.add(sb.toString().toByteArray(Charsets.ISO_8859_1).size)
                    sb.append(obj)
                }
                val xrefStart = sb.toString().toByteArray(Charsets.ISO_8859_1).size
                sb.append("xref\n")
                sb.append("0 ${objs.size + 1}\n")
                sb.append("0000000000 65535 f \n")
                for (offset in offsets) {
                    sb.append(String.format(java.util.Locale.US, "%010d 00000 n \n", offset))
                }
                sb.append("trailer\n")
                sb.append("<< /Size ${objs.size + 1} /Root 1 0 R >>\n")
                sb.append("startxref\n")
                sb.append("$xrefStart\n")
                sb.append("%%EOF\n")

                pdfFile.writeBytes(sb.toString().toByteArray(Charsets.ISO_8859_1))
            } catch (e: Throwable) {
                e.printStackTrace()
            }
        }
        if (pdfFile.exists() && pdfFile.length() > 100) {
            generatedItems.add(
                DocumentItem(
                    name = pdfFile.name,
                    sizeBytes = pdfFile.length(),
                    mimeType = "application/pdf",
                    pageCount = 2,
                    tempFilePath = pdfFile.absolutePath,
                    dateModified = pdfFile.lastModified()
                )
            )
        }

        // 3. Word Document (.docx)
        try {
            val docxFile = File(docsDir, "Product_Roadmap_Specification.docx")
            if (!docxFile.exists() || docxFile.length() < 100) {
                val docxXml = mapOf(
                    "word/document.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>DocMaster Product Specification &amp; Design Document</w:t></w:r></w:p>
    <w:p><w:r><w:t>Project Objective: Provide a fast, all-in-one Office suite for Word, Excel, PowerPoint and PDF directly on mobile.</w:t></w:r></w:p>
    <w:p><w:pPr><w:pStyle w:val="Heading2"/></w:pPr><w:r><w:t>Section 1: All-Format Reader &amp; Editor</w:t></w:r></w:p>
    <w:p><w:r><w:t>View, edit, bookmark, and organize Word, Excel, PowerPoint, and PDF documents offline with full privacy.</w:t></w:r></w:p>
    <w:p><w:pPr><w:pStyle w:val="Heading2"/></w:pPr><w:r><w:t>Section 2: Device Library Integration</w:t></w:r></w:p>
    <w:p><w:r><w:t>Users can view, edit, sort, and bookmark any presentation, spreadsheet, document, or PDF from device storage.</w:t></w:r></w:p>
  </w:body>
</w:document>"""
                )
                ZipEngine.createZipFromEntries(docxXml, docxFile)
            }
            if (docxFile.exists()) {
                generatedItems.add(
                    DocumentItem(
                        name = docxFile.name,
                        sizeBytes = docxFile.length(),
                        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        pageCount = 1,
                        tempFilePath = docxFile.absolutePath,
                        dateModified = docxFile.lastModified()
                    )
                )
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        // 4. Real Multi-Sheet Excel Workbook (.xlsx)
        try {
            val xlsxRealFile = File(docsDir, "Quarterly_Business_Tracker.xlsx")
            if (!xlsxRealFile.exists() || xlsxRealFile.length() < 100) {
                val wb = com.example.model.ExcelWorkbook(
                    fileName = xlsxRealFile.name,
                    sheets = listOf(
                        com.example.model.ExcelSheet(
                            name = "Revenue",
                            headers = listOf("Quarter", "Revenue", "Expenses", "Net Profit", "Status"),
                            rows = listOf(
                                listOf("Q1 2026", "$1,450,000", "$820,000", "$630,000", "Completed"),
                                listOf("Q2 2026", "$1,890,000", "$940,000", "$950,000", "Target Met"),
                                listOf("Q3 2026", "$2,350,000", "$1,080,000", "$1,270,000", "On Track"),
                                listOf("Q4 2026", "$3,100,000", "$1,250,000", "$1,850,000", "Projected")
                            )
                        ),
                        com.example.model.ExcelSheet(
                            name = "Departments",
                            headers = listOf("Team", "Budget", "Headcount", "Utilization"),
                            rows = listOf(
                                listOf("Engineering", "$420,000", "18", "94%"),
                                listOf("Design", "$160,000", "6", "91%"),
                                listOf("Operations", "$240,000", "9", "88%")
                            )
                        )
                    )
                )
                OfficeEngine.saveExcelWorkbook(wb, xlsxRealFile)
            }
            if (xlsxRealFile.exists()) {
                generatedItems.add(
                    DocumentItem(
                        name = xlsxRealFile.name,
                        sizeBytes = xlsxRealFile.length(),
                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        pageCount = 2,
                        tempFilePath = xlsxRealFile.absolutePath,
                        dateModified = xlsxRealFile.lastModified()
                    )
                )
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        // 5. Excel CSV Spreadsheet (.csv)
        try {
            val csvFile = File(docsDir, "Global_Financial_Model.csv")
            if (!csvFile.exists() || csvFile.length() < 50) {
                val csvContent = """Quarter,Revenue,Operations,Gross Margin,Net Profit,Status
Q1 2026,"$1,450,000","$820,000",76.8%,"$630,000",Completed
Q2 2026,"$1,890,000","$940,000",101.0%,"$950,000",Target Reached
Q3 2026,"$2,350,000","$1,080,000",117.5%,"$1,270,000",On Track
Q4 2026,"$3,100,000","$1,250,000",148.0%,"$1,850,000",Projected
Annual Total,"$8,790,000","$4,090,000",114.9%,"$4,700,000",Audited"""
                csvFile.writeText(csvContent)
            }
            if (csvFile.exists()) {
                generatedItems.add(
                    DocumentItem(
                        name = csvFile.name,
                        sizeBytes = csvFile.length(),
                        mimeType = "text/csv",
                        pageCount = 1,
                        tempFilePath = csvFile.absolutePath,
                        dateModified = csvFile.lastModified()
                    )
                )
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        // 6. Release Notes (.txt)
        try {
            val txtFile = File(docsDir, "Release_Notes_v2.0.txt")
            if (!txtFile.exists() || txtFile.length() < 20) {
                txtFile.writeText(
                    """DocMaster v2.0 - Release Notes & Changelog
===========================================
- New Feature: View & edit PDF, PPTX, Word, Excel, CSV, and Text offline.
- Feature: Vertical & Horizontal PDF reading with Night Mode and zoom.
- Feature: Bookmark important documents and sort by Name, Date, Size, or Type.
- Feature: Automatic deletion of temporary upload cache upon conversion.
"""
                )
            }
            if (txtFile.exists()) {
                generatedItems.add(
                    DocumentItem(
                        name = txtFile.name,
                        sizeBytes = txtFile.length(),
                        mimeType = "text/plain",
                        pageCount = 1,
                        tempFilePath = txtFile.absolutePath,
                        dateModified = txtFile.lastModified()
                    )
                )
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        return generatedItems
    }
}
