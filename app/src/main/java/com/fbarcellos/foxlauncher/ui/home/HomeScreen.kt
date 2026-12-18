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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.HomeGridMath
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.components.DockBar
import com.fbarcellos.foxlauncher.ui.components.DragPayload
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import com.fbarcellos.foxlauncher.ui.components.LauncherDragController
import com.fbarcellos.foxlauncher.ui.components.SquircleShape
import com.fbarcellos.foxlauncher.ui.components.WidgetStackCard
import com.fbarcellos.foxlauncher.ui.theme.FoxOrange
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
    widgetEditMode: Boolean,
    hasUpdateAvailable: Boolean,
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
    onResizeWidgetStack: (String, Int, Int) -> Unit,
    onMoveWidgetStack: (String, Int, Int, Int) -> Unit,
    onRemoveWidgetFromStack: (String, Int) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onUpdateBadgeClick: () -> Unit,
    onHomeDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    val layout = uiState.layout
    val pageCount = layout.pageCount.coerceAtLeast(1)

    dragController.gridColumns = settings.gridColumns
    dragController.gridRows = settings.homeRows

    // Troca automática de página quando o dedo encosta na borda durante o arrasto
    LaunchedEffect(dragController.edgeDirection, dragController.isDragging, pageCount) {
        val dir = dragController.edgeDirection
        if (!dragController.isDragging || dir == 0) return@LaunchedEffect
        delay(550L)
        if (dir < 0 && pagerState.currentPage > 0) {
            pagerState.animateScrollToPage(pagerState.currentPage - 1)
        } else if (dir > 0) {
            if (pagerState.currentPage + 1 < pageCount) {
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            } else if (pageCount < LauncherPreferences.MAX_HOME_PAGES) {
                onAddPage()
                delay(120L)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    val draggedHomeItemId = when (val p = dragController.payload) {
        is DragPayload.FromHomeApp -> p.item.id
        is DragPayload.FromHomeFolder -> p.item.id
        else -> null
    }
    val draggedDockAppKey = (dragController.payload as? DragPayload.FromDockApp)?.app?.componentKey

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(dragController.isInteractingWithTile) {
                var totalDragY = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragY = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragController.isInteractingWithTile || triggered) return@detectVerticalDragGestures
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
                .statusBarsPadding(),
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
                            Text(
                                text = when {
                                    highlighted && isFromDock -> "Solte para remover do Dock (fica na gaveta)"
                                    highlighted -> "Solte para remover da Home (fica na gaveta)"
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

                widgetEditMode -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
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
                                    containerColor = FoxOrange,
                                    contentColor = Color.White,
                                ),
                            ) {
                                Text("Concluir")
                            }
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
                                        .background(FoxOrange),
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

            // Pager Multipágina da Tela Inicial
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !dragController.isInteractingWithTile,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { pageIndex ->
                val pageItems = remember(layout.homeItems, pageIndex) {
                    layout.homeItems.filter { it.page == pageIndex }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Camada irmã de fundo: só recebe toques em áreas REALMENTE vazias da Home!
                    // Nunca intercepta segurar/arrastar sobre ícones, pastas ou widgets.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (!dragController.isInteractingWithTile) {
                                            onDoubleTapEmptySpace()
                                        }
                                    },
                                    onLongPress = {
                                        if (!dragController.isInteractingWithTile) {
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
                    // Relógio limpo no topo da Página 0 (página principal)
                    if (pageIndex == 0 && settings.showClock) {
                        HomeClockHeader(
                            onClick = onOpenClock,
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
                                if (pageIndex == pagerState.currentPage) {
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
                        val iconSize = if (cols >= 5) 48.dp else 54.dp

                        // Guia discreto de alinhamento durante o arrasto (sem quadrados nas células vazias)
                        if (dragController.isDragging && pageIndex == pagerState.currentPage) {
                            val hovered = dragController.hoveredCell
                            for (r in 0 until rows) {
                                for (c in 0 until cols) {
                                    val isHovered = hovered != null && hovered.first == r && hovered.second == c
                                    val occupant = HomeGridMath.itemAtCell(
                                        items = layout.homeItems,
                                        page = pageIndex,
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
                                                            .background(FoxOrange.copy(alpha = 0.22f))
                                                            .border(1.8.dp, FoxOrange, SquircleShape),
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
                                                // Ponto ultradiscreto marcando o alinhamento sem poluir o papel de parede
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
                                                showLabel = settings.showAppLabelsOnHome,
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
                                        val folderApps = item.appKeys.mapNotNull { uiState.appsByKey[it] }
                                        val folderBadges = folderApps.sumOf { uiState.badgeCounts[it.packageName] ?: 0 }
                                        FolderIconTile(
                                            folderId = item.id,
                                            folderName = item.name,
                                            apps = folderApps,
                                            iconCache = iconCache,
                                            onClick = { onFolderClick(item) },
                                            onLongClick = { onFolderLongClick(item) },
                                            iconSize = iconSize,
                                            showLabel = settings.showAppLabelsOnHome,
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
                                        WidgetStackCard(
                                            stack = item,
                                            appWidgetHost = appWidgetHost,
                                            appWidgetManager = appWidgetManager,
                                            editMode = widgetEditMode,
                                            gridColumns = cols,
                                            gridRows = rows,
                                            onAddToStack = { onAddWidgetToStack(item.id) },
                                            onResize = { dCols, dRows ->
                                                onResizeWidgetStack(item.id, dCols, dRows)
                                            },
                                            onMove = { dPage, dRow, dCol ->
                                                onMoveWidgetStack(item.id, dPage, dRow, dCol)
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

            // Indicadores de página estilo One UI (casinha para página principal + pontos) + seta da gaveta
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenDrawer,
                    )
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pageCount > 1) {
                    repeat(pageCount) { idx ->
                        val active = pagerState.currentPage == idx
                        if (idx == 0) {
                            Icon(
                                painter = painterResource(R.drawable.ic_home),
                                contentDescription = "Página principal",
                                tint = if (active) FoxOrange else Color.White.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (active) 13.dp else 11.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(if (active) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) FoxOrange else Color.White.copy(alpha = 0.50f)),
                            )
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
                onAppClick = onAppClick,
                onAppLongClick = onDockAppLongClick,
                onHoldChange = { holding -> dragController.isHoldingTile = holding },
                onStartDragFromDock = { app, pos ->
                    dragController.startDrag(DragPayload.FromDockApp(app), pos)
                },
                onDragMoveFromDock = { pos -> dragController.updatePointer(pos) },
                onDragEndFromDock = onHomeDragEnd,
                onDragCancelFromDock = { dragController.cancel() },
            )
        }
    }
}

@Composable
private fun HomeClockHeader(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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

    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 2f),
        blurRadius = 8f,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = timeText,
            style = MaterialTheme.typography.displayLarge.copy(shadow = textShadow),
            color = Color.White,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium.copy(shadow = textShadow),
            color = Color.White.copy(alpha = 0.90f),
        )
    }
}
