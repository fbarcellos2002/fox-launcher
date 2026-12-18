package com.fbarcellos.foxlauncher.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.NoteExportFormat
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.HomeGridMath
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.TaskList
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.components.DockBar
import com.fbarcellos.foxlauncher.ui.components.DragPayload
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import com.fbarcellos.foxlauncher.ui.components.LauncherDragController
import com.fbarcellos.foxlauncher.ui.components.SquircleShape
import com.fbarcellos.foxlauncher.ui.components.WidgetStackCard
import com.fbarcellos.foxlauncher.ui.notes.NotesSidePage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    pagerState: PagerState,
    dragController: LauncherDragController,
    iconCache: IconMemoryCache,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    editingWidgetStackId: String?,
    hasUpdateAvailable: Boolean,
    interactable: Boolean = true,
    onOpenDrawer: () -> Unit,
    onDrawerDragDelta: (Float) -> Unit,
    onDrawerDragEnd: (Float) -> Unit,
    onSwipeDownAction: () -> Unit,
    onOpenPageManager: () -> Unit,
    onOpenHomeMenu: () -> Unit,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onHomeAppLongClick: (AppInfo) -> Unit,
    onDockAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (PlacedFolder) -> Unit,
    onFolderLongClick: (PlacedFolder) -> Unit,
    onAddPage: () -> Unit,
    onAddWidgetToStack: (String) -> Unit,
    onEnterWidgetEditMode: (stackId: String) -> Unit,
    onWidgetEditInteraction: () -> Unit,
    onResizeWidgetStackEdge: (String, Int, Int, Int, Int) -> Unit,
    onRemoveWidgetFromStack: (String, Int) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onUpdateBadgeClick: () -> Unit,
    onHomeDragEnd: () -> Unit,
    onCreateNote: (onCreated: (String) -> Unit) -> Unit,
    onUpdateNote: (String, String, String) -> Unit,
    onToggleNotePin: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onRestoreNote: (QuickNote) -> Unit,
    onCreateTaskList: (onCreated: (String) -> Unit) -> Unit,
    onRenameTaskList: (String, String) -> Unit,
    onToggleTaskListPin: (String) -> Unit,
    onDeleteTaskList: (String) -> Unit,
    onRestoreTaskList: (TaskList) -> Unit,
    onAddTaskToList: (String?, String, (String) -> Unit) -> Unit,
    onToggleTaskInList: (String, String) -> Unit,
    onDeleteTaskInList: (String, String) -> Unit,
    onClearCompletedTasksInList: (String) -> Unit,
    onExportNote: (QuickNote, NoteExportFormat) -> Unit,
    onPrintNote: (QuickNote) -> Unit,
    onShareNote: (QuickNote) -> Unit,
    notesNavRequest: Pair<Boolean, String>? = null,
    onNotesNavConsumed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    val layout = uiState.layout
    val hasLeftPage = settings.leftPageMode != LeftPageMode.OFF
    val mainPagerIndex = if (hasLeftPage) 1 else 0
    val defaultHomePagerIndex = mainPagerIndex + layout.defaultHomePageIndex.coerceIn(0, (layout.pageCount - 1).coerceAtLeast(0))
    val totalPagerPages = layout.pageCount.coerceAtLeast(1) + if (hasLeftPage) 1 else 0
    val isNotesEnabled = settings.leftPageMode == LeftPageMode.NOTES
    val isOnNotesPage by remember(isNotesEnabled, pagerState) {
        derivedStateOf { isNotesEnabled && pagerState.currentPage == 0 }
    }
    val minDraggablePagerIndex = if (isNotesEnabled) 1 else 0
    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary
    val density = LocalDensity.current
    var dockHeightPx by remember { mutableIntStateOf(with(density) { 86.dp.roundToPx() }) }
    val dockReserveDp = with(density) { dockHeightPx.toDp() }

    dragController.gridColumns = settings.gridColumns
    dragController.gridRows = settings.homeRows

    // Troca automática de página via snapshotFlow (NÃO lê pointerInRoot na composição -> 0 recomposições ao arrastar!)
    LaunchedEffect(dragController, totalPagerPages, minDraggablePagerIndex, layout.pageCount) {
        snapshotFlow {
            if (dragController.isDragging) dragController.edgeDirection else 0
        }
            .distinctUntilChanged()
            .collectLatest { dir ->
                if (dir == 0) return@collectLatest
                delay(550L)
                if (dir < 0 && pagerState.currentPage > minDraggablePagerIndex) {
                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                } else if (dir > 0) {
                    if (pagerState.currentPage + 1 < totalPagerPages) {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    } else if (layout.pageCount < LauncherPreferences.MAX_HOME_PAGES) {
                        onAddPage()
                        delay(120L)
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                }
            }
    }

    val draggedHomeItemId = when (val p = dragController.payload) {
        is DragPayload.FromHomeApp -> p.item.id
        is DragPayload.FromHomeFolder -> p.item.id
        is DragPayload.FromHomeWidget -> p.stack.id
        else -> null
    }
    val draggedDockAppKey = (dragController.payload as? DragPayload.FromDockApp)?.app?.componentKey

    val currentInteractable by rememberUpdatedState(interactable)
    val currentIsOnNotesPage by rememberUpdatedState(isOnNotesPage)
    val currentOnDrawerDragDelta by rememberUpdatedState(onDrawerDragDelta)
    val currentOnDrawerDragEnd by rememberUpdatedState(onDrawerDragEnd)
    val currentOnSwipeDownAction by rememberUpdatedState(onSwipeDownAction)
    val currentOnOpenPageManager by rememberUpdatedState(onOpenPageManager)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Gesto de pinça para dentro (2 dedos) abre a Visão Geral de Páginas estilo One UI
                awaitEachGesture {
                    var cumulativeZoom = 1f
                    var triggered = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) break
                        if (pressedCount >= 2 &&
                            !triggered &&
                            currentInteractable &&
                            !currentIsOnNotesPage &&
                            !dragController.isInteractingWithTile
                        ) {
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) {
                                cumulativeZoom *= zoomChange
                                if (cumulativeZoom < 0.80f) {
                                    triggered = true
                                    event.changes.forEach { it.consume() }
                                    currentOnOpenPageManager()
                                }
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                val velocityTracker = VelocityTracker()
                var gestureMode = 0 // 0 = neutro, 1 = abrindo gaveta 1:1, -1 = ação deslizar p/ baixo
                var totalDragY = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        gestureMode = 0
                        totalDragY = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        val dragRangePx = (size.height * 0.45f).coerceAtLeast(300f)
                        if (gestureMode == 1) {
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            currentOnDrawerDragDelta(-dragAmount / dragRangePx)
                            return@detectVerticalDragGestures
                        }
                        if (!currentInteractable || currentIsOnNotesPage || dragController.isInteractingWithTile || gestureMode == -1) {
                            return@detectVerticalDragGestures
                        }
                        totalDragY += dragAmount
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (totalDragY < -6f) {
                            gestureMode = 1
                            change.consume()
                            currentOnDrawerDragDelta(-totalDragY / dragRangePx)
                        } else if (totalDragY > 80f) {
                            gestureMode = -1
                            currentOnSwipeDownAction()
                        }
                    },
                    onDragEnd = {
                        if (gestureMode == 1) {
                            val dragRangePx = (size.height * 0.45f).coerceAtLeast(300f)
                            val vy = velocityTracker.calculateVelocity().y
                            gestureMode = 0
                            currentOnDrawerDragEnd(-vy / dragRangePx)
                        } else {
                            gestureMode = 0
                        }
                    },
                    onDragCancel = {
                        if (gestureMode == 1) {
                            gestureMode = 0
                            currentOnDrawerDragEnd(0f)
                        } else {
                            gestureMode = 0
                        }
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .displayCutoutPadding(),
        ) {
            // Barra superior isolada em Composable próprio para não recompor a grade ao mover o dedo
            HomeTopStatusBar(
                dragController = dragController,
                editingWidgetStackId = editingWidgetStackId,
                hasUpdateAvailable = hasUpdateAvailable,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                onExitWidgetEditMode = onExitWidgetEditMode,
                onUpdateBadgeClick = onUpdateBadgeClick,
            )

            // Pager Multipágina com física de mola fluida (120Hz) + Dock sincronizado 1:1 com o swipe!
            val pagerFling = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 360f,
                ),
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                HorizontalPager(
                    state = pagerState,
                    flingBehavior = pagerFling,
                    userScrollEnabled = !dragController.isInteractingWithTile,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { pagerIndex ->
                    val logicalPage = pagerIndex - mainPagerIndex

                    if (logicalPage == -1 && isNotesEnabled) {
                        NotesSidePage(
                            notes = layout.notes,
                            taskLists = layout.taskLists,
                            onCreateNote = onCreateNote,
                            onUpdateNote = onUpdateNote,
                            onToggleNotePin = onToggleNotePin,
                            onDeleteNote = onDeleteNote,
                            onRestoreNote = onRestoreNote,
                            onCreateTaskList = onCreateTaskList,
                            onRenameTaskList = onRenameTaskList,
                            onToggleTaskListPin = onToggleTaskListPin,
                            onDeleteTaskList = onDeleteTaskList,
                            onRestoreTaskList = onRestoreTaskList,
                            onAddTaskToList = onAddTaskToList,
                            onToggleTaskInList = onToggleTaskInList,
                            onDeleteTaskInList = onDeleteTaskInList,
                            onClearCompletedTasksInList = onClearCompletedTasksInList,
                            onExportNote = onExportNote,
                            onPrintNote = onPrintNote,
                            onShareNote = onShareNote,
                            externalSelectionRequest = notesNavRequest,
                            onExternalSelectionConsumed = onNotesNavConsumed,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(bottom = 24.dp),
                        )
                        return@HorizontalPager
                    }

                    val pageItems = remember(layout.homeItems, logicalPage) {
                        layout.homeItems.filter { it.page == logicalPage }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = dockReserveDp),
                    ) {
                        // Camada irmã de fundo: só recebe toques em áreas REALMENTE vazias da Home!
                        // Nunca intercepta segurar/arrastar sobre ícones, pastas ou widgets.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(interactable, editingWidgetStackId) {
                                    detectTapGestures(
                                        onTap = {
                                            if (interactable && editingWidgetStackId != null) {
                                                onExitWidgetEditMode()
                                            }
                                        },
                                        onLongPress = {
                                            if (interactable && !dragController.isInteractingWithTile) {
                                                onExitWidgetEditMode()
                                                onOpenHomeMenu()
                                            }
                                        },
                                    )
                                },
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                        ) {
                            Spacer(modifier = Modifier.height(6.dp))

                        // Grade livre multipágina (permite espaços vazios em qualquer célula!)
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .then(
                                    if (pagerIndex == pagerState.currentPage) {
                                        Modifier.onGloballyPositioned { coords ->
                                            dragController.homeGridBounds = coords.boundsInRoot()
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            val cols = settings.gridColumns
                            val rows = settings.homeRows
                            val cellW = maxWidth / cols
                            val cellH = maxHeight / rows
                            val density = LocalDensity.current
                            val cellWPx = with(density) { cellW.toPx() }
                            val cellHPx = with(density) { cellH.toPx() }
                            val showLabelsNow = settings.showAppLabelsOnHome && cellH >= 64.dp
                            val minCellSide = minOf(cellW, cellH)
                            val scaleFactor = settings.iconScalePercent / 100f
                            val baseIcon = if (showLabelsNow) {
                                (minCellSide * 0.56f).coerceIn(32.dp, 54.dp)
                            } else {
                                (minCellSide * 0.66f).coerceIn(34.dp, 58.dp)
                            }
                            val maxIconForCell = (minCellSide * 0.78f).coerceAtLeast(32.dp)
                            val iconSize = (baseIcon * scaleFactor).coerceIn(28.dp, minOf(62.dp, maxIconForCell))

                            // Guia isolado em Composable próprio: mover o dedo NÃO recompõe ícones nem widgets!
                            if (dragController.isDragging && pagerIndex == pagerState.currentPage) {
                                HomeDragGridGuide(
                                    dragController = dragController,
                                    homeItems = layout.homeItems,
                                    logicalPage = logicalPage,
                                    cols = cols,
                                    rows = rows,
                                    cellW = cellW,
                                    cellH = cellH,
                                    iconSize = iconSize,
                                    draggedHomeItemId = draggedHomeItemId,
                                    accentColor = accentColor,
                                )
                            }

                        // Itens posicionados nesta página
                        pageItems.forEach { item ->
                            val safeCol = item.col.coerceIn(0, cols - 1)
                            val safeRow = item.row.coerceIn(0, rows - 1)
                            val safeSpanCols = item.spanCols.coerceIn(1, cols - safeCol)
                            val safeSpanRows = item.spanRows.coerceIn(1, rows - safeRow)
                            val isBeingDragged = draggedHomeItemId == item.id

                            Box(
                                modifier = Modifier
                                    .offset(x = cellW * safeCol, y = cellH * safeRow)
                                    .width(cellW * safeSpanCols)
                                    .height(cellH * safeSpanRows)
                                    .graphicsLayer { alpha = if (isBeingDragged) 0.25f else 1f },
                                contentAlignment = Alignment.Center,
                            ) {
                                when (item) {
                                    is PlacedApp -> {
                                        val app = uiState.appsByKey[item.componentKey]
                                        if (app != null) {
                                            AppIconTile(
                                                app = app,
                                                iconCache = iconCache,
                                                onClick = { onAppClick(app, null) },
                                                onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                                                onLongClick = { onHomeAppLongClick(app) },
                                                iconSize = iconSize,
                                                showLabel = showLabelsNow,
                                                onWallpaper = true,
                                                iconPackVersion = uiState.iconPackVersion,
                                                badgeCount = uiState.badgeCounts[app.packageName] ?: 0,
                                                badgeStyle = settings.badgeStyle,
                                                dragEnabled = !settings.lockHomeLayout,
                                                onHoldChange = { holding ->
                                                    dragController.isHoldingTile = holding
                                                },
                                                onDragStart = { pos ->
                                                    dragController.startDrag(
                                                        DragPayload.FromHomeApp(item, app),
                                                        pos,
                                                    )
                                                },
                                                onDragMove = { pos -> dragController.updatePointer(pos) },
                                                onDragEnd = onHomeDragEnd,
                                                onDragCancel = { dragController.cancel() },
                                            )
                                        }
                                    }

                                    is PlacedFolder -> {
                                        val folderApps = remember(item.appKeys, uiState.appsByKey) {
                                            item.appKeys.mapNotNull { uiState.appsByKey[it] }
                                        }
                                        val folderBadges = remember(folderApps, uiState.badgeCounts) {
                                            folderApps.sumOf { uiState.badgeCounts[it.packageName] ?: 0 }
                                        }
                                        FolderIconTile(
                                            folderId = item.id,
                                            folderName = item.name,
                                            apps = folderApps,
                                            iconCache = iconCache,
                                            onClick = { onFolderClick(item) },
                                            onLongClick = { onFolderLongClick(item) },
                                            iconSize = iconSize,
                                            showLabel = showLabelsNow,
                                            onWallpaper = true,
                                            iconPackVersion = uiState.iconPackVersion,
                                            badgeCount = folderBadges,
                                            badgeStyle = settings.badgeStyle,
                                            folderStyle = settings.folderStyle,
                                            dragEnabled = !settings.lockHomeLayout,
                                            onHoldChange = { holding ->
                                                dragController.isHoldingTile = holding
                                            },
                                            onDragStart = { pos ->
                                                dragController.startDrag(
                                                    DragPayload.FromHomeFolder(item, folderApps),
                                                    pos,
                                                )
                                            },
                                            onDragMove = { pos -> dragController.updatePointer(pos) },
                                            onDragEnd = onHomeDragEnd,
                                            onDragCancel = { dragController.cancel() },
                                        )
                                    }

                                    is PlacedWidgetStack -> {
                                        val isEditingThis = !settings.lockHomeLayout &&
                                            (editingWidgetStackId == "ALL" || editingWidgetStackId == item.id)
                                        WidgetStackCard(
                                            stack = item,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            editMode = isEditingThis,
                                            cellWidthPx = cellWPx,
                                            cellHeightPx = cellHPx,
                                            onEnterEditMode = {
                                                if (interactable && !settings.lockHomeLayout) {
                                                    onEnterWidgetEditMode(item.id)
                                                }
                                            },
                                            onWidgetInteraction = onWidgetEditInteraction,
                                            onHoldChange = { holding ->
                                                dragController.isHoldingTile = holding
                                            },
                                            onDragStart = { pos ->
                                                onWidgetEditInteraction()
                                                dragController.startDrag(
                                                    DragPayload.FromHomeWidget(item),
                                                    pos,
                                                )
                                            },
                                            onDragMove = { pos -> dragController.updatePointer(pos) },
                                            onDragEnd = onHomeDragEnd,
                                            onDragCancel = { dragController.cancel() },
                                            onAddToStack = { onAddWidgetToStack(item.id) },
                                            onResizeEdge = { dL, dT, dR, dB ->
                                                onWidgetEditInteraction()
                                                onResizeWidgetStackEdge(item.id, dL, dT, dR, dB)
                                            },
                                            onRemoveWidget = { widgetId ->
                                                onRemoveWidgetFromStack(item.id, widgetId)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            // Base fixa com indicadores + Dock deslizando 1:1 com o dedo ao ir/voltar das Notas (zero salto!)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val notesProgress = if (isNotesEnabled) {
                                (1f - (pagerState.currentPage + pagerState.currentPageOffsetFraction))
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            translationY = dockHeightPx * notesProgress
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (interactable && !isOnNotesPage) onOpenDrawer() },
                        )
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (totalPagerPages > 1) {
                        repeat(totalPagerPages) { idx ->
                            val active = pagerState.currentPage == idx
                            when {
                                idx == 0 && isNotesEnabled -> {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_edit),
                                        contentDescription = "Bloco de notas",
                                        tint = if (active) accentColor else Color.White.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .size(if (active) 13.dp else 11.dp),
                                    )
                                }

                                idx == defaultHomePagerIndex -> {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_home),
                                        contentDescription = "Página principal",
                                        tint = if (active) accentColor else Color.White.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .size(if (active) 13.dp else 11.dp),
                                    )
                                }

                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .size(if (active) 8.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(if (active) accentColor else Color.White.copy(alpha = 0.50f)),
                                    )
                                }
                            }
                        }
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_up),
                            contentDescription = "Abrir gaveta de aplicativos",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                val renderDock = !isOnNotesPage || pagerState.isScrollInProgress
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { sz -> if (sz.height > 0) dockHeightPx = sz.height }
                        .graphicsLayer {
                            val notesProgress = if (isNotesEnabled) {
                                (1f - (pagerState.currentPage + pagerState.currentPageOffsetFraction))
                                    .coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            translationY = size.height * notesProgress
                            alpha = (1f - notesProgress * 1.25f).coerceIn(0f, 1f)
                        },
                ) {
                    if (renderDock) {
                        HomeDockSection(
                            uiState = uiState,
                            dragController = dragController,
                            iconCache = iconCache,
                            draggedDockAppKey = draggedDockAppKey,
                            interactable = interactable && !isOnNotesPage,
                            onAppClick = onAppClick,
                            onDockAppLongClick = onDockAppLongClick,
                            onHomeDragEnd = onHomeDragEnd,
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(dockReserveDp),
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun HomeTopStatusBar(
    dragController: LauncherDragController,
    editingWidgetStackId: String?,
    hasUpdateAvailable: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onExitWidgetEditMode: () -> Unit,
    onUpdateBadgeClick: () -> Unit,
) {
    when {
        dragController.isDragging && !dragController.isDraggingFromDrawer -> {
            val highlighted = dragController.isOverRemoveZone
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .onGloballyPositioned { coords ->
                        dragController.removeZoneBounds = coords.boundsInRoot()
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        if (highlighted) Color(0xFFD32F2F).copy(alpha = 0.90f) else Color.Black.copy(alpha = 0.55f),
                    )
                    .border(
                        width = 1.2.dp,
                        color = if (highlighted) Color.White else Color.White.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = "Remover",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                    val isFromDock = dragController.payload is DragPayload.FromDockApp
                    val isFromWidget = dragController.payload is DragPayload.FromHomeWidget
                    Text(
                        text = when {
                            highlighted && isFromWidget -> "Solte para remover o widget"
                            highlighted && isFromDock -> "Solte para remover do Dock (fica na gaveta)"
                            highlighted -> "Solte para remover da Home (fica na gaveta)"
                            isFromWidget -> "Arraste aqui para remover o widget"
                            isFromDock -> "Arraste aqui para remover do Dock"
                            else -> "Arraste aqui para devolver à gaveta"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        dragController.isDraggingFromDrawer -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Solte em uma célula livre, em cima de outro app (pasta) ou no Dock",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }

        editingWidgetStackId == "ALL" -> {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Editando widgets",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(
                        onClick = onExitWidgetEditMode,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = onAccentColor,
                        ),
                    ) {
                        Text("Concluir")
                    }
                }
            }
        }

        editingWidgetStackId != null -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Text(
                        text = "Arraste o widget ou puxe as bordas",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        hasUpdateAvailable -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onUpdateBadgeClick),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                        Text(
                            text = "Nova versão disponível",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDragGridGuide(
    dragController: LauncherDragController,
    homeItems: List<com.fbarcellos.foxlauncher.data.model.HomeItem>,
    logicalPage: Int,
    cols: Int,
    rows: Int,
    cellW: Dp,
    cellH: Dp,
    iconSize: Dp,
    draggedHomeItemId: String?,
    accentColor: Color,
) {
    val hovered = dragController.hoveredCell
    val draggedWidget = (dragController.payload as? DragPayload.FromHomeWidget)?.stack

    if (draggedWidget != null && hovered != null) {
        val spanC = draggedWidget.spanCols.coerceIn(1, cols)
        val spanR = draggedWidget.spanRows.coerceIn(1, rows)
        val targetRow = (hovered.first - spanR / 2).coerceIn(0, (rows - spanR).coerceAtLeast(0))
        val targetCol = (hovered.second - spanC / 2).coerceIn(0, (cols - spanC).coerceAtLeast(0))
        val canPlace = HomeGridMath.isAreaFree(
            items = homeItems,
            page = logicalPage,
            row = targetRow,
            col = targetCol,
            spanCols = spanC,
            spanRows = spanR,
            gridCols = cols,
            gridRows = rows,
            ignoreId = draggedWidget.id,
        )
        Box(
            modifier = Modifier
                .offset(x = cellW * targetCol, y = cellH * targetRow)
                .width(cellW * spanC)
                .height(cellH * spanR)
                .padding(6.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    if (canPlace) accentColor.copy(alpha = 0.20f) else Color(0x44FF5252),
                )
                .border(
                    width = 2.dp,
                    color = if (canPlace) accentColor else Color(0xFFFF5252),
                    shape = RoundedCornerShape(24.dp),
                ),
        )
        return
    }

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val isHovered = hovered != null && hovered.first == r && hovered.second == c
            val occupant = HomeGridMath.itemAtCell(
                items = homeItems,
                page = logicalPage,
                row = r,
                col = c,
                ignoreId = draggedHomeItemId,
            )
            val willMergeToFolder = isHovered &&
                dragController.payload !is DragPayload.FromHomeFolder &&
                (occupant is PlacedApp || occupant is PlacedFolder)

            Box(
                modifier = Modifier
                    .offset(x = cellW * c, y = cellH * r)
                    .width(cellW)
                    .height(cellH),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    willMergeToFolder -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(iconSize + 10.dp)
                                    .clip(SquircleShape)
                                    .background(accentColor.copy(alpha = 0.22f))
                                    .border(1.8.dp, accentColor, SquircleShape),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (occupant is PlacedFolder) "+ Pasta" else "Criar pasta",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    isHovered -> {
                        Box(
                            modifier = Modifier
                                .size(iconSize + 8.dp)
                                .clip(SquircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(1.2.dp, Color.White.copy(alpha = 0.48f), SquircleShape),
                        )
                    }

                    occupant == null -> {
                        Box(
                            modifier = Modifier
                                .size(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.20f)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDockSection(
    uiState: LauncherUiState,
    dragController: LauncherDragController,
    iconCache: IconMemoryCache,
    draggedDockAppKey: String?,
    interactable: Boolean,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onDockAppLongClick: (AppInfo) -> Unit,
    onHomeDragEnd: () -> Unit,
) {
    val settings = uiState.settings
    val isDraggingFromDock = dragController.payload is DragPayload.FromDockApp
    val showAddDockSlot = dragController.isOverDock &&
        !isDraggingFromDock &&
        uiState.dockApps.size < LauncherPreferences.MAX_DOCK_APPS
    val dockSlotCount = uiState.dockApps.size + if (showAddDockSlot) 1 else 0
    val hoveredDockSlot = dragController.hoveredDockSlot(dockSlotCount)

    DockBar(
        dockApps = uiState.dockApps,
        iconCache = iconCache,
        badgeCounts = uiState.badgeCounts,
        badgeStyle = settings.badgeStyle,
        iconScalePercent = settings.iconScalePercent,
        iconPackVersion = uiState.iconPackVersion,
        draggedDockAppKey = draggedDockAppKey,
        isDropHighlighted = dragController.isOverDock,
        isDraggingFromDock = isDraggingFromDock,
        hoveredSlotIndex = hoveredDockSlot,
        lockHomeLayout = settings.lockHomeLayout,
        onBoundsChanged = { rect -> dragController.dockBounds = rect },
        onAppClick = { app, bounds -> if (interactable) onAppClick(app, bounds) },
        onAppLongClick = { if (interactable) onDockAppLongClick(it) },
        onHoldChange = { holding -> dragController.isHoldingTile = holding },
        onStartDragFromDock = { app, pos ->
            dragController.startDrag(DragPayload.FromDockApp(app), pos)
        },
        onDragMoveFromDock = { pos -> dragController.updatePointer(pos) },
        onDragEndFromDock = onHomeDragEnd,
        onDragCancelFromDock = { dragController.cancel() },
    )
}
