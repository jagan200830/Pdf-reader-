package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DocumentItem
import com.example.ui.components.TopNavBar
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AllDocumentsScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentViewerScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ToolExecutionScreen
import com.example.ui.theme.CosmicBackground
import com.example.ui.theme.CosmicBackgroundGradientEnd
import com.example.ui.theme.CosmicBackgroundGradientMid
import com.example.ui.theme.CosmicBackgroundGradientStart
import com.example.ui.theme.CosmicNeonCyan
import com.example.ui.theme.CosmicNeonPurple
import com.example.ui.theme.DocMasterTheme
import com.example.ui.theme.IndigoPrimary
import com.example.viewmodel.DocMasterViewModel
import com.example.viewmodel.ScreenState

class MainActivity : ComponentActivity() {
    private val viewModel: DocMasterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsState()

            DocMasterTheme(darkTheme = isDarkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DocMasterApp(viewModel = viewModel)
                }
            }
        }

        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val uri: Uri? = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        }
        uri?.let { targetUri ->
            viewModel.handleIncomingUri(targetUri)
        }
    }
}

@Composable
fun DocMasterApp(viewModel: DocMasterViewModel) {
    val currentScreen by viewModel.screenState.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()

    val isMainTab = currentScreen in listOf(
        ScreenState.ALL_DOCUMENTS,
        ScreenState.HISTORY,
        ScreenState.BOOKMARKS,
        ScreenState.DASHBOARD
    )

    val backgroundBrush = androidx.compose.runtime.remember(isDarkMode) {
        if (isDarkMode) {
            Brush.verticalGradient(
                colors = listOf(
                    CosmicBackgroundGradientStart,
                    CosmicBackgroundGradientMid,
                    CosmicBackground,
                    CosmicBackgroundGradientEnd
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFEEF2FF),
                    Color(0xFFF8FAFC),
                    Color(0xFFFFFFFF)
                )
            )
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
        containerColor = Color.Transparent,
        topBar = {
            if (isMainTab) {
                TopNavBar(
                    currentScreen = currentScreen,
                    isDarkMode = isDarkMode,
                    onNavigate = { screen -> viewModel.setScreen(screen) },
                    onToggleTheme = { viewModel.toggleDarkMode() }
                )
            }
        },
        bottomBar = {
            if (isMainTab) {
                val navBarContainer = if (isDarkMode) Color(0xF009041A) else MaterialTheme.colorScheme.surface
                val activeAccent = if (isDarkMode) CosmicNeonCyan else IndigoPrimary
                val indicatorBg = if (isDarkMode) CosmicNeonPurple.copy(alpha = 0.25f) else IndigoPrimary.copy(alpha = 0.14f)

                Surface(
                    color = navBarContainer,
                    tonalElevation = if (isDarkMode) 0.dp else 4.dp,
                    shadowElevation = if (isDarkMode) 0.dp else 8.dp
                ) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        val navItems = androidx.compose.runtime.remember {
                            listOf(
                                Triple(ScreenState.ALL_DOCUMENTS, "Files", Icons.Default.FolderOpen),
                                Triple(ScreenState.HISTORY, "Recent", Icons.Default.History),
                                Triple(ScreenState.BOOKMARKS, "Bookmarks", Icons.Default.Bookmark),
                                Triple(ScreenState.DASHBOARD, "Tools", Icons.Default.Build)
                            )
                        }
                        navItems.forEach { (tabScreen, label, icon) ->
                            val selected = currentScreen == tabScreen
                            NavigationBarItem(
                                selected = selected,
                                onClick = { if (!selected) viewModel.setScreen(tabScreen) },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = activeAccent,
                                    selectedTextColor = activeAccent,
                                    indicatorColor = indicatorBg,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${label.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        isMainTab -> Modifier.padding(innerPadding)
                        currentScreen == ScreenState.DOCUMENT_VIEWER -> Modifier.fillMaxSize()
                        else -> Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    }
                )
        ) {
            if (isMainTab) {
                when (currentScreen) {
                    ScreenState.ALL_DOCUMENTS -> {
                        AllDocumentsScreen(
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onViewDocument = { docItem -> viewModel.openDocumentInViewer(docItem) }
                        )
                    }
                    ScreenState.HISTORY -> {
                        HistoryScreen(
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onViewDocument = { docItem -> viewModel.openDocumentInViewer(docItem) }
                        )
                    }
                    ScreenState.BOOKMARKS -> {
                        BookmarksScreen(
                            viewModel = viewModel,
                            onBack = { viewModel.navigateBack() },
                            onViewDocument = { docItem -> viewModel.openDocumentInViewer(docItem) }
                        )
                    }
                    ScreenState.DASHBOARD -> {
                        DashboardScreen(
                            viewModel = viewModel,
                            onOpenTool = { tool -> viewModel.openTool(tool) },
                            onViewDocument = { docItem -> viewModel.openDocumentInViewer(docItem) }
                        )
                    }
                    else -> Unit
                }
            } else {
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        fadeIn(androidx.compose.animation.core.tween(110)) togetherWith
                            fadeOut(androidx.compose.animation.core.tween(80))
                    },
                    label = "SubScreenTransition"
                ) { screen ->
                    when (screen) {
                        ScreenState.TOOL_WORKBENCH -> {
                            val activeTool by viewModel.activeTool.collectAsState()
                            if (activeTool != null) {
                                ToolExecutionScreen(
                                    tool = activeTool!!,
                                    viewModel = viewModel,
                                    onBack = { viewModel.navigateBack() },
                                    onPreviewFile = { file ->
                                        viewModel.openDocumentInViewer(
                                            DocumentItem(
                                                name = file.name,
                                                uri = Uri.fromFile(file),
                                                sizeBytes = file.length(),
                                                mimeType = when (file.extension.lowercase()) {
                                                    "pdf" -> "application/pdf"
                                                    "jpg", "jpeg" -> "image/jpeg"
                                                    "png" -> "image/png"
                                                    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                                    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                                    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                                                    else -> "text/plain"
                                                },
                                                tempFilePath = file.absolutePath
                                            )
                                        )
                                    }
                                )
                            } else {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    onOpenTool = { tool -> viewModel.openTool(tool) },
                                    onViewDocument = { docItem -> viewModel.openDocumentInViewer(docItem) }
                                )
                            }
                        }

                        ScreenState.DOCUMENT_VIEWER -> {
                            val viewingDoc by viewModel.viewingDoc.collectAsState()
                            DocumentViewerScreen(
                                documentItem = viewingDoc,
                                viewModel = viewModel,
                                onBack = { viewModel.navigateBack() }
                            )
                        }

                        ScreenState.ABOUT -> {
                            AboutScreen(
                                onBack = { viewModel.navigateBack() }
                            )
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}
