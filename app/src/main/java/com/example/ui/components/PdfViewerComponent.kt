package com.example.ui.components

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.PdfEngine
import com.example.ui.theme.CosmicSunsetAmber
import com.example.ui.theme.IndigoPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

@Composable
fun PdfViewerComponent(
    file: File,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val fileKey = remember(file.absolutePath, file.lastModified(), file.length()) {
        "${file.absolutePath}:${file.lastModified()}:${file.length()}"
    }
    var session by remember(fileKey) { mutableStateOf<PdfEngine.PdfSession?>(null) }
    var totalPages by remember(fileKey) { mutableIntStateOf(1) }
    var pageRatios by remember(fileKey) { mutableStateOf<List<Float>>(emptyList()) }
    var isInitializing by remember(fileKey) { mutableStateOf(true) }

    // Bounded bitmap caches prevent OOM and GC stalls during rapid scrolling
    val pageCache = remember(fileKey) { LruCache<Int, Bitmap>(8) }
    val thumbCache = remember(fileKey) { LruCache<Int, Bitmap>(28) }

    var isVerticalMode by remember(fileKey) { mutableStateOf(true) }
    var isNightMode by remember(fileKey) { mutableStateOf(false) }
    var scale by remember(fileKey) { mutableFloatStateOf(1f) }
    val targetPageDimPx = if (scale > 1.4f) 1800 else 1180

    val nightColorFilter = remember {
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpPageInput by remember { mutableStateOf("") }

    val verticalListState = rememberLazyListState()
    val horizontalListState = rememberLazyListState()
    val thumbListState = rememberLazyListState()
    val horizontalPanState = rememberScrollState()
    val scope = rememberCoroutineScope()

    val currentVisiblePage by remember {
        derivedStateOf {
            val activeState = if (isVerticalMode) verticalListState else horizontalListState
            val info = activeState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) {
                activeState.firstVisibleItemIndex
            } else {
                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }?.index ?: activeState.firstVisibleItemIndex
            }
        }
    }

    fun scrollToPage(pageIdx: Int) {
        val target = pageIdx.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        scope.launch {
            if (isVerticalMode) {
                verticalListState.animateScrollToItem(target)
            } else {
                horizontalListState.animateScrollToItem(target)
            }
        }
    }

    // Open single PdfRenderer session off the main thread; close cleanly on leave
    LaunchedEffect(fileKey) {
        isInitializing = true
        val opened = withContext(Dispatchers.IO) {
            PdfEngine.openSession(file)
        }
        session?.close()
        session = opened
        pageRatios = opened.pageRatios
        totalPages = opened.pageCount
        isInitializing = false
    }

    DisposableEffect(fileKey) {
        onDispose {
            session?.close()
            session = null
            pageCache.evictAll()
            thumbCache.evictAll()
        }
    }

    LaunchedEffect(currentVisiblePage, totalPages) {
        if (totalPages > 1 && currentVisiblePage in 0 until totalPages) {
            thumbListState.animateScrollToItem(currentVisiblePage)
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("Jump to Page") },
            text = {
                Column {
                    Text("Enter page number (1 to $totalPages):", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = jumpPageInput,
                        onValueChange = { jumpPageInput = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = jumpPageInput.toIntOrNull()
                        if (target != null && target in 1..totalPages) {
                            scrollToPage(target - 1)
                        }
                        showJumpDialog = false
                    }
                ) { Text("Go") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (isNightMode) Color(0xFF050810) else Color(0xFF0F172A))
            .testTag("pdf_viewer_component")
    ) {
        if (!isFullscreen) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 3.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (currentVisiblePage > 0) scrollToPage(currentVisiblePage - 1) },
                        enabled = currentVisiblePage > 0,
                        modifier = Modifier.size(34.dp).testTag("pdf_prev_page")
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Page")
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable {
                            jumpPageInput = "${currentVisiblePage + 1}"
                            showJumpDialog = true
                        }
                    ) {
                        Text(
                            text = "${currentVisiblePage + 1} / $totalPages",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    IconButton(
                        onClick = { if (currentVisiblePage < totalPages - 1) scrollToPage(currentVisiblePage + 1) },
                        enabled = currentVisiblePage < totalPages - 1,
                        modifier = Modifier.size(34.dp).testTag("pdf_next_page")
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Next Page")
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            val pageToPreserve = currentVisiblePage
                            val nextVertical = !isVerticalMode
                            isVerticalMode = nextVertical
                            scope.launch {
                                if (nextVertical) {
                                    verticalListState.scrollToItem(pageToPreserve)
                                } else {
                                    horizontalListState.scrollToItem(pageToPreserve)
                                }
                            }
                        },
                        modifier = Modifier.size(36.dp).testTag("pdf_scroll_mode_toggle")
                    ) {
                        Icon(
                            imageVector = if (isVerticalMode) Icons.Default.SwapVert else Icons.Default.SwapHoriz,
                            contentDescription = if (isVerticalMode) "Switch to Horizontal Paging" else "Switch to Vertical Scroll",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { isNightMode = !isNightMode },
                        modifier = Modifier.size(36.dp).testTag("pdf_night_mode_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Brightness4,
                            contentDescription = "Toggle PDF Night Mode",
                            tint = if (isNightMode) CosmicSunsetAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { scale = (scale - 0.25f).coerceAtLeast(1f) },
                        enabled = scale > 1f,
                        modifier = Modifier.size(32.dp).testTag("pdf_zoom_out")
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
                    }

                    Text(
                        text = "${(scale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (scale > 1f) IndigoPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    IconButton(
                        onClick = { scale = (scale + 0.25f).coerceAtMost(3f) },
                        enabled = scale < 3f,
                        modifier = Modifier.size(32.dp).testTag("pdf_zoom_in")
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
                    }

                    if (scale > 1.05f) {
                        IconButton(onClick = { scale = 1f }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.RestartAlt, contentDescription = "Reset Zoom", modifier = Modifier.size(18.dp))
                        }
                    }

                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(34.dp).testTag("pdf_toggle_fullscreen")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                            contentDescription = "Toggle Fullscreen",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val viewportWidth = maxWidth
            val contentWidth = viewportWidth * scale

            val activeSession = session
            if (isInitializing || activeSession == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Opening PDF...", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                }
            } else if (!activeSession.isReady) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = activeSession.errorMessage ?: "Unable to preview this PDF.",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                com.example.engine.FileUtils.openFileExternal(context, file, "application/pdf")
                            }
                        ) {
                            Text("Open With External App", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (isVerticalMode) {
                val listModifier = if (scale > 1.01f) {
                    Modifier
                        .width(contentWidth)
                        .fillMaxHeight()
                } else {
                    Modifier.fillMaxSize()
                }
                val containerModifier = if (scale > 1.01f) {
                    Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalPanState, enabled = true)
                } else {
                    Modifier.fillMaxSize()
                }
                Box(modifier = containerModifier) {
                    LazyColumn(
                        state = verticalListState,
                        modifier = listModifier.testTag("pdf_vertical_list"),
                        contentPadding = PaddingValues(
                            start = if (isFullscreen) 4.dp else 10.dp,
                            end = if (isFullscreen) 4.dp else 10.dp,
                            top = if (isFullscreen) 8.dp else 12.dp,
                            bottom = if (isFullscreen) 24.dp else 84.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(count = totalPages, key = { it }, contentType = { "pdf_page" }) { pageIdx ->
                            val ratio = pageRatios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.2f, 5f)
                            LazyPdfPageCard(
                                session = activeSession,
                                pageCache = pageCache,
                                pageIdx = pageIdx,
                                targetDimPx = targetPageDimPx,
                                isFullscreen = isFullscreen,
                                colorFilter = if (isNightMode) nightColorFilter else null,
                                pageBackground = if (isNightMode) Color(0xFF121212) else Color.White,
                                onTap = onToggleFullscreen,
                                onDoubleTap = { scale = if (scale > 1.25f) 1f else 2f },
                                modifier = Modifier.fillMaxWidth().aspectRatio(ratio)
                            )
                        }
                    }
                }
            } else {
                val flingBehavior = rememberSnapFlingBehavior(lazyListState = horizontalListState)
                LazyRow(
                    state = horizontalListState,
                    flingBehavior = flingBehavior,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("pdf_horizontal_list"),
                    contentPadding = PaddingValues(horizontal = if (isFullscreen) 4.dp else 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(count = totalPages, key = { it }, contentType = { "pdf_page" }) { pageIdx ->
                        val ratio = pageRatios.getOrElse(pageIdx) { 0.707f }.coerceIn(0.2f, 5f)
                        LazyPdfPageCard(
                            session = session!!,
                            pageCache = pageCache,
                            pageIdx = pageIdx,
                            targetDimPx = targetPageDimPx,
                            isFullscreen = isFullscreen,
                            colorFilter = if (isNightMode) nightColorFilter else null,
                            pageBackground = if (isNightMode) Color(0xFF121212) else Color.White,
                            onTap = onToggleFullscreen,
                            onDoubleTap = { scale = if (scale > 1.25f) 1f else 2f },
                            modifier = Modifier
                                .width(viewportWidth - if (isFullscreen) 8.dp else 24.dp)
                                .aspectRatio(ratio)
                        )
                    }
                }
            }

            if (!isInitializing && activeSession?.isReady == true) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = if (isFullscreen) 32.dp else 10.dp, end = 12.dp)
                        .clickable {
                            jumpPageInput = "${currentVisiblePage + 1}"
                            showJumpDialog = true
                        }
                ) {
                    Text(
                        text = "${currentVisiblePage + 1} / $totalPages",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (!isFullscreen && !isInitializing && totalPages > 1 && session?.isReady == true) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                LazyRow(
                    state = thumbListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(count = totalPages, key = { it }, contentType = { "pdf_thumb" }) { idx ->
                        val isSelected = idx == currentVisiblePage
                        LazyPdfThumbItem(
                            session = session!!,
                            thumbCache = thumbCache,
                            pageIdx = idx,
                            isSelected = isSelected,
                            colorFilter = if (isNightMode) nightColorFilter else null,
                            onClick = { scrollToPage(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LazyPdfPageCard(
    session: PdfEngine.PdfSession,
    pageCache: LruCache<Int, Bitmap>,
    pageIdx: Int,
    targetDimPx: Int,
    isFullscreen: Boolean,
    colorFilter: ColorFilter?,
    pageBackground: Color,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cached = remember(session, pageIdx, targetDimPx) {
        pageCache.get(pageIdx)?.takeIf { maxOf(it.width, it.height) >= targetDimPx - 200 }
    }
    var renderFailed by remember(session, pageIdx, targetDimPx) { mutableStateOf(false) }
    val bitmap by produceState(initialValue = cached, session, pageIdx, targetDimPx) {
        if (value == null) {
            renderFailed = false
            val rendered = withContext(Dispatchers.IO) {
                session.renderPage(pageIdx, targetDimPx)
            }
            if (rendered != null) {
                pageCache.put(pageIdx, rendered)
                value = rendered
            } else {
                renderFailed = true
            }
        }
    }

    Card(
        modifier = modifier
            .pointerInput(pageIdx) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { onDoubleTap() }
                )
            }
            .testTag("pdf_page_$pageIdx"),
        shape = RoundedCornerShape(if (isFullscreen) 4.dp else 8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isFullscreen) 2.dp else 4.dp),
        colors = CardDefaults.cardColors(containerColor = pageBackground)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val currentBmp = bitmap
            if (currentBmp != null) {
                val imageBitmap = remember(currentBmp) { currentBmp.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "PDF Page ${pageIdx + 1}",
                    contentScale = ContentScale.FillBounds,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (renderFailed) {
                Text(
                    text = "Could not render Page ${pageIdx + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.Gray
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = IndigoPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Page ${pageIdx + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}

@Composable
private fun LazyPdfThumbItem(
    session: PdfEngine.PdfSession,
    thumbCache: LruCache<Int, Bitmap>,
    pageIdx: Int,
    isSelected: Boolean,
    colorFilter: ColorFilter?,
    onClick: () -> Unit
) {
    val thumb by produceState(initialValue = thumbCache.get(pageIdx), session, pageIdx) {
        if (value == null) {
            val bmp = withContext(Dispatchers.IO) {
                session.renderPage(pageIdx, 140)
            }
            if (bmp != null) {
                thumbCache.put(pageIdx, bmp)
                value = bmp
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable { onClick() }
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp, 50.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) IndigoPrimary else Color.LightGray,
                    shape = RoundedCornerShape(4.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val bmp = thumb
            if (bmp != null) {
                val thumbImg = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = thumbImg,
                    contentDescription = "Thumbnail page ${pageIdx + 1}",
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = "${pageIdx + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) IndigoPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
