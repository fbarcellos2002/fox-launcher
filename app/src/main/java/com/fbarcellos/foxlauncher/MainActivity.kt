package com.fbarcellos.foxlauncher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.WindowCompat
import java.io.File
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.fbarcellos.foxlauncher.data.LauncherBackupManager
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.NoteDocumentExporter
import com.fbarcellos.foxlauncher.data.NoteExportFormat
import com.fbarcellos.foxlauncher.data.UpdateDownloader
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.HomeSwipeDownAction
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.service.FoxNotificationListenerService
import com.fbarcellos.foxlauncher.system.DeviceEnvironment
import com.fbarcellos.foxlauncher.system.RomFamily
import com.fbarcellos.foxlauncher.system.SystemActions
import com.fbarcellos.foxlauncher.system.SystemCompatibility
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
import com.fbarcellos.foxlauncher.ui.home.PageManagerOverlay
import com.fbarcellos.foxlauncher.ui.settings.SettingsSheet
import com.fbarcellos.foxlauncher.ui.theme.FoxLauncherTheme
import com.fbarcellos.foxlauncher.ui.wallpaper.WallpaperStudioSheet
import com.fbarcellos.foxlauncher.wallpaper.WallpaperCropSpec
import com.fbarcellos.foxlauncher.wallpaper.WallpaperHelper
import com.fbarcellos.foxlauncher.wallpaper.WallpaperTarget
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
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

class MainActivity : FragmentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost
    private lateinit var deviceEnvironment: DeviceEnvironment
    private var useSoftRefreshRateOnly: Boolean = true
    private var currentWindowBlurActive: Boolean = false
    private var isWindowFocused by mutableStateOf(true)

    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetProvider: AppWidgetProviderInfo? = null
    private var pendingWidgetTargetPage: Int = 0
    private var pendingWidgetTargetStackId: String? = null

    private var pendingExportNote: QuickNote? = null
    private var pendingExportFormat: NoteExportFormat? = null
    private var pendingInstallApkPath: String? = null

    private var homeReturnSignal by mutableIntStateOf(0)
    private var backgroundCleanupSignal by mutableIntStateOf(0)
    private var permissionRefreshTick by mutableIntStateOf(0)
    private var pendingExternalSidePanelTab by mutableStateOf<String?>(null)
    private var awaitingExternalPicker = false
    private var pendingWallpaperPickTarget: WallpaperTarget = WallpaperTarget.HOME
    private var lockWallpaperDraft by mutableStateOf<File?>(null)
    private var homeWallpaperDraft by mutableStateOf<File?>(null)
    private var draftRevision by mutableIntStateOf(0)
    private var savedWallpaperPreviewTick by mutableIntStateOf(0)
    private var isWallpaperBusy by mutableStateOf(false)

    private fun handlePickedWallpaperUri(uri: Uri?) {
        awaitingExternalPicker = false
        if (uri == null) return
        val target = pendingWallpaperPickTarget
        lifecycleScope.launch {
            isWallpaperBusy = true
            val copiedFile = WallpaperHelper.copyUriToDraft(this@MainActivity, uri, target)
            isWallpaperBusy = false
            if (copiedFile != null) {
                when (target) {
                    WallpaperTarget.LOCK -> lockWallpaperDraft = copiedFile
                    WallpaperTarget.HOME -> homeWallpaperDraft = copiedFile
                }
                draftRevision++
            } else {
                Toast.makeText(
                    this@MainActivity,
                    "Não foi possível abrir esta imagem.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private val pickVisualMediaLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> handlePickedWallpaperUri(uri) }

    private val pickWallpaperDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = if (result.resultCode == RESULT_OK) result.data?.data else null
        handlePickedWallpaperUri(uri)
    }

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        awaitingExternalPicker = false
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
        awaitingExternalPicker = false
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
        awaitingExternalPicker = false
        permissionRefreshTick++
        if (SystemActions.isDefaultHomeLauncher(this)) {
            Toast.makeText(this, "Fox Launcher definido como padrão!", Toast.LENGTH_SHORT).show()
        }
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        awaitingExternalPicker = false
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = viewModel.exportBackupJson()
                        contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } != null
                    }.getOrDefault(false)
                }
                Toast.makeText(
                    this@MainActivity,
                    if (ok) "Backup salvo com sucesso!" else "Não foi possível salvar o backup.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        awaitingExternalPicker = false
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            lifecycleScope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    Toast.makeText(this@MainActivity, "Não foi possível ler o arquivo selecionado.", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                viewModel.importBackupJson(raw)
                    .onSuccess { summary ->
                        Toast.makeText(
                            this@MainActivity,
                            "Backup restaurado (${summary.homeItemsRestored} itens, ${summary.notesRestored} notas, ${summary.taskListsRestored} listas)!",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(
                            this@MainActivity,
                            err.localizedMessage ?: "Arquivo de backup inválido.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingActionIntent(intent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        deviceEnvironment = SystemCompatibility.inspectDevice(this)
        useSoftRefreshRateOnly = deviceEnvironment.romFamily != RomFamily.STANDARD_AOSP
        enableHighRefreshRate(useSoftRefreshRateOnly)

        appWidgetManager = AppWidgetManager.getInstance(applicationContext)
        appWidgetHost = AppWidgetHost(applicationContext, APPWIDGET_HOST_ID)
        WallpaperHelper.cleanupLegacyAndDrafts(this)
        lifecycleScope.launch(Dispatchers.IO) {
            UpdateDownloader.cleanupOldApks(this@MainActivity)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val dragController = rememberLauncherDragController()
            val coroutineScope = rememberCoroutineScope()

            val hasLeftPage = uiState.settings.leftPageMode != LeftPageMode.OFF
            val mainPagerIndex = if (hasLeftPage) 1 else 0
            val defaultHomePagerIndex = mainPagerIndex +
                uiState.layout.defaultHomePageIndex.coerceIn(0, (uiState.layout.pageCount - 1).coerceAtLeast(0))
            val totalPagerPages = uiState.layout.pageCount.coerceAtLeast(1) + if (hasLeftPage) 1 else 0

            val homePagerState = rememberPagerState(
                initialPage = defaultHomePagerIndex,
                pageCount = { totalPagerPages },
            )

            // Mantém a tela inicial centralizada quando o usuário ativa/desativa a página à esquerda
            var prevHasLeftPage by remember { mutableStateOf(hasLeftPage) }
            LaunchedEffect(hasLeftPage) {
                if (prevHasLeftPage != hasLeftPage) {
                    prevHasLeftPage = hasLeftPage
                    homePagerState.scrollToPage(defaultHomePagerIndex)
                }
            }

            // Na inicialização após o DataStore carregar, alinha na página principal escolhida pelo usuário
            var initialDefaultApplied by remember { mutableStateOf(false) }
            LaunchedEffect(uiState.layout.initialized, defaultHomePagerIndex) {
                if (!initialDefaultApplied && uiState.layout.initialized) {
                    initialDefaultApplied = true
                    if (homePagerState.currentPage != defaultHomePagerIndex && pendingExternalSidePanelTab == null) {
                        homePagerState.scrollToPage(defaultHomePagerIndex)
                    }
                }
            }

            val drawerProgress = remember { Animatable(0f) }
            val drawerSpringSpec = remember {
                spring<Float>(
                    dampingRatio = 0.92f,
                    stiffness = 520f,
                )
            }
            var isSettingsOpen by remember { mutableStateOf(false) }
            var isWallpaperStudioOpen by remember { mutableStateOf(false) }
            var lockWallpaperCrop by remember { mutableStateOf(WallpaperCropSpec()) }
            var homeWallpaperCrop by remember { mutableStateOf(WallpaperCropSpec()) }
            var openFolderTarget by remember { mutableStateOf<OpenFolderTarget?>(null) }
            var selectedAppAction by remember { mutableStateOf<SelectedAppAction?>(null) }
            var showHomeQuickMenu by remember { mutableStateOf(false) }
            var showPageManager by remember { mutableStateOf(false) }
            var showWidgetPicker by remember { mutableStateOf(false) }
            var widgetPickerStackId by remember { mutableStateOf<String?>(null) }
            var editingWidgetStackId by remember { mutableStateOf<String?>(null) }
            var widgetEditInteractionTick by remember { mutableIntStateOf(0) }
            var showUpdateDialog by remember { mutableStateOf(false) }
            var pendingScrollToPage by remember { mutableStateOf<Int?>(null) }
            var drawerSearchFocusTick by remember { mutableIntStateOf(0) }
            var notesNavRequest by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

            fun openDrawerAnimated(initialVelocity: Float = 0f) {
                editingWidgetStackId = null
                coroutineScope.launch {
                    drawerProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = drawerSpringSpec,
                        initialVelocity = initialVelocity,
                    )
                }
            }

            fun closeDrawerAnimated(initialVelocity: Float = 0f) {
                coroutineScope.launch {
                    drawerProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = drawerSpringSpec,
                        initialVelocity = initialVelocity,
                    )
                }
            }

            fun closeDrawerImmediately() {
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    drawerProgress.snapTo(0f)
                }
            }

            fun applyDrawerDragDelta(deltaProgress: Float) {
                if (editingWidgetStackId != null) editingWidgetStackId = null
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    drawerProgress.snapTo((drawerProgress.value + deltaProgress).coerceIn(0f, 1f))
                }
            }

            fun finishDrawerDragFromHome(velocityProgressPerSec: Float) {
                val p = drawerProgress.value
                val shouldOpen = velocityProgressPerSec > 1.2f || (p > 0.18f && velocityProgressPerSec > -0.8f)
                if (shouldOpen) {
                    openDrawerAnimated(velocityProgressPerSec.coerceAtLeast(0f))
                } else {
                    closeDrawerAnimated(velocityProgressPerSec.coerceAtMost(0f))
                }
            }

            fun finishDrawerDragFromDrawer(velocityProgressPerSec: Float) {
                val p = drawerProgress.value
                val shouldClose = velocityProgressPerSec < -1.2f || (p < 0.80f && velocityProgressPerSec < 0.8f)
                if (shouldClose) {
                    closeDrawerAnimated(velocityProgressPerSec.coerceAtMost(0f))
                } else {
                    openDrawerAnimated(velocityProgressPerSec.coerceAtLeast(0f))
                }
            }

            val isNotificationAccessGranted = remember(permissionRefreshTick) {
                FoxNotificationListenerService.isPermissionGranted(this)
            }
            val isDefaultLauncher = remember(permissionRefreshTick) {
                SystemActions.isDefaultHomeLauncher(this)
            }

            // Reseta o recorte quando uma nova foto é escolhida
            LaunchedEffect(lockWallpaperDraft, draftRevision) {
                lockWallpaperCrop = WallpaperCropSpec()
            }
            LaunchedEffect(homeWallpaperDraft, draftRevision) {
                homeWallpaperCrop = WallpaperCropSpec()
            }

            val availableUpdate = (uiState.updateState as? UpdateCheckResult.Available)?.release
            val isModalOverlayOpen = isSettingsOpen ||
                isWallpaperStudioOpen ||
                openFolderTarget != null ||
                showPageManager
            val shouldPlaceDrawer by remember {
                derivedStateOf {
                    val active = drawerProgress.value > 0.001f || dragController.isDraggingFromDrawer
                    active && !isSettingsOpen && !isWallpaperStudioOpen && !showPageManager
                }
            }

            // Abre a aba de Notas ou Tarefas automaticamente quando clicado no widget nativo do Fox Launcher
            LaunchedEffect(pendingExternalSidePanelTab, uiState.settings.leftPageMode) {
                val tab = pendingExternalSidePanelTab ?: return@LaunchedEffect
                pendingExternalSidePanelTab = null
                if (uiState.settings.leftPageMode == LeftPageMode.NOTES) {
                    closeDrawerImmediately()
                    isSettingsOpen = false
                    isWallpaperStudioOpen = false
                    showPageManager = false
                    notesNavRequest = (tab == "tasks") to ""
                    homePagerState.animateScrollToPage(0)
                }
            }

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

            // Ao voltar de Recentes / Limpeza de memória do celular, garante retorno limpo à Tela Inicial
            LaunchedEffect(backgroundCleanupSignal) {
                if (backgroundCleanupSignal > 0) {
                    dragController.cancel()
                    drawerProgress.snapTo(0f)
                    openFolderTarget = null
                    selectedAppAction = null
                    showHomeQuickMenu = false
                    showPageManager = false
                    showWidgetPicker = false
                    editingWidgetStackId = null
                    if (homePagerState.currentPage != defaultHomePagerIndex) {
                        homePagerState.scrollToPage(defaultHomePagerIndex)
                    }
                }
            }

            // Volta à página principal ao pressionar o botão Home do Android
            LaunchedEffect(homeReturnSignal) {
                if (homeReturnSignal > 0) {
                    dragController.cancel()
                    isSettingsOpen = false
                    isWallpaperStudioOpen = false
                    openFolderTarget = null
                    selectedAppAction = null
                    showHomeQuickMenu = false
                    showPageManager = false
                    showWidgetPicker = false
                    editingWidgetStackId = null
                    if (drawerProgress.value > 0.001f) {
                        drawerProgress.animateTo(0f, drawerSpringSpec)
                    }
                    if (homePagerState.currentPage != defaultHomePagerIndex) {
                        homePagerState.animateScrollToPage(defaultHomePagerIndex)
                    }
                }
            }

            val compatibilityPolicy = remember(
                deviceEnvironment,
                uiState.settings.compatibilityProfile,
                uiState.settings.enableBlur,
            ) {
                SystemCompatibility.resolvePolicy(
                    environment = deviceEnvironment,
                    profile = uiState.settings.compatibilityProfile,
                    enableBlur = uiState.settings.enableBlur,
                )
            }

            LaunchedEffect(compatibilityPolicy.useSoftRefreshRateOnly) {
                useSoftRefreshRateOnly = compatibilityPolicy.useSoftRefreshRateOnly
                enableHighRefreshRate(useSoftRefreshRateOnly)
            }

            // Blur nativo do papel de parede via snapshotFlow (respeita perfil da OEM e nunca trava o SurfaceFlinger)
            LaunchedEffect(compatibilityPolicy.useCrossWindowBlur) {
                if (!compatibilityPolicy.useCrossWindowBlur) {
                    applyWindowBackgroundBlur(false)
                    return@LaunchedEffect
                }
                snapshotFlow {
                    val dp = if (dragController.isDraggingFromDrawer) 0f else drawerProgress.value
                    isWindowFocused &&
                        (dp > 0.18f || isSettingsOpen || isWallpaperStudioOpen || openFolderTarget != null || showPageManager)
                }
                    .distinctUntilChanged()
                    .collect { shouldBlur ->
                        applyWindowBackgroundBlur(shouldBlur)
                    }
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

                // Fecha a gaveta instantaneamente (0 frames de piscada) antes de limpar isDraggingFromDrawer!
                if (wasFromDrawer) {
                    closeDrawerImmediately()
                }
                val payload = dragController.endDrag()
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
                        closeDrawerImmediately()
                    }
                    showUpdateDialog -> showUpdateDialog = false
                    selectedAppAction != null -> selectedAppAction = null
                    showWidgetPicker -> showWidgetPicker = false
                    showHomeQuickMenu -> showHomeQuickMenu = false
                    showPageManager -> showPageManager = false
                    openFolderTarget != null -> openFolderTarget = null
                    isWallpaperStudioOpen -> isWallpaperStudioOpen = false
                    isSettingsOpen -> isSettingsOpen = false
                    drawerProgress.value > 0.01f -> closeDrawerAnimated()
                    editingWidgetStackId != null -> editingWidgetStackId = null
                    homePagerState.currentPage != defaultHomePagerIndex -> {
                        coroutineScope.launch { homePagerState.animateScrollToPage(defaultHomePagerIndex) }
                    }
                }
            }

            FoxLauncherTheme(
                themeMode = uiState.settings.themeMode,
                colorSource = uiState.settings.colorSource,
            ) {
                // 1 único BlurEffect pré-alocado em GPU (sem realocar buffers durante o arrasto!) + zoom-out 1:1
                val useHomeGpuBlur = compatibilityPolicy.useHomeGpuBlur
                val steadyHomeBlurEffect = remember {
                    BlurEffect(radiusX = 16f, radiusY = 16f, edgeTreatment = TileMode.Clamp)
                }
                val modalBlurProgress by animateFloatAsState(
                    targetValue = if (isModalOverlayOpen) 1f else 0f,
                    animationSpec = tween(170),
                    label = "modalBlur",
                )
                val homeLayerModifier = Modifier.graphicsLayer {
                    val dp = if (dragController.isDraggingFromDrawer) 0f else drawerProgress.value
                    val p = maxOf(dp, modalBlurProgress)
                    val s = 1f - 0.04f * p
                    scaleX = s
                    scaleY = s
                    renderEffect = if (useHomeGpuBlur && p > 0.12f) steadyHomeBlurEffect else null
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
                        interactable = !isModalOverlayOpen,
                        onOpenDrawer = { openDrawerAnimated() },
                        onDrawerDragDelta = ::applyDrawerDragDelta,
                        onDrawerDragEnd = ::finishDrawerDragFromHome,
                        onSwipeDownAction = {
                            when (uiState.settings.homeSwipeDownAction) {
                                HomeSwipeDownAction.NOTIFICATIONS ->
                                    SystemActions.expandNotificationShade(this@MainActivity)
                                HomeSwipeDownAction.SEARCH_DRAWER -> {
                                    openDrawerAnimated()
                                    drawerSearchFocusTick++
                                }
                                HomeSwipeDownAction.OPEN_NOTES -> {
                                    if (uiState.settings.leftPageMode == LeftPageMode.NOTES) {
                                        coroutineScope.launch { homePagerState.animateScrollToPage(0) }
                                    } else {
                                        openDrawerAnimated()
                                        drawerSearchFocusTick++
                                    }
                                }
                            }
                        },
                        onOpenPageManager = { showPageManager = true },
                        onOpenHomeMenu = { showHomeQuickMenu = true },
                        onAppClick = { app, bounds -> launchAppAnimated(app, bounds) },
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
                        onRestoreNote = viewModel::restoreNote,
                        onCreateTaskList = viewModel::createTaskList,
                        onRenameTaskList = viewModel::renameTaskList,
                        onToggleTaskListPin = viewModel::toggleTaskListPin,
                        onDeleteTaskList = viewModel::deleteTaskList,
                        onRestoreTaskList = viewModel::restoreTaskList,
                        onAddTaskToList = viewModel::addTaskToList,
                        onToggleTaskInList = viewModel::toggleTaskInList,
                        onDeleteTaskInList = viewModel::deleteTaskInList,
                        onClearCompletedTasksInList = viewModel::clearCompletedTasksInList,
                        onExportNote = ::startNoteExport,
                        onPrintNote = ::startNotePrint,
                        onShareNote = ::shareNoteText,
                        notesNavRequest = notesNavRequest,
                        onNotesNavConsumed = { notesNavRequest = null },
                        modifier = homeLayerModifier,
                    )

                    // Gaveta pré-composta em memória: 0 GPU draw e 0 hit-testing quando fechada,
                    // 0ms de inflação, 0 recomposições e 120fps cravados desde o 1º pixel do arrasto!
                    if (uiState.installedApps.isNotEmpty()) {
                        AppDrawerSheet(
                            entries = uiState.drawerEntries,
                            allVisibleApps = uiState.visibleDrawerApps,
                            recentApps = uiState.recentApps,
                            notes = uiState.layout.notes,
                            taskLists = uiState.layout.taskLists,
                            letterIndexMap = uiState.drawerLetterIndexMap,
                            settings = uiState.settings,
                            iconCache = viewModel.iconCache,
                            iconPackVersion = uiState.iconPackVersion,
                            badgeCounts = uiState.badgeCounts,
                            hasUpdateAvailable = availableUpdate != null,
                            isDraggingToHome = dragController.isDraggingFromDrawer,
                            focusSearchTick = drawerSearchFocusTick,
                            drawerProgress = { drawerProgress.value },
                            onDrawerDragDelta = ::applyDrawerDragDelta,
                            onDrawerDragEnd = ::finishDrawerDragFromDrawer,
                            onAppClick = { app, bounds ->
                                closeDrawerImmediately()
                                launchAppAnimated(app, bounds)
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
                            onCopyMathResult = { value ->
                                SystemActions.copyToClipboard(this@MainActivity, "Resultado", value)
                            },
                            onOpenNoteFromSearch = { noteId ->
                                closeDrawerImmediately()
                                if (uiState.settings.leftPageMode == LeftPageMode.NOTES) {
                                    notesNavRequest = false to noteId
                                    coroutineScope.launch { homePagerState.animateScrollToPage(0) }
                                } else {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Ative \"Bloco de notas\" em Tela Inicial nas Configurações.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onOpenTaskListFromSearch = { listId ->
                                closeDrawerImmediately()
                                if (uiState.settings.leftPageMode == LeftPageMode.NOTES) {
                                    notesNavRequest = true to listId
                                    coroutineScope.launch { homePagerState.animateScrollToPage(0) }
                                } else {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Ative \"Bloco de notas\" em Tela Inicial nas Configurações.",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onWebSearch = { q ->
                                closeDrawerImmediately()
                                SystemActions.openWebSearch(this@MainActivity, q)
                            },
                            onPlayStoreSearch = { q ->
                                closeDrawerImmediately()
                                SystemActions.openPlayStoreSearch(this@MainActivity, q)
                            },
                            onSettingsClick = { isSettingsOpen = true },
                            modifier = Modifier
                                .fillMaxSize()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) {
                                        if (shouldPlaceDrawer) {
                                            placeable.place(0, 0)
                                        }
                                    }
                                }
                                .graphicsLayer {
                                    val p = if (dragController.isDraggingFromDrawer) 0f else drawerProgress.value
                                    alpha = (p * 1.45f).coerceIn(0f, 1f)
                                    translationY = (1f - p) * size.height * 0.22f
                                    val s = 0.965f + 0.035f * p
                                    scaleX = s
                                    scaleY = s
                                },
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
                                        folderStyle = uiState.settings.folderStyle,
                                        onDismiss = { openFolderTarget = null },
                                        onAppClick = { app, bounds -> launchAppAnimated(app, bounds) },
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
                                        folderStyle = uiState.settings.folderStyle,
                                        onDismiss = { openFolderTarget = null },
                                        onAppClick = { app, bounds ->
                                            closeDrawerImmediately()
                                            launchAppAnimated(app, bounds)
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

                    val sheetSpring = spring<IntOffset>(
                        dampingRatio = 0.92f,
                        stiffness = 480f,
                    )
                    AnimatedVisibility(
                        visible = isSettingsOpen && !isWallpaperStudioOpen,
                        enter = slideInVertically(animationSpec = sheetSpring, initialOffsetY = { it / 7 }) +
                            fadeIn(animationSpec = tween(170)),
                        exit = slideOutVertically(animationSpec = sheetSpring, targetOffsetY = { it / 7 }) +
                            fadeOut(animationSpec = tween(150)),
                    ) {
                        SettingsSheet(
                            settings = uiState.settings,
                            hiddenApps = uiState.hiddenApps,
                            installedIconPacks = uiState.installedIconPacks,
                            iconPackVersion = uiState.iconPackVersion,
                            updateState = uiState.updateState,
                            updateDownloadState = uiState.updateDownloadState,
                            iconCache = viewModel.iconCache,
                            isNotificationAccessGranted = isNotificationAccessGranted,
                            isDefaultLauncher = isDefaultLauncher,
                            detectedRomLabel = deviceEnvironment.detectedLabel,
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
                            onCompatibilityProfileChange = viewModel::setCompatibilityProfile,
                            onLockHomeLayoutChange = viewModel::setLockHomeLayout,
                            onHomeSwipeDownActionChange = viewModel::setHomeSwipeDownAction,
                            onFolderStyleChange = viewModel::setFolderStyle,
                            onShowRecentAppsInDrawerChange = viewModel::setShowRecentAppsInDrawer,
                            onLockHiddenAppsChange = viewModel::setLockHiddenApps,
                            onRequestHiddenAppsUnlock = { onUnlocked ->
                                awaitingExternalPicker = true
                                SystemActions.authenticateDevice(
                                    activity = this@MainActivity,
                                    title = "Apps ocultos",
                                    subtitle = "Confirme sua identidade para continuar",
                                    onSuccess = {
                                        awaitingExternalPicker = false
                                        onUnlocked()
                                    },
                                    onFailure = { msg ->
                                        awaitingExternalPicker = false
                                        if (!msg.isNullOrBlank()) {
                                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                            },
                            onExportBackup = ::startBackupExport,
                            onImportBackup = ::startBackupImport,
                            onAutoCheckUpdatesChange = viewModel::setAutoCheckUpdates,
                            onUnhideApp = { viewModel.setAppHidden(it, hidden = false) },
                            onCheckUpdatesNow = { viewModel.checkForUpdates(silent = false) },
                            onStartUpdateDownload = { release ->
                                viewModel.startUpdateDownload(release) { apkFile ->
                                    installUpdateApk(apkFile)
                                }
                            },
                            onInstallDownloadedUpdate = { apkPath ->
                                installUpdateApk(File(apkPath))
                            },
                            onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                            onOpenReleasePage = { url -> SystemActions.openUrl(this@MainActivity, url) },
                            onOpenWidgetPicker = {
                                widgetPickerStackId = null
                                showWidgetPicker = true
                            },
                            onToggleWidgetEditMode = { editingWidgetStackId = "ALL" },
                            onOpenPageManager = { showPageManager = true },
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
                            onOpenSelfAppSettings = {
                                awaitingExternalPicker = true
                                SystemActions.openAppInfo(this@MainActivity, packageName)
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
                        enter = slideInVertically(animationSpec = sheetSpring, initialOffsetY = { it / 7 }) +
                            fadeIn(animationSpec = tween(170)),
                        exit = slideOutVertically(animationSpec = sheetSpring, targetOffsetY = { it / 7 }) +
                            fadeOut(animationSpec = tween(150)),
                    ) {
                        WallpaperStudioSheet(
                            lockDraftFile = lockWallpaperDraft,
                            homeDraftFile = homeWallpaperDraft,
                            draftRevision = draftRevision,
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
                                lifecycleScope.launch {
                                    isWallpaperBusy = true
                                    val copied = WallpaperHelper.copyDraftToOther(this@MainActivity, from)
                                    isWallpaperBusy = false
                                    if (copied != null) {
                                        when (from) {
                                            WallpaperTarget.LOCK -> {
                                                homeWallpaperDraft = copied
                                                homeWallpaperCrop = lockWallpaperCrop
                                            }
                                            WallpaperTarget.HOME -> {
                                                lockWallpaperDraft = copied
                                                lockWallpaperCrop = homeWallpaperCrop
                                            }
                                        }
                                        draftRevision++
                                    }
                                }
                            },
                            onClearSelection = { target ->
                                WallpaperHelper.clearDraft(this@MainActivity, target)
                                when (target) {
                                    WallpaperTarget.LOCK -> {
                                        lockWallpaperDraft = null
                                        lockWallpaperCrop = WallpaperCropSpec()
                                    }
                                    WallpaperTarget.HOME -> {
                                        homeWallpaperDraft = null
                                        homeWallpaperCrop = WallpaperCropSpec()
                                    }
                                }
                                draftRevision++
                            },
                            onSaveChanges = {
                                val lockFile = lockWallpaperDraft
                                val homeFile = homeWallpaperDraft
                                val lockSpec = lockWallpaperCrop
                                val homeSpec = homeWallpaperCrop
                                if (lockFile == null && homeFile == null) return@WallpaperStudioSheet
                                lifecycleScope.launch {
                                    isWallpaperBusy = true
                                    var lockOk = true
                                    var homeOk = true
                                    if (lockFile != null) {
                                        lockOk = WallpaperHelper.applyWallpaperFromFile(
                                            this@MainActivity,
                                            lockFile,
                                            WallpaperTarget.LOCK,
                                            lockSpec,
                                        )
                                    }
                                    if (homeFile != null) {
                                        homeOk = WallpaperHelper.applyWallpaperFromFile(
                                            this@MainActivity,
                                            homeFile,
                                            WallpaperTarget.HOME,
                                            homeSpec,
                                        )
                                    }
                                    isWallpaperBusy = false
                                    savedWallpaperPreviewTick++
                                    if (lockOk && homeOk) {
                                        WallpaperHelper.clearDraft(this@MainActivity, WallpaperTarget.LOCK)
                                        WallpaperHelper.clearDraft(this@MainActivity, WallpaperTarget.HOME)
                                        lockWallpaperDraft = null
                                        homeWallpaperDraft = null
                                        lockWallpaperCrop = WallpaperCropSpec()
                                        homeWallpaperCrop = WallpaperCropSpec()
                                        draftRevision++
                                        val msg = when {
                                            lockFile != null && homeFile != null -> "Bloqueio e Tela Inicial atualizados!"
                                            lockFile != null -> "Tela de Bloqueio atualizada!"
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
                            isHomeLayoutLocked = uiState.settings.lockHomeLayout,
                            isCustomDrawerOrder = uiState.settings.drawerSortMode == DrawerSortMode.CUSTOM,
                            homeFolders = uiState.homeFolders,
                            drawerFolders = uiState.layout.drawerFolders,
                            onDismiss = { selectedAppAction = null },
                            onLaunchShortcut = { shortcut ->
                                closeDrawerImmediately()
                                viewModel.shortcutsHelper.launchShortcut(shortcut.shortcutInfo)
                            },
                            onToggleHome = { viewModel.toggleAppOnHome(app, currentLogicalPage) },
                            onToggleDock = { viewModel.toggleAppInDock(app) },
                            onRenameApp = { custom -> viewModel.setCustomAppLabel(app.componentKey, custom) },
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
                            isHomeLayoutLocked = uiState.settings.lockHomeLayout,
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
                            onOpenPageManager = {
                                showHomeQuickMenu = false
                                showPageManager = true
                            },
                            onToggleLockHomeLayout = {
                                showHomeQuickMenu = false
                                val nextLocked = !uiState.settings.lockHomeLayout
                                viewModel.setLockHomeLayout(nextLocked)
                                if (nextLocked) editingWidgetStackId = null
                                Toast.makeText(
                                    this@MainActivity,
                                    if (nextLocked) "Layout da Tela Inicial travado." else "Layout da Tela Inicial destravado.",
                                    Toast.LENGTH_SHORT,
                                ).show()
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
                            downloadState = uiState.updateDownloadState,
                            onStartDownload = {
                                viewModel.startUpdateDownload(availableUpdate) { apkFile ->
                                    installUpdateApk(apkFile)
                                }
                            },
                            onInstallReady = { apkPath ->
                                installUpdateApk(File(apkPath))
                            },
                            onCancelDownload = viewModel::cancelUpdateDownload,
                            onOpenReleasePage = { url -> SystemActions.openUrl(this@MainActivity, url) },
                            onDismiss = { showUpdateDialog = false },
                        )
                    }

                    AnimatedVisibility(
                        visible = showPageManager && !isSettingsOpen && !isWallpaperStudioOpen,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(140)),
                    ) {
                        val currentLogical = (homePagerState.currentPage - mainPagerIndex).coerceAtLeast(0)
                        PageManagerOverlay(
                            pageCount = uiState.layout.pageCount,
                            defaultPageIndex = uiState.layout.defaultHomePageIndex,
                            currentLogicalPage = currentLogical,
                            homeItems = uiState.layout.homeItems,
                            isLocked = uiState.settings.lockHomeLayout,
                            onSelectPage = { logicalIdx ->
                                coroutineScope.launch {
                                    homePagerState.animateScrollToPage(mainPagerIndex + logicalIdx)
                                }
                            },
                            onSetDefaultPage = viewModel::setDefaultHomePage,
                            onSwapPages = viewModel::swapHomePages,
                            onAddPage = {
                                val nextPagerIdx = totalPagerPages
                                    .coerceAtMost(LauncherPreferences.MAX_HOME_PAGES - 1 + mainPagerIndex)
                                viewModel.addHomePage()
                                pendingScrollToPage = nextPagerIdx
                            },
                            onRemoveEmptyPage = viewModel::removeEmptyPage,
                            onDismiss = { showPageManager = false },
                        )
                    }

                    DragPreviewOverlay(
                        dragController = dragController,
                        iconCache = viewModel.iconCache,
                        iconPackVersion = uiState.iconPackVersion,
                        folderStyle = uiState.settings.folderStyle,
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Adia o IPC de AppWidgetHost para após o primeiro frame de retorno à Home (evita engasgo no HyperOS)
        window.decorView.post {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                runCatching { appWidgetHost.startListening() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableHighRefreshRate(useSoftRefreshRateOnly)
        permissionRefreshTick++
        val pendingApk = pendingInstallApkPath
        if (pendingApk != null) {
            pendingInstallApkPath = null
            if (UpdateDownloader.canInstallPackages(this)) {
                installUpdateApk(File(pendingApk))
            } else {
                awaitingExternalPicker = false
            }
        } else {
            awaitingExternalPicker = false
        }
    }

    override fun onPause() {
        super.onPause()
        // Libera imediatamente qualquer blur de janela para não conflitar com Recentes / Central de Controle da OEM
        applyWindowBackgroundBlur(false)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        isWindowFocused = hasFocus
        if (!hasFocus) {
            applyWindowBackgroundBlur(false)
        }
    }

    override fun onStop() {
        super.onStop()
        applyWindowBackgroundBlur(false)
        runCatching { appWidgetHost.stopListening() }
        // Ao sair para outro app ou para a tela de Recentes/Limpeza de memória,
        // limpa overlays transitórios (exceto quando estamos aguardando um seletor interno).
        if (!awaitingExternalPicker) {
            backgroundCleanupSignal++
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!handleIncomingActionIntent(intent)) {
            homeReturnSignal++
        }
    }

    private fun handleIncomingActionIntent(incoming: Intent?): Boolean {
        if (incoming?.action == ACTION_OPEN_SIDE_PANEL) {
            pendingExternalSidePanelTab = incoming.getStringExtra(EXTRA_SIDE_PANEL_TAB) ?: "notes"
            return true
        }
        return false
    }

    private fun launchAppAnimated(app: AppInfo, sourceBounds: Rect?) {
        viewModel.recordRecentApp(app)
        SystemActions.launchApp(
            context = this,
            app = app,
            sourceView = window.decorView,
            sourceBounds = sourceBounds,
        )
    }

    private fun shareNoteText(note: QuickNote) {
        SystemActions.shareText(
            context = this,
            subject = note.title.ifBlank { "Nota — Fox Launcher" },
            body = NoteDocumentExporter.toPlainText(note),
        )
    }

    private fun startBackupExport() {
        awaitingExternalPicker = true
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, LauncherBackupManager.suggestedFileName())
        }
        runCatching { exportBackupLauncher.launch(intent) }.onFailure {
            awaitingExternalPicker = false
            Toast.makeText(this, "Nenhum seletor de arquivos disponível.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startBackupImport() {
        awaitingExternalPicker = true
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/plain", "*/*"))
        }
        runCatching { importBackupLauncher.launch(intent) }.onFailure {
            awaitingExternalPicker = false
            Toast.makeText(this, "Nenhum seletor de arquivos disponível.", Toast.LENGTH_SHORT).show()
        }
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
            awaitingExternalPicker = false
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
        awaitingExternalPicker = true
        val launchedPhotoPicker = runCatching {
            pickVisualMediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }.isSuccess
        if (!launchedPhotoPicker) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
            }
            runCatching { pickWallpaperDocumentLauncher.launch(intent) }.onFailure {
                awaitingExternalPicker = false
                Toast.makeText(this, "Nenhum seletor de imagens disponível.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startNoteExport(note: QuickNote, format: NoteExportFormat) {
        pendingExportNote = note
        pendingExportFormat = format
        awaitingExternalPicker = true
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = format.mimeType
            putExtra(Intent.EXTRA_TITLE, NoteDocumentExporter.suggestedFileName(note, format))
        }
        runCatching { createDocumentLauncher.launch(intent) }.onFailure {
            awaitingExternalPicker = false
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
            awaitingExternalPicker = true
            runCatching { requestDefaultHomeLauncher.launch(roleIntent) }
                .onFailure {
                    awaitingExternalPicker = false
                    SystemActions.openHomeSettings(this)
                }
        } else {
            SystemActions.openHomeSettings(this)
        }
    }

    private fun installUpdateApk(apkFile: File) {
        if (!UpdateDownloader.isValidCachedApk(apkFile)) {
            viewModel.cancelUpdateDownload()
            Toast.makeText(this, "Arquivo da atualização expirado. Baixe novamente.", Toast.LENGTH_SHORT).show()
            return
        }
        if (UpdateDownloader.canInstallPackages(this)) {
            pendingInstallApkPath = null
            awaitingExternalPicker = true
            runCatching {
                startActivity(UpdateDownloader.createInstallApkIntent(this, apkFile))
            }.onFailure {
                awaitingExternalPicker = false
                Toast.makeText(this, "Não foi possível abrir o instalador do Android.", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingInstallApkPath = apkFile.absolutePath
            awaitingExternalPicker = true
            Toast.makeText(
                this,
                "Ative \"Permitir desta fonte\" para o Fox Launcher e volte.",
                Toast.LENGTH_LONG,
            ).show()
            runCatching {
                startActivity(UpdateDownloader.createUnknownSourcesSettingsIntent(this))
            }.onFailure {
                awaitingExternalPicker = false
                pendingInstallApkPath = null
                Toast.makeText(this, "Não foi possível abrir as permissões de instalação.", Toast.LENGTH_SHORT).show()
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
            awaitingExternalPicker = true
            runCatching { bindWidgetLauncher.launch(bindIntent) }.onFailure {
                awaitingExternalPicker = false
                cancelPendingWidget()
                Toast.makeText(this, "Não foi possível vincular este widget.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configureOrFinishWidget(widgetId: Int, provider: AppWidgetProviderInfo) {
        if (provider.configure != null) {
            awaitingExternalPicker = true
            runCatching {
                appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this, widgetId, 0, REQUEST_CONFIGURE_WIDGET, null,
                )
            }.onFailure {
                awaitingExternalPicker = false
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

    private fun enableHighRefreshRate(softOnly: Boolean) {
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
            val targetModeId = if (softOnly) 0 else bestMode.modeId
            val targetRate = bestMode.refreshRate
            if (attrs.preferredDisplayModeId != targetModeId || attrs.preferredRefreshRate != targetRate) {
                attrs.preferredDisplayModeId = targetModeId
                attrs.preferredRefreshRate = targetRate
                window.attributes = attrs
            }
        }
    }

    private fun applyWindowBackgroundBlur(enabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (currentWindowBlurActive == enabled) return
        currentWindowBlurActive = enabled
        runCatching {
            val canBlur = windowManager.isCrossWindowBlurEnabled
            // Usa apenas setBackgroundBlurRadius (sem FLAG_BLUR_BEHIND nem relayout de window.attributes),
            // evitando travamentos no SurfaceFlinger em HyperOS, ColorOS e One UI.
            window.setBackgroundBlurRadius(if (enabled && canBlur) 28 else 0)
        }
    }

    companion object {
        const val ACTION_OPEN_SIDE_PANEL = "com.fbarcellos.foxlauncher.ACTION_OPEN_SIDE_PANEL"
        const val EXTRA_SIDE_PANEL_TAB = "extra_side_panel_tab"
        private const val APPWIDGET_HOST_ID = 1024
        private const val REQUEST_CONFIGURE_WIDGET = 2048
    }
}
