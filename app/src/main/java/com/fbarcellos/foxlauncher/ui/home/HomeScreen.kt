package com.fbarcellos.foxlauncher.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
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
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.components.DockBar
import com.fbarcellos.foxlauncher.ui.components.DragPayload
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import com.fbarcellos.foxlauncher.ui.components.LauncherDragController
import com.fbarcellos.foxlauncher.ui.components.SquircleShape
import com.fbarcellos.foxlauncher.ui.components.WidgetStackCard
import com.fbarcellos.foxlauncher.ui.notes.NotesSidePage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    onExpandNotifications: () -> Unit,
    onDoubleTapEmptySpace: () -> Unit,
    onOpenHomeMenu: () -> Unit,
    onOpenClock: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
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
    onCreateTaskList: (onCreated: (String) -> Unit) -> Unit,
    onRenameTaskList: (String, String) -> Unit,
    onToggleTaskListPin: (String) -> Unit,
    onDeleteTaskList: (String) -> Unit,
    onAddTaskToList: (String?, String, (String) -> Unit) -> Unit,
    onToggleTaskInList: (String, String) -> Unit,
    onDeleteTaskInList: (String, String) -> Unit,
    onClearCompletedTasksInList: (String) -> Unit,
    onExportNote: (QuickNote, NoteExportFormat) -> Unit,
    onPrintNote: (QuickNote) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    val layout = uiState.layout
    val hasLeftPage = settings.leftPageMode != LeftPageMode.OFF
    val mainPagerIndex = if (hasLeftPage) 1 else 0
    val totalPagerPages = layout.pageCount.coerceAtLeast(1) + if (hasLeftPage) 1 else 0
    val isOnNotesPage = settings.leftPageMode == LeftPageMode.NOTES && pagerState.currentPage == 0
    val minDraggablePagerIndex = if (settings.leftPageMode == LeftPageMode.NOTES) 1 else 0
    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary

    dragController.gridColumns = settings.gridColumns
    dragController.gridRows = settings.homeRows

    // Troca automática de página quando o dedo encosta na borda durante o arrasto
    LaunchedEffect(dragController.edgeDirection, dragController.isDragging, totalPagerPages, minDraggablePagerIndex) {
        val dir = dragController.edgeDirection
        if (!dragController.isDragging || dir == 0) return@LaunchedEffect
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

    val draggedHomeItemId = when (val p = dragController.payload) {
        is DragPayload.FromHomeApp -> p.item.id
        is DragPayload.FromHomeFolder -> p.item.id
        is DragPayload.FromHomeWidget -> p.stack.id
        else -> null
    }
    val draggedDockAppKey = (dragController.payload as? DragPayload.FromDockApp)?.app?.componentKey

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(dragController.isInteractingWithTile, interactable, isOnNotesPage) {
                var totalDragY = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragY = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (!interactable || isOnNotesPage || dragController.isInteractingWithTile || triggered) {
                            return@detectVerticalDragGestures
                        }
                        totalDragY += dragAmount
                        if (totalDragY < -85f) {
                            triggered = true
                            onOpenDrawer()
                        } else if (totalDragY > 95f) {
                            triggered = true
                            onExpandNotifications()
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
            // Barra superior dinâmica: Zona de remover ao arrastar / Modo edição de widgets / Badge de update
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
                                    text = "Nova versão do Fox",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // Pager Multipágina da Tela Inicial (inclui Bloco de Notas ou Página Extra à esquerda!)
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !dragController.isInteractingWithTile,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pagerIndex ->
                val logicalPage = pagerIndex - mainPagerIndex

                if (logicalPage == -1 && settings.leftPageMode == LeftPageMode.NOTES) {
                    NotesSidePage(
                        notes = layout.notes,
                        taskLists = layout.taskLists,
                        onCreateNote = onCreateNote,
                        onUpdateNote = onUpdateNote,
                        onToggleNotePin = onToggleNotePin,
                        onDeleteNote = onDeleteNote,
                        onCreateTaskList = onCreateTaskList,
                        onRenameTaskList = onRenameTaskList,
                        onToggleTaskListPin = onToggleTaskListPin,
                        onDeleteTaskList = onDeleteTaskList,
                        onAddTaskToList = onAddTaskToList,
                        onToggleTaskInList = onToggleTaskInList,
                        onDeleteTaskInList = onDeleteTaskInList,
                        onClearCompletedTasksInList = onClearCompletedTasksInList,
                        onExportNote = onExportNote,
                        onPrintNote = onPrintNote,
                    )
                    return@HorizontalPager
                }

                val pageItems = remember(layout.homeItems, logicalPage) {
                    layout.homeItems.filter { it.page == logicalPage }
                }

                Box(modifier = Modifier.fillMaxSize()) {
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
                                    onDoubleTap = {
                                        if (interactable && !dragController.isInteractingWithTile) {
                                            if (editingWidgetStackId != null) {
                                                onExitWidgetEditMode()
                                            } else {
                                                onDoubleTapEmptySpace()
                                            }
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
                            .padding(horizontal = 12.dp),
                    ) {
                        // Relógio limpo no topo da Página Principal (logicalPage == 0)
                        if (logicalPage == 0 && settings.showClock) {
                            HomeClockHeader(
                                onClick = { if (interactable) onOpenClock() },
                                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                            )
                        } else {
                            Spacer(modifier = Modifier.height(10.dp))
                        }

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
                            val iconSize = if (showLabelsNow) {
                                (minCellSide * 0.58f).coerceIn(32.dp, 56.dp)
                            } else {
                                (minCellSide * 0.68f).coerceIn(34.dp, 60.dp)
                            }

                            // Guia discreto de alinhamento durante o arrasto (sem quadrados nas células vazias)
                            if (dragController.isDragging && pagerIndex == pagerState.currentPage) {
                                val hovered = dragController.hoveredCell
                                val draggedWidget = (dragController.payload as? DragPayload.FromHomeWidget)?.stack

                                if (draggedWidget != null && hovered != null) {
                                    val spanC = draggedWidget.spanCols.coerceIn(1, cols)
                                    val spanR = draggedWidget.spanRows.coerceIn(1, rows)
                                    val targetRow = (hovered.first - spanR / 2).coerceIn(0, (rows - spanR).coerceAtLeast(0))
                                    val targetCol = (hovered.second - spanC / 2).coerceIn(0, (cols - spanC).coerceAtLeast(0))
                                    val canPlace = HomeGridMath.isAreaFree(
                                        items = layout.homeItems,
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
                                } else {
                                    for (r in 0 until rows) {
                                        for (c in 0 until cols) {
                                            val isHovered = hovered != null && hovered.first == r && hovered.second == c
                                            val occupant = HomeGridMath.itemAtCell(
                                                items = layout.homeItems,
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
                                    .alpha(if (isBeingDragged) 0.25f else 1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                when (item) {
                                    is PlacedApp -> {
                                        val app = uiState.appsByKey[item.componentKey]
                                        if (app != null) {
                                            AppIconTile(
                                                app = app,
                                                iconCache = iconCache,
                                                onClick = { onAppClick(app) },
                                                onLongClick = { onHomeAppLongClick(app) },
                                                iconSize = iconSize,
                                                showLabel = showLabelsNow,
                                                onWallpaper = true,
                                                themed = settings.themedHomeIcons,
                                                iconPackVersion = uiState.iconPackVersion,
                                                badgeCount = uiState.badgeCounts[app.packageName] ?: 0,
                                                badgeStyle = settings.badgeStyle,
                                                dragEnabled = true,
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
                                            themed = settings.themedHomeIcons,
                                            iconPackVersion = uiState.iconPackVersion,
                                            badgeCount = folderBadges,
                                            badgeStyle = settings.badgeStyle,
                                            dragEnabled = true,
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
                                        val isEditingThis = editingWidgetStackId == "ALL" || editingWidgetStackId == item.id
                                        WidgetStackCard(
                                            stack = item,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            editMode = isEditingThis,
                                            cellWidthPx = cellWPx,
                                            cellHeightPx = cellHPx,
                                            onEnterEditMode = {
                                                if (interactable) onEnterWidgetEditMode(item.id)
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

            // Indicadores de página estilo One UI (ícone de notas à esquerda se ativo + casinha na página principal)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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
                            idx == 0 && settings.leftPageMode == LeftPageMode.NOTES -> {
                                Icon(
                                    painter = painterResource(R.drawable.ic_edit),
                                    contentDescription = "Bloco de notas",
                                    tint = if (active) accentColor else Color.White.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(if (active) 13.dp else 11.dp),
                                )
                            }

                            idx == mainPagerIndex -> {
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

            if (!isOnNotesPage) {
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
                    themedIcons = settings.themedHomeIcons,
                    iconPackVersion = uiState.iconPackVersion,
                    draggedDockAppKey = draggedDockAppKey,
                    isDropHighlighted = dragController.isOverDock,
                    isDraggingFromDock = isDraggingFromDock,
                    hoveredSlotIndex = hoveredDockSlot,
                    onBoundsChanged = { rect -> dragController.dockBounds = rect },
                    onAppClick = { if (interactable) onAppClick(it) },
                    onAppLongClick = { if (interactable) onDockAppLongClick(it) },
                    onHoldChange = { holding -> dragController.isHoldingTile = holding },
                    onStartDragFromDock = { app, pos ->
                        dragController.startDrag(DragPayload.FromDockApp(app), pos)
                    },
                    onDragMoveFromDock = { pos -> dragController.updatePointer(pos) },
                    onDragEndFromDock = onHomeDragEnd,
                    onDragCancelFromDock = { dragController.cancel() },
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

private val ClockTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.55f),
    offset = Offset(0f, 2f),
    blurRadius = 8f,
)

@Composable
private fun HomeClockHeader(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscapeOrLowHeight = config.screenWidthDp > config.screenHeightDp || config.screenHeightDp < 540
    val isCompactPortrait = !isLandscapeOrLowHeight && (config.screenHeightDp < 700 || config.screenWidthDp < 360)
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMillis = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val is24Hour = DateFormat.is24HourFormat(context)
    val locale = remember { Locale.forLanguageTag("pt-BR") }
    val timeText = remember(nowMillis, is24Hour) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, locale).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis) {
        val raw = SimpleDateFormat("EEEE, d 'de' MMM", locale).format(Date(nowMillis))
        raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        if (isLandscapeOrLowHeight) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineMedium.copy(shadow = ClockTextShadow),
                    fontWeight = FontWeight.Light,
                    color = Color.White,
                )
                Text(
                    text = "•",
                    color = Color.White.copy(alpha = 0.7f),
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = ClockTextShadow),
                    color = Color.White.copy(alpha = 0.90f),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onClick)
                    .padding(horizontal = 24.dp, vertical = if (isCompactPortrait) 2.dp else 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (isCompactPortrait) 44.sp else 56.sp,
                        lineHeight = if (isCompactPortrait) 48.sp else 62.sp,
                        shadow = ClockTextShadow,
                    ),
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = if (isCompactPortrait) 14.sp else 16.sp,
                        shadow = ClockTextShadow,
                    ),
                    color = Color.White.copy(alpha = 0.90f),
                )
            }
        }
    }
}
