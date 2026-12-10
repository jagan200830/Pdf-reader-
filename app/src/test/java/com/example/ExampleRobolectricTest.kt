package com.example

import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("DocMaster", appName)
  }

  @Test
  fun `test sample documents generation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val docs = com.example.engine.FileUtils.loadAllAvailableDocuments(context)
    println("Loaded docs size: ${docs.size}")
    for (d in docs) {
      println("Doc: ${d.name}, size: ${d.sizeBytes}, mime: ${d.mimeType}")
    }
    org.junit.Assert.assertTrue(docs.isNotEmpty())
  }

  @Test
  fun `launch MainActivity`() {
    val scenario = ActivityScenario.launch(MainActivity::class.java)
    scenario.onActivity { activity ->
      assertNotNull(activity)
    }
  }

  @Test
  fun `test Word docx round trip with headings bullets and tables`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val outFile = java.io.File(context.cacheDir, "test_word_roundtrip.docx")
    val original = com.example.model.WordDocument(
      fileName = outFile.name,
      elements = listOf(
        com.example.model.WordElement.Paragraph("Quarterly Review", isHeading = true),
        com.example.model.WordElement.Paragraph("Revenue grew 24% YoY", isBullet = true),
        com.example.model.WordElement.Table(
          headers = listOf("Region", "Sales"),
          rows = listOf(listOf("North", "1200"), listOf("South", "980"))
        )
      )
    )
    org.junit.Assert.assertTrue(com.example.engine.OfficeEngine.saveWordDocx(original, outFile))
    val parsed = com.example.engine.OfficeEngine.parseWordDocument(outFile)
    org.junit.Assert.assertEquals(3, parsed.elements.size)
    val heading = parsed.elements[0] as com.example.model.WordElement.Paragraph
    org.junit.Assert.assertEquals("Quarterly Review", heading.text)
    org.junit.Assert.assertTrue(heading.isHeading)
    val bullet = parsed.elements[1] as com.example.model.WordElement.Paragraph
    org.junit.Assert.assertEquals("Revenue grew 24% YoY", bullet.text)
    org.junit.Assert.assertTrue(bullet.isBullet)
    val table = parsed.elements[2] as com.example.model.WordElement.Table
    org.junit.Assert.assertEquals(listOf("Region", "Sales"), table.headers)
    org.junit.Assert.assertEquals(listOf("North", "1200"), table.rows[0])
    org.junit.Assert.assertEquals("docx", com.example.engine.FileUtils.detectDocumentExtension(outFile, "unknown.bin", "application/octet-stream"))
  }

  @Test
  fun `test PPTX round trip and numeric slide ordering`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val outFile = java.io.File(context.cacheDir, "test_deck_roundtrip.pptx")
    val slides = (1..11).map { idx ->
      com.example.model.PptSlide(
        slideNumber = idx,
        title = "Deck Slide $idx",
        contentLines = listOf("Point A for $idx", "Point B for $idx")
      )
    }
    val original = com.example.model.PptPresentation(outFile.name, slides)
    org.junit.Assert.assertTrue(com.example.engine.OfficeEngine.savePptPresentation(original, outFile))
    val parsed = com.example.engine.OfficeEngine.parsePptPresentation(outFile)
    org.junit.Assert.assertEquals(11, parsed.slides.size)
    assertEquals("Deck Slide 2", parsed.slides[1].title)
    assertEquals("Deck Slide 10", parsed.slides[9].title)
    assertEquals(listOf("Point A for 10", "Point B for 10"), parsed.slides[9].contentLines)
    org.junit.Assert.assertEquals("pptx", com.example.engine.FileUtils.detectDocumentExtension(outFile, "no_ext_file", "application/octet-stream"))
  }

  @Test
  fun `test Excel xlsx sharedStrings formulas and sparse cells`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val xlsxFile = java.io.File(context.cacheDir, "test_sparse.xlsx")
    java.util.zip.ZipOutputStream(java.io.FileOutputStream(xlsxFile)).use { zos ->
      zos.putNextEntry(java.util.zip.ZipEntry("xl/workbook.xml"))
      zos.write("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="SalesQ4" sheetId="1" r:id="rId1"/></sheets></workbook>""".toByteArray())
      zos.closeEntry()
      zos.putNextEntry(java.util.zip.ZipEntry("xl/_rels/workbook.xml.rels"))
      zos.write("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Target="worksheets/sheet1.xml"/></Relationships>""".toByteArray())
      zos.closeEntry()
      zos.putNextEntry(java.util.zip.ZipEntry("xl/sharedStrings.xml"))
      zos.write("""<sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><si><t>Item</t></si><si><t>Total</t></si></sst>""".toByteArray())
      zos.closeEntry()
      zos.putNextEntry(java.util.zip.ZipEntry("xl/worksheets/sheet1.xml"))
      zos.write("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData><row r="1"><c r="A1" t="s"><v>0</v></c><c r="C1" t="s"><v>1</v></c></row><row r="2"><c r="A2" t="inlineStr"><is><t>Widget</t></is></c><c r="C2"><f>SUM(10,20)</f><v>30</v></c></row></sheetData></worksheet>""".toByteArray())
      zos.closeEntry()
    }
    val wb = com.example.engine.OfficeEngine.parseExcelWorkbook(xlsxFile)
    assertEquals(1, wb.sheets.size)
    assertEquals("SalesQ4", wb.sheets[0].name)
    assertEquals(listOf("Item", "Column B", "Total"), wb.sheets[0].headers)
    assertEquals(listOf("Widget", "", "30"), wb.sheets[0].rows[0])

    val savedFile = java.io.File(context.cacheDir, "test_saved.xlsx")
    org.junit.Assert.assertTrue(com.example.engine.OfficeEngine.saveExcelWorkbook(wb, savedFile))
    val reparsed = com.example.engine.OfficeEngine.parseExcelWorkbook(savedFile)
    assertEquals("SalesQ4", reparsed.sheets[0].name)
    assertEquals("Widget", reparsed.sheets[0].rows[0][0])
    assertEquals("30", reparsed.sheets[0].rows[0][2])
  }

  @Test
  fun `test Image to PDF preserves aspect ratio without borders`() {
    // Landscape wide image stays exact aspect ratio (1200x400)
    assertEquals(1200 to 400, com.example.engine.PdfEngine.computeBorderlessPageSize(1200, 400))
    // Oversized portrait image scales proportionally to maxPageDim=1600 with zero margin
    assertEquals(600 to 1600, com.example.engine.PdfEngine.computeBorderlessPageSize(1200, 3200))
    // Oversized 16:9 image scales proportionally to 1600x900
    assertEquals(1600 to 900, com.example.engine.PdfEngine.computeBorderlessPageSize(3200, 1800))
    // Square image stays 1:1
    assertEquals(1080 to 1080, com.example.engine.PdfEngine.computeBorderlessPageSize(1080, 1080))
  }

  @Test
  fun `test CSV and Text save and parse round trip`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val csvFile = java.io.File(context.cacheDir, "budget.csv")
    csvFile.writeText("Category;Amount;Notes\nCloud;450;Q1\nDesign;200;UI\n")
    val wb = com.example.engine.OfficeEngine.parseExcelWorkbook(csvFile)
    assertEquals(listOf("Category", "Amount", "Notes"), wb.sheets[0].headers)
    assertEquals(listOf("Cloud", "450", "Q1"), wb.sheets[0].rows[0])

    val edited = wb.copy(
      sheets = listOf(wb.sheets[0].copy(rows = listOf(listOf("Cloud", "500", "Q1 Updated"))))
    )
    org.junit.Assert.assertTrue(com.example.engine.OfficeEngine.saveExcelWorkbook(edited, csvFile))
    val reloaded = com.example.engine.OfficeEngine.parseExcelWorkbook(csvFile)
    assertEquals(listOf("Cloud", "500", "Q1 Updated"), reloaded.sheets[0].rows[0])

    val txtFile = java.io.File(context.cacheDir, "notes.txt")
    org.junit.Assert.assertTrue(com.example.engine.OfficeEngine.saveTextDocument("Line 1\nLine 2 words", txtFile))
    val txtDoc = com.example.engine.OfficeEngine.parseTextDocument(txtFile)
    assertEquals(2, txtDoc.lineCount)
    assertEquals(5, txtDoc.wordCount)
  }

  @Test
  fun `test SampleDocGenerator generates multi-sheet XLSX and quoted 6-col CSV`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val samples = com.example.engine.SampleDocGenerator.ensureSampleDocuments(context)
    val xlsxItem = samples.firstOrNull { it.name == "Quarterly_Business_Tracker.xlsx" }
    assertNotNull(xlsxItem)
    val wb = com.example.engine.OfficeEngine.parseExcelWorkbook(java.io.File(xlsxItem!!.tempFilePath!!))
    assertEquals(2, wb.sheets.size)
    assertEquals("Revenue", wb.sheets[0].name)
    assertEquals("Departments", wb.sheets[1].name)

    val csvItem = samples.firstOrNull { it.name == "Global_Financial_Model.csv" }
    assertNotNull(csvItem)
    val csvWb = com.example.engine.OfficeEngine.parseExcelWorkbook(java.io.File(csvItem!!.tempFilePath!!))
    assertEquals(6, csvWb.sheets[0].headers.size)
    assertEquals("$1,450,000", csvWb.sheets[0].rows[0][1])
  }

  @Test
  fun `test ViewModel bookmarks sort order theme toggle and new doc creation`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.viewmodel.DocMasterViewModel(app)

    val initialDark = vm.isDarkMode.value
    vm.toggleDarkMode()
    assertEquals(!initialDark, vm.isDarkMode.value)
    vm.toggleDarkMode()

    vm.setSortOrder(com.example.viewmodel.SortOrder.NAME_ASC)
    assertEquals(com.example.viewmodel.SortOrder.NAME_ASC, vm.sortOrder.value)

    val sampleItem = com.example.model.DocumentItem(
      name = "Test_Bookmark.docx",
      tempFilePath = "/tmp/Test_Bookmark.docx"
    )
    org.junit.Assert.assertFalse(vm.isBookmarked(sampleItem))
    vm.toggleBookmark(sampleItem)
    org.junit.Assert.assertTrue(vm.isBookmarked(sampleItem))
    vm.toggleBookmark(sampleItem)
    org.junit.Assert.assertFalse(vm.isBookmarked(sampleItem))

    vm.createNewDocument("docx", "Quarterly_Note")
    Thread.sleep(400)
    val docsDir = java.io.File(app.filesDir, "device_documents")
    val created = java.io.File(docsDir, "Quarterly_Note.docx")
    org.junit.Assert.assertTrue(created.exists())

    val createdItem = com.example.model.DocumentItem(
      name = created.name,
      tempFilePath = created.absolutePath
    )
    vm.deleteDeviceDocument(createdItem)
    Thread.sleep(300)
    org.junit.Assert.assertFalse(created.exists())
  }
}
