package com.fbarcellos.foxlauncher

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.service.FoxAccessibilityService
import com.fbarcellos.foxlauncher.service.FoxNotificationListenerService
import com.fbarcellos.foxlauncher.ui.components.ActionSheetOrigin
import com.fbarcellos.foxlauncher.ui.components.AppActionSheet
import com.fbarcellos.foxlauncher.ui.components.DragPayload
import com.fbarcellos.foxlauncher.ui.components.FolderDialog
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import com.fbarcellos.foxlauncher.ui.components.SquircleAppIcon
import com.fbarcellos.foxlauncher.ui.components.UpdateBannerDialog
import com.fbarcellos.foxlauncher.ui.components.WidgetPickerSheet
import com.fbarcellos.foxlauncher.ui.components.rememberLauncherDragController
import com.fbarcellos.foxlauncher.ui.drawer.AppDrawerSheet
import com.fbarcellos.foxlauncher.ui.home.HomeScreen
import com.fbarcellos.foxlauncher.ui.home.LauncherViewModel
import com.fbarcellos.foxlauncher.ui.settings.SettingsSheet
import com.fbarcellos.foxlauncher.ui.theme.FoxLauncherTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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

    private var homeReturnSignal by mutableIntStateOf(0)
    private var permissionRefreshTick by mutableIntStateOf(0)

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        appWidgetHost = AppWidgetHost(applicationContext, APPWIDGET_HOST_ID)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val dragController = rememberLauncherDragController()
            val coroutineScope = rememberCoroutineScope()

            val homePagerState = rememberPagerState(
                pageCount = { uiState.layout.pageCount.coerceAtLeast(1) },
            )

            var isDrawerOpen by remember { mutableStateOf(false) }
            var isSettingsOpen by remember { mutableStateOf(false) }
            var openFolderTarget by remember { mutableStateOf<OpenFolderTarget?>(null) }
            var selectedAppAction by remember { mutableStateOf<SelectedAppAction?>(null) }
            var showHomeQuickMenu by remember { mutableStateOf(false) }
            var showWidgetPicker by remember { mutableStateOf(false) }
            var widgetPickerStackId by remember { mutableStateOf<String?>(null) }
            var widgetEditMode by remember { mutableStateOf(false) }
            var showUpdateDialog by remember { mutableStateOf(false) }

            val isNotificationAccessGranted = remember(permissionRefreshTick) {
                FoxNotificationListenerService.isPermissionGranted(this)
            }
            val isAccessibilityLockEnabled = remember(permissionRefreshTick) {
                FoxAccessibilityService.isEnabled(this)
            }

            val availableUpdate = (uiState.updateState as? UpdateCheckResult.Available)?.release
            val showDrawerVisibly = isDrawerOpen && !isSettingsOpen && !dragController.isDraggingFromDrawer
            val hasOverlay = showDrawerVisibly || isSettingsOpen || openFolderTarget != null

            // Volta à Home página 0 ao pressionar o botão Home do Android
            LaunchedEffect(homeReturnSignal) {
                if (homeReturnSignal > 0) {
                    dragController.cancel()
                    isDrawerOpen = false
                    isSettingsOpen = false
                    openFolderTarget = null
                    selectedAppAction = null
                    showHomeQuickMenu = false
                    showWidgetPicker = false
                    widgetEditMode = false
                    if (homePagerState.currentPage != 0) {
                        homePagerState.animateScrollToPage(0)
                    }
                }
            }

            // Blur nativo acelerado por GPU sobre o papel de parede do sistema (Android 12+)
            LaunchedEffect(hasOverlay, uiState.settings.enableBlur) {
                applyWindowBackgroundBlur(hasOverlay && uiState.settings.enableBlur)
            }

            // Função centralizada de finalização de Drag-and-Drop (tanto da Home quanto da Gaveta -> Home)
            fun completeDrag() {
                val wasFromDrawer = dragController.isDraggingFromDrawer
                val overRemove = dragController.isOverRemoveZone
                val overDock = dragController.isOverDock
                val hoveredCell = dragController.hoveredCell
                val isFromDock = dragController.payload is DragPayload.FromDockApp
                val showAddSlot = overDock && !isFromDock && uiState.dockApps.size < LauncherPreferences.MAX_DOCK_APPS
                val dockSlotCount = uiState.dockApps.size + if (showAddSlot) 1 else 0
                val hoveredDockSlot = dragController.hoveredDockSlot(dockSlotCount)
                val currentPage = homePagerState.currentPage
                val payload = dragController.endDrag()

                if (wasFromDrawer) {
                    isDrawerOpen = false
                }
                if (payload == null) return

                when (payload) {
                    is DragPayload.FromDrawer -> {
                        when {
                            overDock -> viewModel.placeAppInDockAt(payload.app.componentKey, hoveredDockSlot)
                            hoveredCell != null -> viewModel.dropDrawerAppOnHome(
                                componentKey = payload.app.componentKey,
                                targetPage = currentPage,
                                targetRow = hoveredCell.first,
                                targetCol = hoveredCell.second,
                            )
                            else -> viewModel.toggleAppOnHome(payload.app, currentPage)
                        }
                    }

                    is DragPayload.FromHomeApp -> {
                        when {
                            overRemove -> viewModel.removeHomeItem(payload.item.id)
                            overDock -> {
                                viewModel.placeAppInDockAt(payload.app.componentKey, hoveredDockSlot)
                                viewModel.removeHomeItem(payload.item.id)
                            }
                            hoveredCell != null -> viewModel.moveHomeItemOrMerge(
                                itemId = payload.item.id,
                                targetPage = currentPage,
                                targetRow = hoveredCell.first,
                                targetCol = hoveredCell.second,
                            )
                        }
                    }

                    is DragPayload.FromHomeFolder -> {
                        when {
                            overRemove -> viewModel.deleteHomeFolder(payload.item.id)
                            hoveredCell != null -> viewModel.moveHomeItemOrMerge(
                                itemId = payload.item.id,
                                targetPage = currentPage,
                                targetRow = hoveredCell.first,
                                targetCol = hoveredCell.second,
                            )
                        }
                    }

                    is DragPayload.FromDockApp -> {
                        when {
                            overRemove -> viewModel.toggleAppInDock(payload.app)
                            overDock -> viewModel.moveDockAppToSlot(payload.app.componentKey, hoveredDockSlot)
                            hoveredCell != null -> {
                                viewModel.dropDrawerAppOnHome(
                                    componentKey = payload.app.componentKey,
                                    targetPage = currentPage,
                                    targetRow = hoveredCell.first,
                                    targetCol = hoveredCell.second,
                                )
                                viewModel.toggleAppInDock(payload.app)
                            }
                        }
                    }
                }
            }

            // Bloqueia o botão Voltar na Home e fecha overlays em ordem natural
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
                    isSettingsOpen -> isSettingsOpen = false
                    isDrawerOpen -> isDrawerOpen = false
                    widgetEditMode -> widgetEditMode = false
                    homePagerState.currentPage != 0 -> {
                        coroutineScope.launch { homePagerState.animateScrollToPage(0) }
                    }
                    else -> {
                        // Na Página Principal da Home: ignora o Voltar
                    }
                }
            }

            FoxLauncherTheme(
                themeMode = uiState.settings.themeMode,
                colorSource = uiState.settings.colorSource,
            ) {
                val homeBlurModifier = if (hasOverlay && uiState.settings.enableBlur) {
                    Modifier.blur(18.dp)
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
                        widgetEditMode = widgetEditMode,
                        hasUpdateAvailable = availableUpdate != null,
                        onOpenDrawer = {
                            widgetEditMode = false
                            isDrawerOpen = true
                        },
                        onExpandNotifications = { expandNotificationShade() },
                        onDoubleTapEmptySpace = {
                            if (uiState.settings.doubleTapToLock) {
                                handleDoubleTapLock()
                            }
                        },
                        onOpenHomeMenu = { showHomeQuickMenu = true },
                        onOpenClock = { openClockApp() },
                        onAppClick = { launchApp(it) },
                        onHomeAppLongClick = { app ->
                            selectedAppAction = SelectedAppAction(app, ActionSheetOrigin.HOME)
                        },
                        onDockAppLongClick = { app ->
                            selectedAppAction = SelectedAppAction(app, ActionSheetOrigin.DOCK)
                        },
                        onFolderClick = { folder ->
                            openFolderTarget = OpenFolderTarget.HomeFolder(folder.id)
                        },
                        onFolderLongClick = { folder ->
                            openFolderTarget = OpenFolderTarget.HomeFolder(folder.id)
                        },
                        onAddPage = { viewModel.addHomePage() },
                        onAddWidgetToStack = { stackId ->
                            widgetPickerStackId = stackId
                            showWidgetPicker = true
                        },
                        onResizeWidgetStack = { stackId, dCols, dRows ->
                            viewModel.resizeWidgetStack(stackId, dCols, dRows)
                        },
                        onMoveWidgetStack = { stackId, dPage, dRow, dCol ->
                            viewModel.moveWidgetStack(stackId, dPage, dRow, dCol)
                        },
                        onRemoveWidgetFromStack = { stackId, widgetId ->
                            removeAppWidgetFromStack(stackId, widgetId)
                        },
                        onExitWidgetEditMode = { widgetEditMode = false },
                        onUpdateBadgeClick = { showUpdateDialog = true },
                        onHomeDragEnd = { completeDrag() },
                        modifier = homeBlurModifier,
                    )

                    // Gaveta de aplicativos (mantida viva com alpha=0f enquanto arrasta app -> Home!)
                    AnimatedVisibility(
                        visible = isDrawerOpen && !isSettingsOpen,
                        enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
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
                                launchApp(app)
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
                            onDragMoveToHome = { pos -> dragController.updatePointer(pos) },
                            onDragEndToHome = { completeDrag() },
                            onDragCancelToHome = { dragController.cancel() },
                            onSortModeSelect = { mode -> viewModel.setDrawerSortMode(mode) },
                            onCreateDrawerFolder = { name -> viewModel.createDrawerFolder(name) },
                            onSettingsClick = { isSettingsOpen = true },
                            onDismiss = { isDrawerOpen = false },
                        )
                    }

                    // Pasta centralizada estilo One UI (funciona para Home e para Gaveta!)
                    val activeFolderTarget = openFolderTarget
                    AnimatedVisibility(
                        visible = activeFolderTarget != null && !isSettingsOpen,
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
                                        onAppClick = { launchApp(it) },
                                        onRemoveAppFromFolder = { app ->
                                            viewModel.removeAppFromHomeFolder(folder.id, app)
                                        },
                                        onAddAppToFolder = { app ->
                                            viewModel.addAppToHomeFolder(folder.id, app)
                                        },
                                        onRenameFolder = { newName ->
                                            viewModel.renameHomeFolder(folder.id, newName)
                                        },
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
                                            launchApp(it)
                                        },
                                        onRemoveAppFromFolder = { app ->
                                            viewModel.removeAppFromDrawerFolder(folder.id, app)
                                        },
                                        onAddAppToFolder = { app ->
                                            viewModel.addAppToDrawerFolder(folder.id, app)
                                        },
                                        onRenameFolder = { newName ->
                                            viewModel.renameDrawerFolder(folder.id, newName)
                                        },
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

                    // Configurações completas do Fox Launcher
                    AnimatedVisibility(
                        visible = isSettingsOpen,
                        enter = slideInVertically(initialOffsetY = { it / 5 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 5 }) + fadeOut(),
                    ) {
                        SettingsSheet(
                            settings = uiState.settings,
                            hiddenApps = uiState.hiddenApps,
                            installedIconPacks = uiState.installedIconPacks,
                            iconPackVersion = uiState.iconPackVersion,
                            updateState = uiState.updateState,
                            iconCache = viewModel.iconCache,
                            isNotificationAccessGranted = isNotificationAccessGranted,
                            isAccessibilityLockEnabled = isAccessibilityLockEnabled,
                            onDrawerModeChange = viewModel::setDrawerMode,
                            onSearchBarPositionChange = viewModel::setSearchBarPosition,
                            onDrawerSortModeChange = viewModel::setDrawerSortMode,
                            onShowAlphabetIndexChange = viewModel::setShowAlphabetIndex,
                            onThemeModeChange = viewModel::setThemeMode,
                            onColorSourceChange = viewModel::setColorSource,
                            onThemedHomeIconsChange = viewModel::setThemedHomeIcons,
                            onIconPackChange = viewModel::setIconPackPackage,
                            onBadgeStyleChange = viewModel::setBadgeStyle,
                            onDoubleTapToLockChange = viewModel::setDoubleTapToLock,
                            onGridColumnsChange = viewModel::setGridColumns,
                            onHomeRowsChange = viewModel::setHomeRows,
                            onDrawerRowsChange = viewModel::setDrawerRows,
                            onShowClockChange = viewModel::setShowClock,
                            onEnableBlurChange = viewModel::setEnableBlur,
                            onShowHomeLabelsChange = viewModel::setShowAppLabelsOnHome,
                            onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                            onUnhideApp = { viewModel.setAppHidden(it, hidden = false) },
                            onCheckUpdatesNow = { viewModel.checkForUpdates(silent = false) },
                            onDownloadUpdate = { openUrl(it) },
                            onOpenWidgetPicker = {
                                widgetPickerStackId = null
                                showWidgetPicker = true
                            },
                            onToggleWidgetEditMode = { widgetEditMode = true },
                            onAddHomePage = {
                                viewModel.addHomePage()
                                coroutineScope.launch {
                                    homePagerState.animateScrollToPage(uiState.layout.pageCount)
                                }
                            },
                            onOpenNotificationAccessSettings = { openNotificationAccessSettings() },
                            onOpenAccessibilitySettings = { openAccessibilitySettings() },
                            onOpenDefaultLauncherSettings = { openDefaultLauncherSettings() },
                            onOpenWallpaperPicker = { openWallpaperPicker() },
                            onOpenGitHubRepo = {
                                openUrl("https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}")
                            },
                            onClose = { isSettingsOpen = false },
                        )
                    }

                    // Menu contextual ao segurar qualquer ícone (inclui App Shortcuts nativos!)
                    selectedAppAction?.let { selection ->
                        val app = selection.app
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
                            onToggleHome = {
                                viewModel.toggleAppOnHome(app, homePagerState.currentPage)
                            },
                            onToggleDock = { viewModel.toggleAppInDock(app) },
                            onAddToHomeFolder = { folderId ->
                                viewModel.addAppToHomeFolder(folderId, app)
                            },
                            onCreateHomeFolderWithApp = { name ->
                                viewModel.createHomeFolder(name, app, homePagerState.currentPage)
                            },
                            onAddToDrawerFolder = { folderId ->
                                viewModel.addAppToDrawerFolder(folderId, app)
                            },
                            onCreateDrawerFolderWithApp = { name ->
                                viewModel.createDrawerFolder(name, app)
                            },
                            onMoveInDrawerOrder = { delta ->
                                viewModel.moveDrawerEntry("app:${app.componentKey}", delta)
                            },
                            onToggleHidden = {
                                val currentlyHidden = uiState.layout.hiddenKeys.contains(app.componentKey)
                                viewModel.setAppHidden(app, !currentlyHidden)
                            },
                            onAppInfo = { openAppInfo(app.packageName) },
                            onUninstall = { requestUninstall(app.packageName) },
                        )
                    }

                    // Menu rápido estilo One UI ao segurar na área vazia da Home
                    if (showHomeQuickMenu) {
                        val currentPageIsEmpty = uiState.layout.pageCount > 1 &&
                            uiState.layout.homeItems.none { it.page == homePagerState.currentPage }
                        HomeQuickMenuSheet(
                            hasWidgets = uiState.hasWidgets,
                            canRemoveCurrentPage = currentPageIsEmpty,
                            onAddWidget = {
                                showHomeQuickMenu = false
                                widgetPickerStackId = null
                                showWidgetPicker = true
                            },
                            onEditWidgets = {
                                showHomeQuickMenu = false
                                widgetEditMode = true
                            },
                            onAddPage = {
                                showHomeQuickMenu = false
                                viewModel.addHomePage()
                            },
                            onRemoveCurrentPage = {
                                showHomeQuickMenu = false
                                viewModel.removeEmptyPage(homePagerState.currentPage)
                            },
                            onWallpaper = {
                                showHomeQuickMenu = false
                                openWallpaperPicker()
                            },
                            onSettings = {
                                showHomeQuickMenu = false
                                isSettingsOpen = true
                            },
                            onDismiss = { showHomeQuickMenu = false },
                        )
                    }

                    // Seletor de Widgets (novo widget ou empilhar na pilha existente!)
                    if (showWidgetPicker) {
                        WidgetPickerSheet(
                            appWidgetManager = appWidgetManager,
                            onSelectProvider = { provider ->
                                startWidgetBinding(
                                    provider = provider,
                                    targetPage = homePagerState.currentPage,
                                    targetStackId = widgetPickerStackId,
                                )
                            },
                            onDismiss = {
                                showWidgetPicker = false
                                widgetPickerStackId = null
                            },
                        )
                    }

                    // Diálogo de nova atualização encontrada nas GitHub Releases
                    if (showUpdateDialog && availableUpdate != null) {
                        UpdateBannerDialog(
                            release = availableUpdate,
                            onDownloadClick = { url -> openUrl(url) },
                            onDismiss = { showUpdateDialog = false },
                        )
                    }

                    // Ícone flutuante acompanhando o dedo durante Drag-and-Drop (Home ou Gaveta -> Home)
                    dragController.payload?.let { activeDrag ->
                        val density = LocalDensity.current
                        val iconHalfPx = with(density) { 30.dp.toPx() }
                        val pos = dragController.pointerInRoot
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (pos.x - iconHalfPx).roundToInt(),
                                        y = (pos.y - iconHalfPx * 1.45f).roundToInt(),
                                    )
                                }
                                .scale(1.14f),
                        ) {
                            when (activeDrag) {
                                is DragPayload.FromDrawer -> {
                                    SquircleAppIcon(
                                        app = activeDrag.app,
                                        iconCache = viewModel.iconCache,
                                        size = 60.dp,
                                        themed = uiState.settings.themedHomeIcons,
                                        iconPackVersion = uiState.iconPackVersion,
                                    )
                                }

                                is DragPayload.FromHomeApp -> {
                                    SquircleAppIcon(
                                        app = activeDrag.app,
                                        iconCache = viewModel.iconCache,
                                        size = 60.dp,
                                        themed = uiState.settings.themedHomeIcons,
                                        iconPackVersion = uiState.iconPackVersion,
                                    )
                                }

                                is DragPayload.FromHomeFolder -> {
                                    FolderIconTile(
                                        folderId = activeDrag.item.id,
                                        folderName = activeDrag.item.name,
                                        apps = activeDrag.previewApps,
                                        iconCache = viewModel.iconCache,
                                        onClick = {},
                                        onLongClick = {},
                                        iconSize = 60.dp,
                                        showLabel = false,
                                        themed = uiState.settings.themedHomeIcons,
                                        iconPackVersion = uiState.iconPackVersion,
                                    )
                                }

                                is DragPayload.FromDockApp -> {
                                    SquircleAppIcon(
                                        app = activeDrag.app,
                                        iconCache = viewModel.iconCache,
                                        size = 60.dp,
                                        themed = uiState.settings.themedHomeIcons,
                                        iconPackVersion = uiState.iconPackVersion,
                                    )
                                }
                            }
                        }
                    }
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
            runCatching {
                bindWidgetLauncher.launch(bindIntent)
            }.onFailure {
                cancelPendingWidget()
                Toast.makeText(this, "Não foi possível vincular este widget.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configureOrFinishWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        if (provider.configure != null) {
            runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    widgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null,
                )
            }.onFailure {
                finalizeWidget(widgetId, provider)
            }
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

    private fun handleDoubleTapLock() {
        if (!FoxAccessibilityService.lockScreen()) {
            Toast.makeText(
                this,
                "Ative \"Bloqueio por duplo toque (Fox Launcher)\" em Acessibilidade.",
                Toast.LENGTH_SHORT,
            ).show()
            openAccessibilitySettings()
        }
    }

    private fun applyWindowBackgroundBlur(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val canBlur = windowManager.isCrossWindowBlurEnabled
                window.setBackgroundBlurRadius(if (enabled && canBlur) 44 else 0)
            }
        }
    }

    private fun launchApp(app: AppInfo) {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        runCatching { startActivity(intent) }.onFailure {
            packageManager.getLaunchIntentForPackage(app.packageName)?.let { fallback ->
                runCatching { startActivity(fallback) }
            } ?: Toast.makeText(this, "Não foi possível abrir ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun requestUninstall(packageName: String) {
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }
    }

    private fun openClockApp() {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openWallpaperPicker() {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        runCatching {
            startActivity(Intent.createChooser(intent, "Escolher papel de parede"))
        }
    }

    private fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun openDefaultLauncherSettings() {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    private fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    private fun expandNotificationShade() {
        runCatching {
            val statusBarService = getSystemService("statusbar") ?: return
            val statusBarManager = Class.forName("android.app.StatusBarManager")
            val expand = statusBarManager.getMethod("expandNotificationsPanel")
            expand.invoke(statusBarService)
        }
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
        private const val REQUEST_CONFIGURE_WIDGET = 2048
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeQuickMenuSheet(
    hasWidgets: Boolean,
    canRemoveCurrentPage: Boolean,
    onAddWidget: () -> Unit,
    onEditWidgets: () -> Unit,
    onAddPage: () -> Unit,
    onRemoveCurrentPage: () -> Unit,
    onWallpaper: () -> Unit,
    onSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Personalizar Tela Inicial",
                style = MaterialTheme.typography.titleMedium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickMenuTile(
                    iconRes = R.drawable.ic_widgets,
                    label = "Widgets",
                    onClick = onAddWidget,
                    modifier = Modifier.weight(1f),
                )
                if (hasWidgets) {
                    QuickMenuTile(
                        iconRes = R.drawable.ic_stack,
                        label = "Ajustar",
                        onClick = onEditWidgets,
                        modifier = Modifier.weight(1f),
                    )
                }
                QuickMenuTile(
                    iconRes = R.drawable.ic_wallpaper,
                    label = "Papel",
                    onClick = onWallpaper,
                    modifier = Modifier.weight(1f),
                )
                QuickMenuTile(
                    iconRes = R.drawable.ic_settings,
                    label = "Config.",
                    onClick = onSettings,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickMenuTile(
                    iconRes = R.drawable.ic_add,
                    label = "Nova página",
                    onClick = onAddPage,
                    modifier = Modifier.weight(1f),
                )
                if (canRemoveCurrentPage) {
                    QuickMenuTile(
                        iconRes = R.drawable.ic_delete,
                        label = "Remover pág.",
                        onClick = onRemoveCurrentPage,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickMenuTile(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
