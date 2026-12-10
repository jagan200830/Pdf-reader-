package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ExcelSheet
import com.example.model.ExcelWorkbook
import com.example.model.PptPresentation
import com.example.model.PptSlide
import com.example.model.TextDocument
import com.example.model.WordDocument
import com.example.model.WordElement
import com.example.ui.theme.ColorExcel
import com.example.ui.theme.ColorPpt
import com.example.ui.theme.ColorWord
import com.example.ui.theme.IndigoPrimary

@Composable
private fun EditorTopBar(
    title: String,
    subtitle: String,
    accentColor: Color,
    saveTag: String,
    cancelTag: String,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag(cancelTag)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel editing")
            }

            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.testTag(saveTag)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun WordDocumentEditor(
    doc: WordDocument,
    onSave: (WordDocument) -> Unit,
    onCancel: () -> Unit
) {
    val editableElements = remember(doc) {
        mutableStateListOf<WordElement>().apply {
            if (doc.elements.isEmpty()) {
                add(WordElement.Paragraph("", isHeading = true))
            } else {
                addAll(doc.elements)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .testTag("word_editor_screen")
    ) {
        EditorTopBar(
            title = "Edit Word Document",
            subtitle = doc.fileName,
            accentColor = ColorWord,
            saveTag = "word_editor_save_button",
            cancelTag = "word_editor_cancel_button",
            onCancel = onCancel,
            onSave = {
                val cleaned = editableElements.filter { el ->
                    when (el) {
                        is WordElement.Paragraph -> el.text.isNotBlank()
                        is WordElement.Table -> el.headers.isNotEmpty()
                    }
                }
                onSave(doc.copy(elements = cleaned.ifEmpty { listOf(WordElement.Paragraph("")) }))
            }
        )

        // Quick Insert Formatting Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { editableElements.add(WordElement.Paragraph("New Heading", isHeading = true)) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("word_add_heading_button")
            ) {
                Icon(Icons.Default.Title, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+ Heading", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { editableElements.add(WordElement.Paragraph("")) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("word_add_paragraph_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+ Paragraph", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { editableElements.add(WordElement.Paragraph("", isBullet = true)) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("word_add_bullet_button")
            ) {
                Icon(Icons.Default.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+ Bullet", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = {
                    editableElements.add(
                        WordElement.Table(
                            headers = listOf("Column 1", "Column 2"),
                            rows = listOf(listOf("", ""))
                        )
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("word_add_table_button")
            ) {
                Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+ Table", fontSize = 12.sp)
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            itemsIndexed(editableElements) { index, element ->
                when (element) {
                    is WordElement.Paragraph -> {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = element.isHeading,
                                        onClick = {
                                            editableElements[index] = element.copy(
                                                isHeading = !element.isHeading,
                                                isBullet = if (!element.isHeading) false else element.isBullet
                                            )
                                        },
                                        label = { Text("Heading", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ColorWord.copy(alpha = 0.2f)
                                        )
                                    )
                                    FilterChip(
                                        selected = element.isBullet,
                                        onClick = {
                                            editableElements[index] = element.copy(
                                                isBullet = !element.isBullet,
                                                isHeading = if (!element.isBullet) false else element.isHeading
                                            )
                                        },
                                        label = { Text("Bullet", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ColorWord.copy(alpha = 0.2f)
                                        )
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    if (index > 0) {
                                        IconButton(onClick = {
                                            val item = editableElements.removeAt(index)
                                            editableElements.add(index - 1, item)
                                        }) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move block up", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (index < editableElements.lastIndex) {
                                        IconButton(onClick = {
                                            val item = editableElements.removeAt(index)
                                            editableElements.add(index + 1, item)
                                        }) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move block down", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    IconButton(onClick = {
                                        if (editableElements.size > 1) editableElements.removeAt(index)
                                        else editableElements[0] = WordElement.Paragraph("")
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete block", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }

                                OutlinedTextField(
                                    value = element.text,
                                    onValueChange = { newText ->
                                        editableElements[index] = element.copy(text = newText)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = {
                                        Text(
                                            when {
                                                element.isHeading -> "Heading text..."
                                                element.isBullet -> "Bullet item..."
                                                else -> "Write paragraph..."
                                            }
                                        )
                                    },
                                    textStyle = if (element.isHeading) {
                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    } else {
                                        MaterialTheme.typography.bodyMedium
                                    },
                                    minLines = if (element.isHeading) 1 else 2,
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }

                    is WordElement.Table -> {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, ColorWord.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Table (${element.rows.size + 1} rows × ${element.headers.size} cols)",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = ColorWord,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        val emptyRow = List(element.headers.size) { "" }
                                        editableElements[index] = element.copy(rows = element.rows + listOf(emptyRow))
                                    }) {
                                        Text("+ Row")
                                    }
                                    IconButton(onClick = { editableElements.removeAt(index) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove table", tint = MaterialTheme.colorScheme.error)
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        element.headers.forEachIndexed { colIdx, h ->
                                            OutlinedTextField(
                                                value = h,
                                                onValueChange = { updated ->
                                                    val newHeaders = element.headers.toMutableList().apply { set(colIdx, updated) }
                                                    editableElements[index] = element.copy(headers = newHeaders)
                                                },
                                                label = { Text("Header ${colIdx + 1}", fontSize = 10.sp) },
                                                singleLine = true,
                                                modifier = Modifier.width(140.dp)
                                            )
                                        }
                                    }
                                    element.rows.forEachIndexed { rowIdx, row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            element.headers.indices.forEach { colIdx ->
                                                val cellVal = row.getOrElse(colIdx) { "" }
                                                OutlinedTextField(
                                                    value = cellVal,
                                                    onValueChange = { updated ->
                                                        val newRows = element.rows.mapIndexed { r, existing ->
                                                            if (r != rowIdx) existing
                                                            else {
                                                                val mutableRow = MutableList(element.headers.size) { c -> existing.getOrElse(c) { "" } }
                                                                mutableRow[colIdx] = updated
                                                                mutableRow.toList()
                                                            }
                                                        }
                                                        editableElements[index] = element.copy(rows = newRows)
                                                    },
                                                    singleLine = true,
                                                    modifier = Modifier.width(140.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PptPresentationEditor(
    ppt: PptPresentation,
    onSave: (PptPresentation) -> Unit,
    onCancel: () -> Unit
) {
    val slides = remember(ppt) {
        mutableStateListOf<PptSlide>().apply {
            if (ppt.slides.isEmpty()) {
                add(PptSlide(1, "Slide 1", listOf("First bullet point")))
            } else {
                addAll(ppt.slides)
            }
        }
    }
    var selectedSlideIdx by remember(ppt) { mutableIntStateOf(0) }
    val safeIdx = selectedSlideIdx.coerceIn(0, slides.lastIndex)
    val currentSlide = slides[safeIdx]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .testTag("ppt_editor_screen")
    ) {
        EditorTopBar(
            title = "Edit Slide ${safeIdx + 1} of ${slides.size}",
            subtitle = ppt.fileName,
            accentColor = ColorPpt,
            saveTag = "ppt_editor_save_button",
            cancelTag = "ppt_editor_cancel_button",
            onCancel = onCancel,
            onSave = {
                val renumbered = slides.mapIndexed { idx, slide ->
                    slide.copy(
                        slideNumber = idx + 1,
                        title = slide.title.ifBlank { "Slide ${idx + 1}" },
                        contentLines = slide.contentLines.filter { it.isNotBlank() }
                    )
                }
                onSave(ppt.copy(slides = renumbered))
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Slide preview accent card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, ColorPpt.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ColorPpt)
                    )

                    OutlinedTextField(
                        value = currentSlide.title,
                        onValueChange = { newTitle ->
                            slides[safeIdx] = currentSlide.copy(title = newTitle)
                        },
                        label = { Text("Slide Title") },
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ppt_slide_title_input")
                    )

                    Text(
                        text = "Bullet Points & Content",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = ColorPpt
                    )

                    if (currentSlide.contentLines.isEmpty()) {
                        Text(
                            text = "No bullets on this slide yet. Tap '+ Add Bullet' below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        currentSlide.contentLines.forEachIndexed { lineIdx, line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ColorPpt)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedTextField(
                                    value = line,
                                    onValueChange = { updated ->
                                        val updatedLines = currentSlide.contentLines.toMutableList().apply {
                                            set(lineIdx, updated)
                                        }
                                        slides[safeIdx] = currentSlide.copy(contentLines = updatedLines)
                                    },
                                    placeholder = { Text("Bullet text...") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val updatedLines = currentSlide.contentLines.toMutableList().apply {
                                            removeAt(lineIdx)
                                        }
                                        slides[safeIdx] = currentSlide.copy(contentLines = updatedLines)
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete bullet", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            slides[safeIdx] = currentSlide.copy(
                                contentLines = currentSlide.contentLines + ""
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("ppt_add_bullet_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Bullet")
                    }
                }
            }
        }

        // PowerPoint-style Bottom Slide Deck Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val newSlide = PptSlide(slides.size + 1, "Slide ${slides.size + 1}", listOf(""))
                            slides.add(safeIdx + 1, newSlide)
                            selectedSlideIdx = safeIdx + 1
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ppt_add_slide_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Slide", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val copy = currentSlide.copy(title = "${currentSlide.title} (Copy)")
                            slides.add(safeIdx + 1, copy)
                            selectedSlideIdx = safeIdx + 1
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("ppt_duplicate_slide_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Duplicate", fontSize = 12.sp)
                    }
                    if (slides.size > 1) {
                        OutlinedButton(
                            onClick = {
                                slides.removeAt(safeIdx)
                                selectedSlideIdx = safeIdx.coerceAtMost(slides.lastIndex)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("ppt_delete_slide_button")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(slides) { index, slide ->
                        val isSelected = index == safeIdx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) ColorPpt.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) ColorPpt else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .widthIn(min = 84.dp, max = 140.dp)
                                .clickable { selectedSlideIdx = index }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = "Slide ${index + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) ColorPpt else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = slide.title.ifBlank { "Untitled" },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExcelWorkbookEditor(
    workbook: ExcelWorkbook,
    onSave: (ExcelWorkbook) -> Unit,
    onCancel: () -> Unit
) {
    val sheets = remember(workbook) {
        mutableStateListOf<ExcelSheet>().apply {
            if (workbook.sheets.isEmpty()) {
                add(ExcelSheet("Sheet 1", listOf("Column A", "Column B"), listOf(listOf("", ""))))
            } else {
                addAll(workbook.sheets)
            }
        }
    }
    var selectedSheetIdx by remember(workbook) { mutableIntStateOf(0) }
    val safeSheetIdx = selectedSheetIdx.coerceIn(0, sheets.lastIndex)
    val currentSheet = sheets[safeSheetIdx]

    // -1 row means header row, >= 0 means data row index
    var selectedRowIdx by remember(safeSheetIdx) { mutableIntStateOf(-1) }
    var selectedColIdx by remember(safeSheetIdx) { mutableIntStateOf(0) }

    val safeColIdx = selectedColIdx.coerceIn(0, (currentSheet.headers.size - 1).coerceAtLeast(0))
    val activeCellLabel = if (selectedRowIdx < 0) {
        "Header Col ${safeColIdx + 1}"
    } else {
        val colLetter = ('A' + (safeColIdx % 26))
        "Cell $colLetter${selectedRowIdx + 2}"
    }
    val activeCellValue = if (selectedRowIdx < 0) {
        currentSheet.headers.getOrElse(safeColIdx) { "" }
    } else {
        currentSheet.rows.getOrNull(selectedRowIdx)?.getOrElse(safeColIdx) { "" } ?: ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .testTag("excel_editor_screen")
    ) {
        EditorTopBar(
            title = "Edit Spreadsheet",
            subtitle = workbook.fileName,
            accentColor = ColorExcel,
            saveTag = "excel_editor_save_button",
            cancelTag = "excel_editor_cancel_button",
            onCancel = onCancel,
            onSave = { onSave(workbook.copy(sheets = sheets.toList())) }
        )

        if (sheets.size > 1) {
            ScrollableTabRow(
                selectedTabIndex = safeSheetIdx,
                edgePadding = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                sheets.forEachIndexed { idx, s ->
                    Tab(
                        selected = idx == safeSheetIdx,
                        onClick = { selectedSheetIdx = idx },
                        text = { Text(s.name, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }

        // Formula / Cell Editor Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ColorExcel.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = activeCellLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ColorExcel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    OutlinedTextField(
                        value = activeCellValue,
                        onValueChange = { updated ->
                            if (selectedRowIdx < 0) {
                                val newHeaders = currentSheet.headers.toMutableList()
                                if (safeColIdx in newHeaders.indices) {
                                    newHeaders[safeColIdx] = updated
                                    sheets[safeSheetIdx] = currentSheet.copy(headers = newHeaders)
                                }
                            } else if (selectedRowIdx in currentSheet.rows.indices) {
                                val newRows = currentSheet.rows.mapIndexed { rIdx, row ->
                                    if (rIdx != selectedRowIdx) row
                                    else {
                                        val mutable = MutableList(currentSheet.headers.size) { c -> row.getOrElse(c) { "" } }
                                        mutable[safeColIdx] = updated
                                        mutable.toList()
                                    }
                                }
                                sheets[safeSheetIdx] = currentSheet.copy(rows = newRows)
                            }
                        },
                        singleLine = true,
                        placeholder = { Text("Enter cell value...") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("excel_cell_input")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val newRow = List(currentSheet.headers.size.coerceAtLeast(1)) { "" }
                            sheets[safeSheetIdx] = currentSheet.copy(rows = currentSheet.rows + listOf(newRow))
                            selectedRowIdx = currentSheet.rows.size
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("excel_add_row_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Row", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val nextColName = "Column ${('A' + (currentSheet.headers.size % 26))}"
                            val newHeaders = currentSheet.headers + nextColName
                            val newRows = currentSheet.rows.map { it + "" }
                            sheets[safeSheetIdx] = currentSheet.copy(headers = newHeaders, rows = newRows)
                            selectedColIdx = newHeaders.lastIndex
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("excel_add_col_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Column", fontSize = 12.sp)
                    }
                }
            }
        }

        // Interactive Grid
        val tableWidth = (currentSheet.headers.size * 140).dp.coerceAtLeast(360.dp)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            LazyColumn(modifier = Modifier.width(tableWidth)) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ColorExcel.copy(alpha = 0.18f))
                    ) {
                        currentSheet.headers.forEachIndexed { colIdx, header ->
                            val isSelected = selectedRowIdx == -1 && safeColIdx == colIdx
                            Box(
                                modifier = Modifier
                                    .width(140.dp)
                                    .border(
                                        width = if (isSelected) 2.dp else 0.5.dp,
                                        color = if (isSelected) ColorExcel else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    )
                                    .clickable {
                                        selectedRowIdx = -1
                                        selectedColIdx = colIdx
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = header.ifBlank { "(Header)" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                itemsIndexed(currentSheet.rows) { rowIdx, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (rowIdx % 2 == 0) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                            )
                    ) {
                        currentSheet.headers.indices.forEach { colIdx ->
                            val isSelected = selectedRowIdx == rowIdx && safeColIdx == colIdx
                            val cellVal = row.getOrElse(colIdx) { "" }
                            Box(
                                modifier = Modifier
                                    .width(140.dp)
                                    .border(
                                        width = if (isSelected) 2.dp else 0.5.dp,
                                        color = if (isSelected) ColorExcel else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                    )
                                    .clickable {
                                        selectedRowIdx = rowIdx
                                        selectedColIdx = colIdx
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = cellVal,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextDocumentEditor(
    textDoc: TextDocument,
    onSave: (String) -> Unit,
    onCancel: () -> Unit
) {
    var content by remember(textDoc) { mutableStateOf(textDoc.text) }
    val linesCount = content.lines().size
    val wordsCount = content.split("\\s+".toRegex()).count { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .testTag("text_editor_screen")
    ) {
        EditorTopBar(
            title = "Edit Text File",
            subtitle = "$linesCount lines • $wordsCount words • ${content.length} chars",
            accentColor = IndigoPrimary,
            saveTag = "text_editor_save_button",
            cancelTag = "text_editor_cancel_button",
            onCancel = onCancel,
            onSave = { onSave(content) }
        )

        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .testTag("text_editor_input"),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            ),
            shape = RoundedCornerShape(14.dp)
        )
    }
}
