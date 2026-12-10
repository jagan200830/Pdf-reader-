package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import com.example.ui.components.ImageViewerComponent
import com.example.ui.components.PdfViewerComponent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.FileUtils
import com.example.engine.OfficeEngine
import com.example.engine.PdfEngine
import com.example.model.DocumentItem
import com.example.model.ExcelWorkbook
import com.example.model.PptPresentation
import com.example.model.TextDocument
import com.example.model.WordDocument
import com.example.model.WordElement
import com.example.ui.components.ExcelWorkbookEditor
import com.example.ui.components.PptPresentationEditor
import com.example.ui.components.TextDocumentEditor
import com.example.ui.components.WordDocumentEditor
import com.example.ui.theme.ColorExcel
import com.example.ui.theme.ColorPdf
import com.example.ui.theme.ColorPpt
import com.example.ui.theme.ColorWord
import com.example.ui.theme.CosmicNeonCyan
import com.example.ui.theme.CosmicTextPrimary
import com.example.ui.theme.CosmicTextSecondary
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.VioletSecondary
import com.example.viewmodel.DocMasterViewModel
import java.io.File

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.runtime.mutableFloatStateOf
import com.example.ui.theme.CosmicSunsetAmber

@Composable
fun DocumentViewerScreen(
    documentItem: DocumentItem?,
    viewModel: DocMasterViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val item = documentItem ?: viewModel.viewingDoc.collectAsState().value
    val excelDoc by viewModel.viewingExcel.collectAsState()
    val wordDoc by viewModel.viewingWord.collectAsState()
    val pptDoc by viewModel.viewingPpt.collectAsState()
    val textDoc by viewModel.viewingText.collectAsState()
    val bookmarkedKeys by viewModel.bookmarkedKeys.collectAsState()
    val isResolvingFile by viewModel.isResolvingViewerFile.collectAsState()
    val viewerError by viewModel.viewerErrorMessage.collectAsState()

    var isFullscreen by remember(item?.id) { mutableStateOf(false) }
    var isEditing by remember(item?.id) { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }

    BackHandler {
        if (isEditing) {
            isEditing = false
        } else {
            onBack()
        }
    }

    val allDocs by viewModel.allDeviceDocuments.collectAsState()
    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.importDocumentAndOpen(it) }
    }

    if (item == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = CosmicTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Document Viewer",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = CosmicTextPrimary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0x35190C3D)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x45A855F7))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(Color(0x3538BDF8)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = CosmicNeonCyan,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "View Mobile Documents",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = CosmicTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Browse your phone's storage, Downloads, or SD card to view PDF, Word, PowerPoint, Excel, and Text without converting.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = CosmicTextSecondary
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            pickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "application/vnd.ms-powerpoint",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "application/vnd.ms-excel",
                                    "text/*",
                                    "*/*"
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Browse Mobile Files", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (allDocs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Detected Mobile Documents (${allDocs.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = CosmicTextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(allDocs) { doc ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.openDocumentInViewer(doc) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0x22180C3D)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x22E9D5FF))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = CosmicNeonCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = doc.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = CosmicTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FileUtils.formatFileSize(doc.sizeBytes),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CosmicTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val file = remember(item.tempFilePath) { item.tempFilePath?.let { File(it) } }
    val ext = remember(item.name, item.mimeType, item.tempFilePath) {
        val fromName = item.name.substringAfterLast('.', "").lowercase()
        if (fromName in setOf("pdf", "docx", "doc", "rtf", "xlsx", "xls", "xlsm", "csv", "tsv", "pptx", "ppt", "txt", "md", "json", "log", "xml", "jpg", "jpeg", "png", "webp")) {
            fromName
        } else {
            FileUtils.extensionFromMimeType(item.mimeType) ?: fromName.ifBlank { "pdf" }
        }
    }

    val isExcelExt = ext in listOf("xlsx", "xls", "xlsm", "csv", "tsv")
    val isWordExt = ext in listOf("docx", "doc", "rtf")
    val isPptExt = ext in listOf("pptx", "ppt")
    val isImageExt = ext in listOf("jpg", "jpeg", "png", "webp")
    val isEditableFormat = isExcelExt || isWordExt || isPptExt || (ext != "pdf" && !isImageExt)
    val canStartEdit = when {
        isExcelExt -> excelDoc != null
        isWordExt -> wordDoc != null
        isPptExt -> pptDoc != null
        ext != "pdf" && !isImageExt -> textDoc != null
        else -> false
    }

    LaunchedEffect(item.id, canStartEdit) {
        if (canStartEdit && viewModel.consumeOpenEditorOnStart()) {
            isEditing = true
        }
    }

    // Rename Dialog
    if (showRenameDialog && file != null) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = {
                Text("Rename Document", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        "Enter new filename:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        singleLine = true,
                        label = { Text("Name") },
                        trailingIcon = {
                            if (ext.isNotEmpty()) {
                                Text(
                                    text = ".$ext",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInput.trim()
                        if (trimmed.isNotBlank()) {
                            val renamed = viewModel.renameOutputFile(file, trimmed)
                            if (renamed != null) {
                                Toast.makeText(context, "Renamed to ${renamed.name}", Toast.LENGTH_SHORT).show()
                            }
                            showRenameDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Full-screen in-app Editor mode (Word / PowerPoint / Excel / Text)
    if (isEditing) {
        when {
            isWordExt && wordDoc != null -> {
                WordDocumentEditor(
                    doc = wordDoc!!,
                    onSave = { updatedDoc ->
                        viewModel.saveEditedWord(updatedDoc, file) { saved ->
                            isEditing = false
                            val msg = if (saved != null) "Saved ${saved.name}" else "Failed to save Word document"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onCancel = { isEditing = false }
                )
                return
            }
            isPptExt && pptDoc != null -> {
                PptPresentationEditor(
                    ppt = pptDoc!!,
                    onSave = { updatedPpt ->
                        viewModel.saveEditedPpt(updatedPpt, file) { saved ->
                            isEditing = false
                            val msg = if (saved != null) "Saved ${saved.name}" else "Failed to save presentation"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onCancel = { isEditing = false }
                )
                return
            }
            isExcelExt && excelDoc != null -> {
                ExcelWorkbookEditor(
                    workbook = excelDoc!!,
                    onSave = { updatedWorkbook ->
                        viewModel.saveEditedExcel(updatedWorkbook, file) { saved ->
                            isEditing = false
                            val msg = if (saved != null) "Saved ${saved.name}" else "Failed to save spreadsheet"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onCancel = { isEditing = false }
                )
                return
            }
            textDoc != null -> {
                TextDocumentEditor(
                    textDoc = textDoc!!,
                    onSave = { newText ->
                        viewModel.saveEditedText(newText, file, item.name) { saved ->
                            isEditing = false
                            val msg = if (saved != null) "Saved ${saved.name}" else "Failed to save file"
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onCancel = { isEditing = false }
                )
                return
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("document_viewer_screen")
    ) {
        // Top Toolbar
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("viewer_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }

                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (file != null && file.exists()) {
                            IconButton(
                                onClick = {
                                    renameInput = item.nameWithoutExtension()
                                    showRenameDialog = true
                                },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("viewer_rename_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Rename file",
                                    tint = IndigoPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${ext.uppercase()} • ${FileUtils.formatFileSize(item.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isEditableFormat && canStartEdit) {
                    Button(
                        onClick = { isEditing = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isWordExt -> ColorWord
                                isPptExt -> ColorPpt
                                isExcelExt -> ColorExcel
                                else -> IndigoPrimary
                            }
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("viewer_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val isPinned = bookmarkedKeys.contains(viewModel.bookmarkKey(item)) || bookmarkedKeys.contains(item.name)
                IconButton(
                    onClick = { viewModel.toggleBookmark(item) },
                    modifier = Modifier.testTag("viewer_bookmark_button")
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isPinned) "Remove bookmark" else "Bookmark document",
                        tint = if (isPinned) CosmicSunsetAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (file != null && file.exists()) {
                    IconButton(
                        onClick = {
                            if (!FileUtils.openFileExternal(context, file, item.mimeType)) {
                                Toast.makeText(
                                    context,
                                    "No external app found to open .${ext.uppercase()}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.testTag("viewer_open_with_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open with external app",
                            tint = IndigoPrimary
                        )
                    }

                    IconButton(
                        onClick = { FileUtils.shareFile(context, file, item.mimeType) },
                        modifier = Modifier.testTag("viewer_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = IndigoPrimary)
                    }
                }

                IconButton(
                    onClick = { isFullscreen = !isFullscreen },
                    modifier = Modifier.testTag("viewer_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = "Toggle Fullscreen"
                    )
                }
            }
        }

        // Body Content based on document extension
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isResolvingFile -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = IndigoPrimary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Preparing preview...")
                        }
                    }
                }
                viewerError != null -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = viewerError!!,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onBack) {
                                Text("Go Back")
                            }
                        }
                    }
                }
                ext == "pdf" -> {
                    if (file != null && file.exists()) {
                        PdfViewerComponent(
                            file = file,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { isFullscreen = !isFullscreen }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("PDF file not available.")
                        }
                    }
                }
                isImageExt -> {
                    if (file != null && file.exists()) {
                        ImageViewerComponent(
                            file = file,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { isFullscreen = !isFullscreen }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Image file not available.")
                        }
                    }
                }
                isExcelExt -> {
                    if (excelDoc != null) {
                        ExcelDocumentView(
                            workbook = excelDoc!!,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { isFullscreen = !isFullscreen },
                            onEdit = { isEditing = true },
                            onExportPdf = {
                                val out = File(context.cacheDir, "${item.nameWithoutExtension()}.pdf")
                                excelDoc!!.sheets.firstOrNull()?.let { sheet ->
                                    if (OfficeEngine.exportExcelToPdf(sheet, out)) {
                                        FileUtils.shareFile(context, out, "application/pdf")
                                    }
                                }
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = ColorExcel)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Loading spreadsheet...")
                            }
                        }
                    }
                }
                isWordExt -> {
                    if (wordDoc != null) {
                        WordDocumentView(
                            doc = wordDoc!!,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { isFullscreen = !isFullscreen },
                            onEdit = { isEditing = true },
                            onExportPdf = {
                                val out = File(context.cacheDir, "${item.nameWithoutExtension()}.pdf")
                                if (OfficeEngine.exportWordToPdf(wordDoc!!, out)) {
                                    FileUtils.shareFile(context, out, "application/pdf")
                                }
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = ColorWord)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Loading Word document...")
                            }
                        }
                    }
                }
                isPptExt -> {
                    if (pptDoc != null) {
                        PptDocumentView(
                            ppt = pptDoc!!,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { isFullscreen = !isFullscreen },
                            onEdit = { isEditing = true },
                            onExportPdf = {
                                val out = File(context.cacheDir, "${item.nameWithoutExtension()}.pdf")
                                if (OfficeEngine.exportPptToPdf(pptDoc!!, out)) {
                                    FileUtils.shareFile(context, out, "application/pdf")
                                }
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = ColorPpt)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Loading presentation slides...")
                            }
                        }
                    }
                }
                else -> {
                    // Plain text / Code viewer
                    if (textDoc != null) {
                        TextDocumentView(
                            textDoc = textDoc!!,
                            isFullscreen = isFullscreen,
                            onToggleFullscreen = { isFullscreen = !isFullscreen },
                            onEdit = { isEditing = true }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = IndigoPrimary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Loading document...")
                            }
                        }
                    }
                }
            }

            // Floating 'Download to Device' button using MediaStore API
            if (!isFullscreen && !isEditing && file != null && file.exists()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        val uri = FileUtils.saveFileToDownloads(context, file, item.mimeType)
                        if (uri != null) {
                            Toast.makeText(context, "Saved to Downloads/DocMaster: ${file.name}", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Failed to save file", Toast.LENGTH_SHORT).show()
                        }
                    },
                    icon = { Icon(Icons.Default.Download, contentDescription = null) },
                    text = { Text("Download", fontWeight = FontWeight.Bold) },
                    containerColor = IndigoPrimary,
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .testTag("viewer_download_fab")
                )
            }
        }
    }
}

@Composable
fun ExcelDocumentView(
    workbook: ExcelWorkbook,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onEdit: () -> Unit,
    onExportPdf: () -> Unit
) {
    var selectedSheetIdx by remember(workbook) { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val currentSheet = workbook.sheets.getOrNull(selectedSheetIdx) ?: workbook.sheets.firstOrNull()
    if (currentSheet == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Empty spreadsheet")
        }
        return
    }

    val filteredRows = if (searchQuery.isBlank()) currentSheet.rows else {
        currentSheet.rows.filter { row ->
            row.any { it.contains(searchQuery, ignoreCase = true) }
        }
    }

    val tableWidth = (currentSheet.headers.size * 150).dp.coerceAtLeast(360.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        if (!isFullscreen) {
            // Sheet Tabs
            if (workbook.sheets.size > 1) {
                ScrollableTabRow(
                    selectedTabIndex = selectedSheetIdx.coerceIn(0, workbook.sheets.lastIndex),
                    edgePadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    workbook.sheets.forEachIndexed { index, sheet ->
                        Tab(
                            selected = selectedSheetIdx == index,
                            onClick = { selectedSheetIdx = index },
                            text = { Text(sheet.name, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            // Search & Actions Bar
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
                    placeholder = { Text("Search cells...") },
                    modifier = Modifier.weight(1f),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = ColorExcel)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", fontSize = 12.sp, color = ColorExcel, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.buttonColors(containerColor = ColorExcel),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", fontSize = 12.sp)
                }
            }
        }

        // Spreadsheet Table Grid
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (isFullscreen) 0.dp else 12.dp)
                .horizontalScroll(rememberScrollState())
                .clickable { onToggleFullscreen() }
        ) {
            LazyColumn(
                modifier = Modifier.width(tableWidth),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                // Headers Row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ColorExcel.copy(alpha = 0.18f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            .padding(vertical = 10.dp)
                    ) {
                        for (header in currentSheet.headers) {
                            Text(
                                text = header,
                                modifier = Modifier
                                    .width(150.dp)
                                    .padding(horizontal = 8.dp),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Data Rows
                itemsIndexed(filteredRows) { index, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (index % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            .padding(vertical = 9.dp)
                    ) {
                        for (colIdx in currentSheet.headers.indices) {
                            val cellText = if (colIdx in row.indices) row[colIdx] else ""
                            Text(
                                text = cellText,
                                modifier = Modifier
                                    .width(150.dp)
                                    .padding(horizontal = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordDocumentView(
    doc: WordDocument,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onEdit: () -> Unit,
    onExportPdf: () -> Unit
) {
    var fontScale by remember { mutableFloatStateOf(1f) }
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Document",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                TextButton(
                    onClick = { fontScale = (fontScale - 0.1f).coerceAtLeast(0.8f) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text("A-", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                TextButton(
                    onClick = { fontScale = (fontScale + 0.1f).coerceAtMost(1.6f) },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text("A+", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = ColorWord)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit", fontSize = 12.sp, color = ColorWord, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.buttonColors(containerColor = ColorWord),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", fontSize = 12.sp)
                }
            }
        }

        // Formatted Document Canvas
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(if (isFullscreen) 0.dp else 16.dp)
                .clickable { onToggleFullscreen() },
            shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isFullscreen) 0.dp else 2.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isFullscreen) 12.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(doc.elements) { element ->
                    when (element) {
                        is WordElement.Paragraph -> {
                            when {
                                element.isHeading -> {
                                    Text(
                                        text = element.text,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (20f * fontScale).sp,
                                            color = ColorWord
                                        )
                                    )
                                }
                                element.isBullet -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = (14f * fontScale).sp
                                            ),
                                            color = ColorWord,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        Text(
                                            text = element.text,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = (14f * fontScale).sp),
                                            lineHeight = (22f * fontScale).sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                else -> {
                                    Text(
                                        text = element.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = (14f * fontScale).sp),
                                        lineHeight = (22f * fontScale).sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        is WordElement.Table -> {
                            val cols = element.headers.size.coerceAtLeast(1)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .border(1.dp, ColorWord.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(ColorWord.copy(alpha = 0.16f))
                                        .padding(vertical = 8.dp)
                                ) {
                                    element.headers.forEach { header ->
                                        Text(
                                            text = header,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = ColorWord,
                                            modifier = Modifier
                                                .width(130.dp)
                                                .padding(horizontal = 8.dp)
                                        )
                                    }
                                }
                                element.rows.forEachIndexed { rIdx, row ->
                                    Row(
                                        modifier = Modifier
                                            .background(
                                                if (rIdx % 2 == 0) Color.Transparent
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                            )
                                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                            .padding(vertical = 7.dp)
                                    ) {
                                        for (c in 0 until cols) {
                                            Text(
                                                text = row.getOrElse(c) { "" },
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier
                                                    .width(130.dp)
                                                    .padding(horizontal = 8.dp)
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

@Composable
fun PptDocumentView(
    ppt: PptPresentation,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onEdit: () -> Unit,
    onExportPdf: () -> Unit
) {
    var currentSlideIdx by remember(ppt) { mutableIntStateOf(0) }
    val safeIdx = currentSlideIdx.coerceIn(0, (ppt.slides.size - 1).coerceAtLeast(0))
    val currentSlide = ppt.slides.getOrNull(safeIdx) ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color(0xFF0F172A) else MaterialTheme.colorScheme.background)
    ) {
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Slide ${currentSlide.slideNumber} of ${ppt.slides.size}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )

                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = ColorPpt)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Slides", fontSize = 12.sp, color = ColorPpt, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.buttonColors(containerColor = ColorPpt),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", fontSize = 12.sp)
                }
            }
        }

        // Slide Canvas card
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(if (isFullscreen) 0.dp else 16.dp)
                .pointerInput(ppt, safeIdx, isFullscreen) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (isFullscreen && ppt.slides.size > 1 && offset.x < size.width * 0.25f && safeIdx > 0) {
                                currentSlideIdx = safeIdx - 1
                            } else if (isFullscreen && ppt.slides.size > 1 && offset.x > size.width * 0.75f && safeIdx < ppt.slides.size - 1) {
                                currentSlideIdx = safeIdx + 1
                            } else {
                                onToggleFullscreen()
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.height(360.dp)),
                shape = if (isFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isFullscreen) 0.dp else 8.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top presentation accent banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isFullscreen) 6.dp else 10.dp)
                            .background(ColorPpt)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isFullscreen) 20.dp else 24.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = currentSlide.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = ColorPpt
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        currentSlide.contentLines.forEach { line ->
                            Row(
                                modifier = Modifier.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ColorPpt)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Slide Navigation Carousel (only when not in fullscreen)
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 80.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (safeIdx > 0) currentSlideIdx = safeIdx - 1 },
                    enabled = safeIdx > 0
                ) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = null)
                    Text("Previous")
                }

                Text(
                    "${safeIdx + 1} / ${ppt.slides.size}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                )

                OutlinedButton(
                    onClick = { if (safeIdx < ppt.slides.size - 1) currentSlideIdx = safeIdx + 1 },
                    enabled = safeIdx < ppt.slides.size - 1
                ) {
                    Text("Next")
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
fun TextDocumentView(
    textDoc: TextDocument,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onEdit: () -> Unit
) {
    var fontScale by remember { mutableFloatStateOf(1f) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clickable { onToggleFullscreen() }
    ) {
        if (!isFullscreen) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${textDoc.lineCount}L • ${textDoc.wordCount}W", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { fontScale = (fontScale - 0.1f).coerceAtLeast(0.8f) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) { Text("A-", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    TextButton(
                        onClick = { fontScale = (fontScale + 0.1f).coerceAtMost(1.6f) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) { Text("A+", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isFullscreen) 8.dp else 12.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            itemsIndexed(textDoc.lines) { index, line ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${index + 1}".padStart(4, ' '),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        fontFamily = FontFamily.Monospace,
                        fontSize = (12f * fontScale).sp,
                        modifier = Modifier.width(36.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = line,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        fontSize = (12f * fontScale).sp
                    )
                }
            }
        }
    }
}
