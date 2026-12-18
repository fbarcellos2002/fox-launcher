package com.fbarcellos.foxlauncher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.NoteDocumentExporter
import com.fbarcellos.foxlauncher.data.NoteExportFormat
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.service.FoxNotificationListenerService
import com.fbarcellos.foxlauncher.system.SystemActions
import com.fbarcellos.foxlauncher.ui.components.ActionSheetOrigin
import com.fbarcellos.foxlauncher.ui.components.AppActionSheet
import com.fbarcellos.foxlauncher.ui.components.DragPayload
import com.fbarcellos.foxlauncher.ui.components.FolderDialog
import com.fbarcellos.foxlauncher.ui.components.UpdateBannerDialog
import com.fbarcellos.foxlauncher.ui.components.WidgetPickerSheet
import com.fbarcellos.foxlauncher.ui.components.rememberLauncherDragController
import com.fbarcellos.foxlauncher.ui.drawer.AppDrawerSheet
import com.fbarcellos.foxlauncher.ui.home.DragPreviewOverlay
import com.fbarcellos.foxlauncher.ui.home.HomeQuickMenuSheet
import com.fbarcellos.foxlauncher.ui.home.HomeScreen
import com.fbarcellos.foxlauncher.ui.home.LauncherViewModel
import com.fbarcellos.foxlauncher.ui.settings.SettingsSheet
import com.fbarcellos.foxlauncher.ui.theme.FoxLauncherTheme
import com.fbarcellos.foxlauncher.ui.wallpaper.WallpaperStudioSheet
import com.fbarcellos.foxlauncher.wallpaper.WallpaperCropSpec
import com.fbarcellos.foxlauncher.wallpaper.WallpaperHelper
import com.fbarcellos.foxlauncher.wallpaper.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface OpenFolderTarget {
    data class HomeFolder(val folderId: String) : OpenFolderTarget
    data class DrawerFolderTarget(val folderId: String) : OpenFolderTarget
}

private data class SelectedAppAction(
    val app: AppInfo,
    val origin: ActionSheetOrigin,
)

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetProvider: AppWidgetProviderInfo? = null
    private var pendingWidgetTargetPage: Int = 0
    private var pendingWidgetTargetStackId: String? = null

    private var pendingExportNote: QuickNote? = null
    private var pendingExportFormat: NoteExportFormat? = null

    private var homeReturnSignal by mutableIntStateOf(0)
    private var permissionRefreshTick by mutableIntStateOf(0)
    private var pendingWallpaperPickTarget: WallpaperTarget = WallpaperTarget.HOME
    private var lockWallpaperUri by mutableStateOf<Uri?>(null)
    private var homeWallpaperUri by mutableStateOf<Uri?>(null)
    private var lockWallpaperCrop by mutableStateOf(WallpaperCropSpec())
    private var homeWallpaperCrop by mutableStateOf(WallpaperCropSpec())
    private var savedWallpaperPreviewTick by mutableIntStateOf(0)
    private var isWallpaperBusy by mutableStateOf(false)

    private val pickWallpaperImageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            when (pendingWallpaperPickTarget) {
                WallpaperTarget.LOCK -> {
                    lockWallpaperUri = uri
                    lockWallpaperCrop = WallpaperCropSpec()
                }
                WallpaperTarget.HOME -> {
                    homeWallpaperUri = uri
                    homeWallpaperCrop = WallpaperCropSpec()
                }
            }
        }
    }

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        val note = pendingExportNote
        val format = pendingExportFormat
        pendingExportNote = null
        pendingExportFormat = null
        if (result.resultCode == RESULT_OK && uri != null && note != null && format != null) {
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        contentResolver.openOutputStream(uri)?.use { out ->
                            NoteDocumentExporter.writeToStream(note, format, out)
                        } != null
                    }.getOrDefault(false)
                }
                val msg = if (ok) {
                    "Nota salva (.${format.extension})!"
                } else {
                    "Não foi possível salvar o arquivo."
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val widgetId = pendingWidgetId
        val provider = pendingWidgetProvider
        if (result.resultCode == RESULT_OK &&
            widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
            provider != null
        ) {
            configureOrFinishWidget(widgetId, provider)
        } else {
            cancelPendingWidget()
        }
    }

    private val requestDefaultHomeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        permissionRefreshTick++
        if (SystemActions.isDefaultHomeLauncher(this)) {
            Toast.makeText(this, "Fox Launcher definido como padrão!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableHighRefreshRate()

        appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        appWidgetHost = AppWidgetHost(applicationContext, APPWIDGET_HOST_ID)
        WallpaperHelper.cleanupLegacyFiles(this)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val dragController = rememberLauncherDragController()
            val coroutineScope = rememberCoroutineScope()

            val hasLeftPage = uiState.settings.leftPageMode != LeftPageMode.OFF
            val mainPagerIndex = if (hasLeftPage) 1 else 0
            val totalPagerPages = uiState.layout.pageCount.coerceAtLeast(1) + if (hasLeftPage) 1 else 0

            val homePagerState = rememberPagerState(
                initialPage = mainPagerIndex,
                pageCount = { totalPagerPages },
            )

            // Mantém a tela inicial centralizada quando o usuário ativa/desativa a página à esquerda
            var prevHasLeftPage by remember { mutableStateOf(hasLeftPage) }
            LaunchedEffect(hasLeftPage) {
                if (prevHasLeftPage != hasLeftPage) {
                    prevHasLeftPage = hasLeftPage
                    homePagerState.scrollToPage(mainPagerIndex)
                }
            }

            var isDrawerOpen by remember { mutableStateOf(false) }
            var isSettingsOpen by remember { mutableStateOf(false) }
            var isWallpaperStudioOpen by remember { mutableStateOf(false) }
            var openFolderTarget by remember { mutableStateOf<OpenFolderTarget?>(null) }
            var selectedAppAction by remember { mutableStateOf<SelectedAppAction?>(null) }
            var showHomeQuickMenu by remember { mutableStateOf(false) }
            var showWidgetPicker by remember { mutableStateOf(false) }
            var widgetPickerStackId by remember { mutableStateOf<String?>(null) }
            var editingWidgetStackId by remember { mutableStateOf<String?>(null) }
            var widgetEditInteractionTick by remember { mutableIntStateOf(0) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            var pendingScrollToPage by remember { mutableStateOf<Int?>(null) }

            val isNotificationAccessGranted = remember(permissionRefreshTick) {
                FoxNotificationListenerService.isPermissionGranted(this)
            }
            val isDefaultLauncher = remember(permissionRefreshTick) {
                SystemActions.isDefaultHomeLauncher(this)
            }
            val supportsWindowBlur = remember { supportsNativeWindowBlur() }

            val availableUpdate = (uiState.updateState as? UpdateCheckResult.Available)?.release
            val showDrawerVisibly = isDrawerOpen && !isSettingsOpen && !isWallpaperStudioOpen && !dragController.isDraggingFromDrawer
            val hasOverlay = showDrawerVisibly || isSettingsOpen || isWallpaperStudioOpen || openFolderTarget != null

            // Fecha automaticamente a edição rápida de widget quando aberta ao segurar (e não pelo menu)
            LaunchedEffect(editingWidgetStackId, widgetEditInteractionTick, dragController.isDragging) {
                val activeId = editingWidgetStackId
                if (activeId != null && activeId != "ALL" && !dragController.isDragging) {
                    delay(3800L)
                    if (editingWidgetStackId == activeId && !dragController.isDragging) {
                        editingWidgetStackId = null
                    }
                }
            }

            // Fecha a edição rápida de widget se o usuário deslizar para outra página sem estar arrastando
            LaunchedEffect(homePagerState.currentPage) {
                if (editingWidgetStackId != null && editingWidgetStackId != "ALL" && !dragController.isDragging) {
                    editingWidgetStackId = null
                }
            }

            // Rola para uma página recém-adicionada assim que o DataStore emitir o novo pageCount
            LaunchedEffect(totalPagerPages, pendingScrollToPage) {
                val target = pendingScrollToPage ?: return@LaunchedEffect
                if (target in 0 until totalPagerPages) {
                    homePagerState.animateScrollToPage(target)
                    pendingScrollToPage = null
                }
            }

            // Garante que o pager nunca fique fora do intervalo se uma página vazia for removida
            LaunchedEffect(totalPagerPages) {
                val maxIdx = (totalPagerPages - 1).coerceAtLeast(0)
                if (homePagerState.currentPage > maxIdx) {
                    homePagerState.scrollToPage(maxIdx)
                }
            }

            // Volta à página principal ao pressionar o botão Home do Android
            LaunchedEffect(homeReturnSignal) {
                if (homeReturnSignal > 0) {
                    dragController.cancel()
                    isDrawerOpen = false
                    isSettingsOpen = false
                    isWallpaperStudioOpen = false
                    openFolderTarget = null
                    selectedAppAction = null
                    showHomeQuickMenu = false
                    showWidgetPicker = false
                    editingWidgetStackId = null
                    if (homePagerState.currentPage != mainPagerIndex) {
                        homePagerState.animateScrollToPage(mainPagerIndex)
                    }
                }
            }

            // Blur nativo acelerado por GPU sobre o papel de parede do sistema (Android 12+)
            LaunchedEffect(hasOverlay, uiState.settings.enableBlur) {
                applyWindowBackgroundBlur(hasOverlay && uiState.settings.enableBlur)
            }

            fun completeDrag() {
                val wasFromDrawer = dragController.isDraggingFromDrawer
                val overRemove = dragController.isOverRemoveZone
                val overDock = dragController.isOverDock
                val hoveredCell = dragController.hoveredCell
                val isFromDock = dragController.payload is DragPayload.FromDockApp
                val showAddSlot = overDock && !isFromDock && uiState.dockApps.size < LauncherPreferences.MAX_DOCK_APPS
                val dockSlotCount = uiState.dockApps.size + if (showAddSlot) 1 else 0
                val hoveredDockSlot = dragController.hoveredDockSlot(dockSlotCount)
                val currentLogicalPage = (homePagerState.currentPage - mainPagerIndex)
                    .let { if (it == -1 && uiState.settings.leftPageMode == LeftPageMode.NOTES) 0 else it }
                val payload = dragController.endDrag()

                if (wasFromDrawer) isDrawerOpen = false
                if (payload == null) return

                when (payload) {
                    is DragPayload.FromDrawer -> when {
                        overDock -> viewModel.placeAppInDockAt(payload.app.componentKey, hoveredDockSlot)
                        hoveredCell != null -> viewModel.dropDrawerAppOnHome(
                            componentKey = payload.app.componentKey,
                            targetPage = currentLogicalPage,
                            targetRow = hoveredCell.first,
                            targetCol = hoveredCell.second,
                        )
                    }

                    is DragPayload.FromHomeApp -> when {
                        overRemove -> viewModel.removeHomeItem(payload.item.id)
                        overDock -> {
                            viewModel.placeAppInDockAt(payload.app.componentKey, hoveredDockSlot)
                            viewModel.removeHomeItem(payload.item.id)
                        }
                        hoveredCell != null -> viewModel.moveHomeItemOrMerge(
                            itemId = payload.item.id,
                            targetPage = currentLogicalPage,
                            targetRow = hoveredCell.first,
                            targetCol = hoveredCell.second,
                        )
                    }

                    is DragPayload.FromHomeFolder -> when {
                        overRemove -> viewModel.deleteHomeFolder(payload.item.id)
                        hoveredCell != null -> viewModel.moveHomeItemOrMerge(
                            itemId = payload.item.id,
                            targetPage = currentLogicalPage,
                            targetRow = hoveredCell.first,
                            targetCol = hoveredCell.second,
                        )
                    }

                    is DragPayload.FromDockApp -> when {
                        overRemove -> viewModel.toggleAppInDock(payload.app)
                        overDock -> viewModel.moveDockAppToSlot(payload.app.componentKey, hoveredDockSlot)
                        hoveredCell != null -> {
                            viewModel.dropDrawerAppOnHome(
                                componentKey = payload.app.componentKey,
                                targetPage = currentLogicalPage,
                                targetRow = hoveredCell.first,
                                targetCol = hoveredCell.second,
                            )
                            viewModel.toggleAppInDock(payload.app)
                        }
                    }

                    is DragPayload.FromHomeWidget -> {
                        when {
                            overRemove -> {
                                payload.stack.widgetIds.forEach { wId ->
                                    removeAppWidgetFromStack(payload.stack.id, wId)
                                }
                            }
                            hoveredCell != null -> {
                                val cols = uiState.settings.gridColumns
                                val rows = uiState.settings.homeRows
                                val spanC = payload.stack.spanCols.coerceIn(1, cols)
                                val spanR = payload.stack.spanRows.coerceIn(1, rows)
                                val targetRow = (hoveredCell.first - spanR / 2).coerceIn(0, (rows - spanR).coerceAtLeast(0))
                                val targetCol = (hoveredCell.second - spanC / 2).coerceIn(0, (cols - spanC).coerceAtLeast(0))
                                viewModel.moveHomeItemOrMerge(
                                    itemId = payload.stack.id,
                                    targetPage = currentLogicalPage,
                                    targetRow = targetRow,
                                    targetCol = targetCol,
                                )
                            }
                        }
                        // Se não foi aberto pelo menu "Editar widgets", fecha automaticamente após mover!
                        if (editingWidgetStackId != "ALL") {
                            editingWidgetStackId = null
                        }
                    }
                }
            }

            BackHandler(enabled = true) {
                when {
                    dragController.isDragging -> {
                        dragController.cancel()
                        isDrawerOpen = false
                    }
                    showUpdateDialog -> showUpdateDialog = false
                    selectedAppAction != null -> selectedAppAction = null
                    showWidgetPicker -> showWidgetPicker = false
                    showHomeQuickMenu -> showHomeQuickMenu = false
                    openFolderTarget != null -> openFolderTarget = null
                    isWallpaperStudioOpen -> isWallpaperStudioOpen = false
                    isSettingsOpen -> isSettingsOpen = false
                    isDrawerOpen -> isDrawerOpen = false
                    editingWidgetStackId != null -> editingWidgetStackId = null
                    homePagerState.currentPage != mainPagerIndex -> {
                        coroutineScope.launch { homePagerState.animateScrollToPage(mainPagerIndex) }
                    }
                }
            }

            FoxLauncherTheme(
                themeMode = uiState.settings.themeMode,
                colorSource = uiState.settings.colorSource,
            ) {
                // Evita blur duplo em GPU (mantém 120Hz estáveis): só usa Modifier.blur se o aparelho não suportar window blur nativo
                val homeBlurModifier = if (hasOverlay && uiState.settings.enableBlur && !supportsWindowBlur) {
                    Modifier.blur(16.dp)
                } else {
                    Modifier
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { sz ->
                            dragController.rootSizePx = Offset(sz.width.toFloat(), sz.height.toFloat())
                        },
                ) {
                    HomeScreen(
                        uiState = uiState,
                        pagerState = homePagerState,
                        dragController = dragController,
                        iconCache = viewModel.iconCache,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        editingWidgetStackId = editingWidgetStackId,
                        hasUpdateAvailable = availableUpdate != null,
                        interactable = !hasOverlay,
                        onOpenDrawer = {
                            editingWidgetStackId = null
                            isDrawerOpen = true
                        },
                        onExpandNotifications = { SystemActions.expandNotificationShade(this@MainActivity) },
                        onOpenHomeMenu = { showHomeQuickMenu = true },
                        onAppClick = { SystemActions.launchApp(this@MainActivity, it) },
                        onHomeAppLongClick = { app ->
                            selectedAppAction = SelectedAppAction(app, ActionSheetOrigin.HOME)
                        },
                        onDockAppLongClick = { app ->
                            selectedAppAction = SelectedAppAction(app, ActionSheetOrigin.DOCK)
                        },
                        onFolderClick = { folder -> openFolderTarget = OpenFolderTarget.HomeFolder(folder.id) },
                        onFolderLongClick = { folder -> openFolderTarget = OpenFolderTarget.HomeFolder(folder.id) },
                        onAddPage = { viewModel.addHomePage() },
                        onAddWidgetToStack = { stackId ->
                            widgetPickerStackId = stackId
                            showWidgetPicker = true
                        },
                        onEnterWidgetEditMode = { stackId ->
                            editingWidgetStackId = stackId
                            widgetEditInteractionTick++
                        },
                        onWidgetEditInteraction = { widgetEditInteractionTick++ },
                        onResizeWidgetStackEdge = viewModel::resizeWidgetStackEdge,
                        onRemoveWidgetFromStack = ::removeAppWidgetFromStack,
                        onExitWidgetEditMode = { editingWidgetStackId = null },
                        onUpdateBadgeClick = { showUpdateDialog = true },
                        onHomeDragEnd = ::completeDrag,
                        onCreateNote = viewModel::createNote,
                        onUpdateNote = viewModel::updateNote,
                        onToggleNotePin = viewModel::toggleNotePin,
                        onDeleteNote = viewModel::deleteNote,
                        onCreateTaskList = viewModel::createTaskList,
                        onRenameTaskList = viewModel::renameTaskList,
                        onToggleTaskListPin = viewModel::toggleTaskListPin,
                        onDeleteTaskList = viewModel::deleteTaskList,
                        onAddTaskToList = viewModel::addTaskToList,
                        onToggleTaskInList = viewModel::toggleTaskInList,
                        onDeleteTaskInList = viewModel::deleteTaskInList,
                        onClearCompletedTasksInList = viewModel::clearCompletedTasksInList,
                        onExportNote = ::startNoteExport,
                        onPrintNote = ::startNotePrint,
                        modifier = homeBlurModifier,
                    )

                    AnimatedVisibility(
                        visible = isDrawerOpen && !isSettingsOpen && !isWallpaperStudioOpen,
                        enter = slideInVertically(animationSpec = tween(160), initialOffsetY = { it / 5 }) +
                            fadeIn(animationSpec = tween(150)),
                        exit = slideOutVertically(animationSpec = tween(140), targetOffsetY = { it / 5 }) +
                            fadeOut(animationSpec = tween(130)),
                    ) {
                        AppDrawerSheet(
                            entries = uiState.drawerEntries,
                            allVisibleApps = uiState.visibleDrawerApps,
                            settings = uiState.settings,
                            iconCache = viewModel.iconCache,
                            iconPackVersion = uiState.iconPackVersion,
                            badgeCounts = uiState.badgeCounts,
                            hasUpdateAvailable = availableUpdate != null,
                            isDraggingToHome = dragController.isDraggingFromDrawer,
                            onAppClick = { app ->
                                isDrawerOpen = false
                                SystemActions.launchApp(this@MainActivity, app)
                            },
                            onAppLongClick = { app ->
                                selectedAppAction = SelectedAppAction(app, ActionSheetOrigin.DRAWER)
                            },
                            onFolderClick = { folder ->
                                openFolderTarget = OpenFolderTarget.DrawerFolderTarget(folder.id)
                            },
                            onFolderLongClick = { folder ->
                                openFolderTarget = OpenFolderTarget.DrawerFolderTarget(folder.id)
                            },
                            onStartDragAppToHome = { app, rootPos ->
                                dragController.startDrag(DragPayload.FromDrawer(app), rootPos)
                            },
                            onDragMoveToHome = dragController::updatePointer,
                            onDragEndToHome = ::completeDrag,
                            onDragCancelToHome = dragController::cancel,
                            onSortModeSelect = viewModel::setDrawerSortMode,
                            onCreateDrawerFolder = { name -> viewModel.createDrawerFolder(name) },
                            onSettingsClick = { isSettingsOpen = true },
                            onDismiss = { isDrawerOpen = false },
                        )
                    }

                    val activeFolderTarget = openFolderTarget
                    AnimatedVisibility(
                        visible = activeFolderTarget != null && !isSettingsOpen && !isWallpaperStudioOpen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        when (activeFolderTarget) {
                            is OpenFolderTarget.HomeFolder -> {
                                val folder = uiState.homeFolders.firstOrNull { it.id == activeFolderTarget.folderId }
                                if (folder != null) {
                                    val folderApps = remember(folder.appKeys, uiState.appsByKey) {
                                        folder.appKeys.mapNotNull { uiState.appsByKey[it] }
                                    }
                                    FolderDialog(
                                        folderId = folder.id,
                                        folderName = folder.name,
                                        folderApps = folderApps,
                                        allInstalledApps = uiState.installedApps,
                                        iconCache = viewModel.iconCache,
                                        iconPackVersion = uiState.iconPackVersion,
                                        badgeCounts = uiState.badgeCounts,
                                        badgeStyle = uiState.settings.badgeStyle,
                                        onDismiss = { openFolderTarget = null },
                                        onAppClick = { SystemActions.launchApp(this@MainActivity, it) },
                                        onRemoveAppFromFolder = { viewModel.removeAppFromHomeFolder(folder.id, it) },
                                        onAddAppToFolder = { viewModel.addAppToHomeFolder(folder.id, it) },
                                        onRenameFolder = { viewModel.renameHomeFolder(folder.id, it) },
                                        onDeleteFolder = {
                                            viewModel.deleteHomeFolder(folder.id)
                                            openFolderTarget = null
                                        },
                                    )
                                }
                            }

                            is OpenFolderTarget.DrawerFolderTarget -> {
                                val folder = uiState.layout.drawerFolders.firstOrNull {
                                    it.id == activeFolderTarget.folderId
                                }
                                if (folder != null) {
                                    val folderApps = remember(folder.appKeys, uiState.appsByKey) {
                                        folder.appKeys.mapNotNull { uiState.appsByKey[it] }
                                    }
                                    FolderDialog(
                                        folderId = folder.id,
                                        folderName = folder.name,
                                        folderApps = folderApps,
                                        allInstalledApps = uiState.installedApps,
                                        iconCache = viewModel.iconCache,
                                        iconPackVersion = uiState.iconPackVersion,
                                        badgeCounts = uiState.badgeCounts,
                                        badgeStyle = uiState.settings.badgeStyle,
                                        onDismiss = { openFolderTarget = null },
                                        onAppClick = {
                                            isDrawerOpen = false
                                            SystemActions.launchApp(this@MainActivity, it)
                                        },
                                        onRemoveAppFromFolder = { viewModel.removeAppFromDrawerFolder(folder.id, it) },
                                        onAddAppToFolder = { viewModel.addAppToDrawerFolder(folder.id, it) },
                                        onRenameFolder = { viewModel.renameDrawerFolder(folder.id, it) },
                                        onDeleteFolder = {
                                            viewModel.deleteDrawerFolder(folder.id)
                                            openFolderTarget = null
                                        },
                                    )
                                }
                            }

                            null -> Unit
                        }
                    }

                    AnimatedVisibility(
                        visible = isSettingsOpen && !isWallpaperStudioOpen,
                        enter = slideInVertically(animationSpec = tween(160), initialOffsetY = { it / 6 }) +
                            fadeIn(animationSpec = tween(150)),
                        exit = slideOutVertically(animationSpec = tween(140), targetOffsetY = { it / 6 }) +
                            fadeOut(animationSpec = tween(130)),
                    ) {
                        SettingsSheet(
                            settings = uiState.settings,
                            hiddenApps = uiState.hiddenApps,
                            installedIconPacks = uiState.installedIconPacks,
                            iconPackVersion = uiState.iconPackVersion,
                            updateState = uiState.updateState,
                            iconCache = viewModel.iconCache,
                            isNotificationAccessGranted = isNotificationAccessGranted,
                            isDefaultLauncher = isDefaultLauncher,
                            onDrawerModeChange = viewModel::setDrawerMode,
                            onSearchBarPositionChange = viewModel::setSearchBarPosition,
                            onDrawerSortModeChange = viewModel::setDrawerSortMode,
                            onShowAlphabetIndexChange = viewModel::setShowAlphabetIndex,
                            onThemeModeChange = viewModel::setThemeMode,
                            onColorSourceChange = viewModel::setColorSource,
                            onIconScalePercentChange = viewModel::setIconScalePercent,
                            onIconPackChange = viewModel::setIconPackPackage,
                            onBadgeStyleChange = viewModel::setBadgeStyle,
                            onGridColumnsChange = viewModel::setGridColumns,
                            onHomeRowsChange = viewModel::setHomeRows,
                            onDrawerRowsChange = viewModel::setDrawerRows,
                            onEnableBlurChange = viewModel::setEnableBlur,
                            onShowHomeLabelsChange = viewModel::setShowAppLabelsOnHome,
                            onLeftPageModeChange = viewModel::setLeftPageMode,
                            onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                            onUnhideApp = { viewModel.setAppHidden(it, hidden = false) },
                            onCheckUpdatesNow = { viewModel.checkForUpdates(silent = false) },
                            onDownloadUpdate = { SystemActions.openUrl(this@MainActivity, it) },
                            onOpenWidgetPicker = {
                                widgetPickerStackId = null
                                showWidgetPicker = true
                            },
                            onToggleWidgetEditMode = { editingWidgetStackId = "ALL" },
                            onAddHomePage = {
                                val nextPagerIdx = totalPagerPages
                                    .coerceAtMost(LauncherPreferences.MAX_HOME_PAGES - 1 + mainPagerIndex)
                                viewModel.addHomePage()
                                pendingScrollToPage = nextPagerIdx
                            },
                            onOpenNotificationAccessSettings = {
                                SystemActions.openNotificationAccessSettings(this@MainActivity)
                            },
                            onOpenDefaultLauncherSettings = ::promptSetDefaultLauncher,
                            onOpenWallpaperPicker = {
                                isSettingsOpen = false
                                isWallpaperStudioOpen = true
                            },
                            onOpenGitHubRepo = {
                                SystemActions.openUrl(
                                    this@MainActivity,
                                    "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                                )
                            },
                            onClose = { isSettingsOpen = false },
                        )
                    }

                    AnimatedVisibility(
                        visible = isWallpaperStudioOpen,
                        enter = slideInVertically(initialOffsetY = { it / 5 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 5 }) + fadeOut(),
                    ) {
                        WallpaperStudioSheet(
                            lockImageUri = lockWallpaperUri,
                            homeImageUri = homeWallpaperUri,
                            lockCrop = lockWallpaperCrop,
                            homeCrop = homeWallpaperCrop,
                            savedPreviewTick = savedWallpaperPreviewTick,
                            isBusy = isWallpaperBusy,
                            onPickImageFor = ::launchImageWallpaperPicker,
                            onUpdateCrop = { target, crop ->
                                when (target) {
                                    WallpaperTarget.LOCK -> lockWallpaperCrop = crop
                                    WallpaperTarget.HOME -> homeWallpaperCrop = crop
                                }
                            },
                            onCopyImageToOther = { from ->
                                when (from) {
                                    WallpaperTarget.LOCK -> {
                                        homeWallpaperUri = lockWallpaperUri
                                        homeWallpaperCrop = lockWallpaperCrop
                                    }
                                    WallpaperTarget.HOME -> {
                                        lockWallpaperUri = homeWallpaperUri
                                        lockWallpaperCrop = homeWallpaperCrop
                                    }
                                }
                            },
                            onClearSelection = { target ->
                                when (target) {
                                    WallpaperTarget.LOCK -> {
                                        lockWallpaperUri = null
                                        lockWallpaperCrop = WallpaperCropSpec()
                                    }
                                    WallpaperTarget.HOME -> {
                                        homeWallpaperUri = null
                                        homeWallpaperCrop = WallpaperCropSpec()
                                    }
                                }
                            },
                            onSaveChanges = {
                                val lockUri = lockWallpaperUri
                                val homeUri = homeWallpaperUri
                                val lockSpec = lockWallpaperCrop
                                val homeSpec = homeWallpaperCrop
                                if (lockUri == null && homeUri == null) return@WallpaperStudioSheet
                                lifecycleScope.launch {
                                    isWallpaperBusy = true
                                    var lockOk = true
                                    var homeOk = true
                                    if (lockUri != null) {
                                        lockOk = WallpaperHelper.applyWallpaper(
                                            this@MainActivity,
                                            lockUri,
                                            WallpaperTarget.LOCK,
                                            lockSpec,
                                        )
                                    }
                                    if (homeUri != null) {
                                        homeOk = WallpaperHelper.applyWallpaper(
                                            this@MainActivity,
                                            homeUri,
                                            WallpaperTarget.HOME,
                                            homeSpec,
                                        )
                                    }
                                    isWallpaperBusy = false
                                    savedWallpaperPreviewTick++
                                    if (lockOk && homeOk) {
                                        lockWallpaperUri = null
                                        homeWallpaperUri = null
                                        lockWallpaperCrop = WallpaperCropSpec()
                                        homeWallpaperCrop = WallpaperCropSpec()
                                        val msg = when {
                                            lockUri != null && homeUri != null -> "Bloqueio e Tela Inicial atualizados!"
                                            lockUri != null -> "Tela de Bloqueio atualizada!"
                                            else -> "Tela Inicial atualizada!"
                                        }
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Não foi possível aplicar uma das imagens.",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            },
                            onOpenSystemPickerFallback = {
                                SystemActions.openWallpaperPicker(this@MainActivity)
                            },
                            onClose = { isWallpaperStudioOpen = false },
                        )
                    }

                    selectedAppAction?.let { selection ->
                        val app = selection.app
                        val currentLogicalPage = (homePagerState.currentPage - mainPagerIndex)
                            .let { if (it == -1 && uiState.settings.leftPageMode == LeftPageMode.NOTES) 0 else it }
                        val isInHome = uiState.layout.homeItems.any {
                            it is PlacedApp && it.componentKey == app.componentKey
                        }
                        AppActionSheet(
                            app = app,
                            origin = selection.origin,
                            iconCache = viewModel.iconCache,
                            shortcutsHelper = viewModel.shortcutsHelper,
                            iconPackVersion = uiState.iconPackVersion,
                            isInHome = isInHome,
                            isInDock = uiState.layout.dockKeys.contains(app.componentKey),
                            isHidden = uiState.layout.hiddenKeys.contains(app.componentKey),
                            isCustomDrawerOrder = uiState.settings.drawerSortMode == DrawerSortMode.CUSTOM,
                            homeFolders = uiState.homeFolders,
                            drawerFolders = uiState.layout.drawerFolders,
                            onDismiss = { selectedAppAction = null },
                            onLaunchShortcut = { shortcut ->
                                isDrawerOpen = false
                                viewModel.shortcutsHelper.launchShortcut(shortcut.shortcutInfo)
                            },
                            onToggleHome = { viewModel.toggleAppOnHome(app, currentLogicalPage) },
                            onToggleDock = { viewModel.toggleAppInDock(app) },
                            onAddToHomeFolder = { viewModel.addAppToHomeFolder(it, app) },
                            onCreateHomeFolderWithApp = { viewModel.createHomeFolder(it, app, currentLogicalPage) },
                            onAddToDrawerFolder = { viewModel.addAppToDrawerFolder(it, app) },
                            onCreateDrawerFolderWithApp = { viewModel.createDrawerFolder(it, app) },
                            onMoveInDrawerOrder = { viewModel.moveDrawerEntry("app:${app.componentKey}", it) },
                            onToggleHidden = {
                                viewModel.setAppHidden(app, !uiState.layout.hiddenKeys.contains(app.componentKey))
                            },
                            onAppInfo = { SystemActions.openAppInfo(this@MainActivity, app.packageName) },
                            onUninstall = { SystemActions.requestUninstall(this@MainActivity, app.packageName) },
                        )
                    }

                    if (showHomeQuickMenu) {
                        val currentLogicalPage = homePagerState.currentPage - mainPagerIndex
                        val currentPageIsEmpty = currentLogicalPage >= 0 &&
                            uiState.layout.pageCount > 1 &&
                            uiState.layout.homeItems.none { it.page == currentLogicalPage }
                        HomeQuickMenuSheet(
                            hasWidgets = uiState.hasWidgets,
                            canRemoveCurrentPage = currentPageIsEmpty,
                            isDefaultLauncher = isDefaultLauncher,
                            onSetDefaultLauncher = {
                                showHomeQuickMenu = false
                                promptSetDefaultLauncher()
                            },
                            onAddWidget = {
                                showHomeQuickMenu = false
                                widgetPickerStackId = null
                                showWidgetPicker = true
                            },
                            onEditWidgets = {
                                showHomeQuickMenu = false
                                editingWidgetStackId = "ALL"
                            },
                            onAddPage = {
                                showHomeQuickMenu = false
                                val nextPagerIdx = totalPagerPages
                                    .coerceAtMost(LauncherPreferences.MAX_HOME_PAGES - 1 + mainPagerIndex)
                                viewModel.addHomePage()
                                pendingScrollToPage = nextPagerIdx
                            },
                            onRemoveCurrentPage = {
                                showHomeQuickMenu = false
                                viewModel.removeEmptyPage(currentLogicalPage)
                            },
                            onWallpaper = {
                                showHomeQuickMenu = false
                                isWallpaperStudioOpen = true
                            },
                            onSettings = {
                                showHomeQuickMenu = false
                                isSettingsOpen = true
                            },
                            onDismiss = { showHomeQuickMenu = false },
                        )
                    }

                    if (showWidgetPicker) {
                        val widgetTargetLogicalPage = (homePagerState.currentPage - mainPagerIndex)
                            .let { if (it == -1 && uiState.settings.leftPageMode == LeftPageMode.NOTES) 0 else it }
                        WidgetPickerSheet(
                            appWidgetManager = appWidgetManager,
                            onSelectProvider = { provider ->
                                startWidgetBinding(
                                    provider = provider,
                                    targetPage = widgetTargetLogicalPage,
                                    targetStackId = widgetPickerStackId,
                                )
                            },
                            onDismiss = {
                                showWidgetPicker = false
                                widgetPickerStackId = null
                            },
                        )
                    }

                    if (showUpdateDialog && availableUpdate != null) {
                        UpdateBannerDialog(
                            release = availableUpdate,
                            onDownloadClick = { SystemActions.openUrl(this@MainActivity, it) },
                            onDismiss = { showUpdateDialog = false },
                        )
                    }

                    DragPreviewOverlay(
                        dragController = dragController,
                        iconCache = viewModel.iconCache,
                        iconPackVersion = uiState.iconPackVersion,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        enableHighRefreshRate()
        permissionRefreshTick++
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homeReturnSignal++
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.onTrimMemory(level)
    }

    @Deprecated("Necessário para retorno de startAppWidgetConfigureActivityForResult do AppWidgetHost")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val widgetId = pendingWidgetId
            val provider = pendingWidgetProvider
            if (resultCode == RESULT_OK &&
                widgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                provider != null
            ) {
                finalizeWidget(widgetId, provider)
            } else {
                cancelPendingWidget()
            }
        }
    }

    private fun launchImageWallpaperPicker(target: WallpaperTarget) {
        pendingWallpaperPickTarget = target
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        runCatching { pickWallpaperImageLauncher.launch(intent) }.onFailure {
            Toast.makeText(this, "Nenhum seletor de imagens disponível.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startNoteExport(note: QuickNote, format: NoteExportFormat) {
        pendingExportNote = note
        pendingExportFormat = format
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = format.mimeType
            putExtra(Intent.EXTRA_TITLE, NoteDocumentExporter.suggestedFileName(note, format))
        }
        runCatching { createDocumentLauncher.launch(intent) }.onFailure {
            pendingExportNote = null
            pendingExportFormat = null
            Toast.makeText(this, "Nenhum seletor de arquivos disponível.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startNotePrint(note: QuickNote) {
        if (!NoteDocumentExporter.printNote(this, note)) {
            Toast.makeText(this, "Serviço de impressão indisponível.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun promptSetDefaultLauncher() {
        val roleIntent = SystemActions.createRequestDefaultHomeIntent(this)
        if (roleIntent != null) {
            runCatching { requestDefaultHomeLauncher.launch(roleIntent) }
                .onFailure { SystemActions.openHomeSettings(this) }
        } else {
            SystemActions.openHomeSettings(this)
        }
    }

    private fun startWidgetBinding(
        provider: AppWidgetProviderInfo,
        targetPage: Int,
        targetStackId: String?,
    ) {
        val widgetId = appWidgetHost.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingWidgetProvider = provider
        pendingWidgetTargetPage = targetPage
        pendingWidgetTargetStackId = targetStackId

        val allowed = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, provider.provider)
        }.getOrDefault(false)

        if (allowed) {
            configureOrFinishWidget(widgetId, provider)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            }
            runCatching { bindWidgetLauncher.launch(bindIntent) }.onFailure {
                cancelPendingWidget()
                Toast.makeText(this, "Não foi possível vincular este widget.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configureOrFinishWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        if (provider.configure != null) {
            runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this, widgetId, 0, REQUEST_CONFIGURE_WIDGET, null,
                )
            }.onFailure { finalizeWidget(widgetId, provider) }
        } else {
            finalizeWidget(widgetId, provider)
        }
    }

    private fun finalizeWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        val stackId = pendingWidgetTargetStackId
        if (stackId != null) {
            viewModel.addWidgetToStack(stackId, widgetId)
        } else {
            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            val cols = provider.targetCellWidth.takeIf { it > 0 }
                ?: (((provider.minWidth / density).toInt() + 30) / 70).coerceIn(2, 4)
            val rows = provider.targetCellHeight.takeIf { it > 0 }
                ?: (((provider.minHeight / density).toInt() + 30) / 85).coerceIn(1, 3)
            viewModel.addWidgetStack(
                appWidgetId = widgetId,
                spanCols = cols.coerceIn(1, 4),
                spanRows = rows.coerceIn(1, 4),
                preferredPage = pendingWidgetTargetPage,
            )
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetProvider = null
        pendingWidgetTargetStackId = null
    }

    private fun cancelPendingWidget() {
        if (pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching { appWidgetHost.deleteAppWidgetId(pendingWidgetId) }
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetProvider = null
        pendingWidgetTargetStackId = null
    }

    private fun removeAppWidgetFromStack(stackId: String, appWidgetId: Int) {
        viewModel.removeWidgetFromStack(stackId, appWidgetId)
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }

    private fun enableHighRefreshRate() {
        runCatching {
            val activeDisplay = display ?: return
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: activeDisplay.supportedModes.maxByOrNull { it.refreshRate }
                ?: return

            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != bestMode.modeId || attrs.preferredRefreshRate != bestMode.refreshRate) {
                attrs.preferredDisplayModeId = bestMode.modeId
                attrs.preferredRefreshRate = bestMode.refreshRate
                window.attributes = attrs
            }
        }
    }

    private fun supportsNativeWindowBlur(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
    }

    private fun applyWindowBackgroundBlur(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val canBlur = windowManager.isCrossWindowBlurEnabled
                window.setBackgroundBlurRadius(if (enabled && canBlur) 40 else 0)
            }
        }
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
        private const val REQUEST_CONFIGURE_WIDGET = 2048
    }
}
