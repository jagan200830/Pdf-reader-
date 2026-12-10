package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.FileUtils
import com.example.model.DocTool
import com.example.model.DocumentItem
import com.example.model.ToolId
import com.example.ui.components.DeviceDocumentCard
import com.example.ui.theme.ColorExcel
import com.example.ui.theme.ColorPdf
import com.example.ui.theme.ColorPpt
import com.example.ui.theme.ColorWord
import com.example.ui.theme.CosmicNeonCyan
import com.example.ui.theme.CosmicNeonPurple
import com.example.ui.theme.IndigoPrimary
import com.example.viewmodel.DocMasterViewModel
import com.example.viewmodel.SortOrder
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllDocumentsScreen(
    viewModel: DocMasterViewModel,
    onBack: () -> Unit,
    onViewDocument: (DocumentItem) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardBg = if (isDark) Color(0x35190C3D) else MaterialTheme.colorScheme.surface
    val cardBorder = if (isDark) Color(0x28E9D5FF) else MaterialTheme.colorScheme.outlineVariant

    val allDocs by viewModel.allDeviceDocuments.collectAsState()
    val isLoading by viewModel.isLoadingDocuments.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val bookmarkedKeys by viewModel.bookmarkedKeys.collectAsState()
    val localDocsDir = remember(context) { File(context.filesDir, "device_documents").absolutePath }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var newDocTitleInput by remember { mutableStateOf("") }
    var docToRename by remember { mutableStateOf<DocumentItem?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            for (uri in uris) {
                viewModel.importDocumentAndOpen(uri)
            }
            Toast.makeText(context, "Opened ${uris.size} document(s)", Toast.LENGTH_SHORT).show()
        }
    }

    val formatCounts = remember(allDocs) {
        val pdf = allDocs.count { it.name.substringAfterLast('.', "").lowercase() == "pdf" }
        val word = allDocs.count { it.name.substringAfterLast('.', "").lowercase() in listOf("docx", "doc", "rtf") }
        val excel = allDocs.count { it.name.substringAfterLast('.', "").lowercase() in listOf("xlsx", "xls", "xlsm", "csv", "tsv") }
        val ppt = allDocs.count { it.name.substringAfterLast('.', "").lowercase() in listOf("pptx", "ppt") }
        val txt = allDocs.count { it.name.substringAfterLast('.', "").lowercase() in listOf("txt", "md", "json", "log", "xml") }
        mapOf(
            "All" to allDocs.size,
            "PDF" to pdf,
            "Word" to word,
            "Excel" to excel,
            "PPT" to ppt,
            "TXT" to txt
        )
    }

    val filteredAndSortedDocs = remember(allDocs, selectedFilter, searchQuery, sortOrder) {
        val cleanQuery = searchQuery.trim()
        val filtered = allDocs.filter { doc ->
            val ext = doc.name.substringAfterLast(".", "").lowercase()
            val matchesCategory = when (selectedFilter) {
                "PDF" -> ext == "pdf"
                "Word" -> ext in listOf("docx", "doc", "rtf")
                "Excel" -> ext in listOf("xlsx", "xls", "xlsm", "csv", "tsv")
                "PPT" -> ext in listOf("pptx", "ppt")
                "TXT" -> ext in listOf("txt", "md", "json", "log", "xml")
                else -> true
            }
            val matchesSearch = cleanQuery.isBlank() ||
                doc.name.contains(cleanQuery, ignoreCase = true) ||
                ext.contains(cleanQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
        when (sortOrder) {
            SortOrder.DATE_DESC -> filtered.sortedByDescending { it.dateModified }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            SortOrder.TYPE_ASC -> filtered.sortedBy { it.name.substringAfterLast('.', "").lowercase() }
        }
    }

    // Rename Dialog
    if (docToRename != null) {
        val targetDoc = docToRename!!
        val targetFile = targetDoc.tempFilePath?.let { File(it) }
        val ext = targetDoc.name.substringAfterLast('.', "")
        AlertDialog(
            onDismissRequest = { docToRename = null },
            title = { Text("Rename Document", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Filename") },
                    trailingIcon = {
                        if (ext.isNotEmpty()) {
                            Text(".$ext", modifier = Modifier.padding(end = 10.dp), fontWeight = FontWeight.Bold)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (targetFile != null && targetFile.exists() && renameInput.isNotBlank()) {
                            val renamed = viewModel.renameOutputFile(targetFile, renameInput)
                            if (renamed != null) {
                                Toast.makeText(context, "Renamed to ${renamed.name}", Toast.LENGTH_SHORT).show()
                            }
                        }
                        docToRename = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { docToRename = null }) { Text("Cancel") }
            }
        )
    }

    // Create / Open Modal Bottom Sheet
    if (showCreateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Create New Document or Browse",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = newDocTitleInput,
                    onValueChange = { newDocTitleInput = it },
                    label = { Text("Optional Document Name") },
                    placeholder = { Text("e.g. Project_Notes") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("new_doc_title_input")
                )
                Spacer(modifier = Modifier.height(14.dp))

                val createOptions = listOf(
                    Triple("docx", "New Word Document (.docx)", ColorWord),
                    Triple("pptx", "New PowerPoint Deck (.pptx)", ColorPpt),
                    Triple("xlsx", "New Excel Spreadsheet (.xlsx)", ColorExcel),
                    Triple("txt", "New Text Note (.txt)", CosmicNeonPurple)
                )
                createOptions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (ext, title, color) ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = color.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        val titleCopy = newDocTitleInput
                                        newDocTitleInput = ""
                                        showCreateSheet = false
                                        viewModel.createNewDocument(ext, titleCopy)
                                    }
                                    .testTag("create_new_$ext")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = color,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        showCreateSheet = false
                        filePickerLauncher.launch(arrayOf("*/*"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("sheet_browse_device_button")
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Browse Mobile Storage", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("all_documents_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("all_documents_list"),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // Search + Refresh + Browse Header Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("all_docs_search_input"),
                        placeholder = {
                            Text(
                                "Search PDF, Word, Excel, PPT...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = IndigoPrimary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = cardBg,
                            unfocusedContainerColor = cardBg,
                            focusedBorderColor = IndigoPrimary,
                            unfocusedBorderColor = cardBorder,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        singleLine = true
                    )

                    Surface(
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        IconButton(
                            onClick = { viewModel.loadAllDocuments() },
                            modifier = Modifier.size(48.dp).testTag("refresh_device_docs_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh files", tint = IndigoPrimary)
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = IndigoPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, IndigoPrimary.copy(alpha = 0.35f))
                    ) {
                        IconButton(
                            onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.size(48.dp).testTag("browse_device_storage_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = "Browse Storage", tint = IndigoPrimary)
                        }
                    }
                }
            }

            // Color-Coded Format Summary Grid (All, PDF, Word, Excel, PPT, TXT)
            item(key = "format_tiles", contentType = "format_tiles") {
                val tiles = remember(isDark) {
                    listOf(
                        Triple("All", if (isDark) CosmicNeonCyan else IndigoPrimary, Icons.Default.FolderOpen),
                        Triple("PDF", ColorPdf, Icons.Default.PictureAsPdf),
                        Triple("Word", ColorWord, Icons.Default.Description),
                        Triple("Excel", ColorExcel, Icons.Default.TableChart),
                        Triple("PPT", ColorPpt, Icons.Default.Slideshow),
                        Triple("TXT", CosmicNeonPurple, Icons.Default.Description)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tiles.chunked(3).forEach { rowTiles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowTiles.forEach { (category, accent, icon) ->
                                val isSelected = selectedFilter == category
                                val count = formatCounts[category] ?: 0
                                FormatCategoryTile(
                                    label = category,
                                    count = count,
                                    accent = accent,
                                    icon = icon,
                                    isSelected = isSelected,
                                    isDark = isDark,
                                    onClick = { selectedFilter = category },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Count + Sort Row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedFilter.uppercase()} FILES (${filteredAndSortedDocs.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .clickable { showSortMenu = true }
                                .testTag("sort_order_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort files",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = sortOrder.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (showSortMenu) {
                            DropdownMenu(
                                expanded = true,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                SortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = order.label,
                                                fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal,
                                                color = if (order == sortOrder) IndigoPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.setSortOrder(order)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Document List
            if (filteredAndSortedDocs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(70.dp)
                                    .clip(CircleShape)
                                    .background(IndigoPrimary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(34.dp))
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isNotEmpty()) "No files matching \"$searchQuery\"" else "No $selectedFilter files yet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap + New / Open below to create a document or browse phone storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredAndSortedDocs,
                    key = { it.id },
                    contentType = { "doc_card" }
                ) { doc ->
                    val key = remember(doc) { viewModel.bookmarkKey(doc) }
                    val isPinned = bookmarkedKeys.contains(key) || bookmarkedKeys.contains(doc.name)
                    val canDelete = doc.tempFilePath?.startsWith(localDocsDir) == true

                    DeviceDocumentCard(
                        doc = doc,
                        isBookmarked = isPinned,
                        canDelete = canDelete,
                        onOpen = { onViewDocument(doc) },
                        onEdit = {
                            viewModel.openDocumentInEditor(doc)
                        },
                        onToggleBookmark = { viewModel.toggleBookmark(doc) },
                        onRename = {
                            val file = doc.tempFilePath?.let { File(it) }
                            if (file != null && file.exists()) {
                                docToRename = doc
                                renameInput = doc.nameWithoutExtension()
                            } else {
                                Toast.makeText(context, "Open file first to rename", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenWith = {
                            val file = doc.tempFilePath?.let { File(it) }
                            if (file != null && file.exists()) {
                                if (!FileUtils.openFileExternal(context, file, doc.mimeType)) {
                                    Toast.makeText(context, "No external app found", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                onViewDocument(doc)
                            }
                        },
                        onShare = {
                            val file = doc.tempFilePath?.let { File(it) }
                            if (file != null && file.exists()) {
                                FileUtils.shareFile(context, file, doc.mimeType)
                            } else {
                                Toast.makeText(context, "Open file first to share", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onProcessWithTools = {
                            val ext = doc.name.substringAfterLast(".", "").lowercase()
                            val tool = when (ext) {
                                "pdf" -> DocTool.ALL_TOOLS.find { it.id == ToolId.COMPRESS_PDF }
                                "docx", "doc" -> DocTool.ALL_TOOLS.find { it.id == ToolId.WORD_TO_PDF }
                                "xlsx", "xls", "csv" -> DocTool.ALL_TOOLS.find { it.id == ToolId.EXCEL_TO_PDF }
                                "pptx", "ppt" -> DocTool.ALL_TOOLS.find { it.id == ToolId.PPT_TO_PDF }
                                else -> DocTool.ALL_TOOLS.find { it.id == ToolId.VIEW_DOCUMENT }
                            }
                            if (tool != null) {
                                viewModel.addFiles(listOf(doc.uri))
                                viewModel.openTool(tool)
                            } else {
                                onViewDocument(doc)
                            }
                        },
                        onDelete = {
                            viewModel.deleteDeviceDocument(doc)
                            Toast.makeText(context, "Deleted ${doc.name}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        // FAB to Create New Office Document or Browse Device
        ExtendedFloatingActionButton(
            onClick = { showCreateSheet = true },
            icon = { Icon(Icons.Default.Add, contentDescription = null, tint = Color.White) },
            text = { Text("New / Open", fontWeight = FontWeight.Bold, color = Color.White) },
            containerColor = IndigoPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_open_document")
        )
    }
}

@Composable
private fun FormatCategoryTile(
    label: String,
    count: Int,
    accent: Color,
    icon: ImageVector,
    isSelected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = when {
        isSelected -> accent.copy(alpha = if (isDark) 0.28f else 0.16f)
        isDark -> Color(0x30190C3D)
        else -> MaterialTheme.colorScheme.surface
    }
    val border = if (isSelected) accent else if (isDark) Color(0x22FFFFFF) else MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = modifier
            .clickable { onClick() }
            .testTag("format_tile_${label.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark || isSelected) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
