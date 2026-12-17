package com.fbarcellos.foxlauncher.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.FolderItem
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.components.DockBar
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import com.fbarcellos.foxlauncher.ui.components.WidgetCard
import com.fbarcellos.foxlauncher.ui.theme.FoxOrange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface HomeGridSlot {
    data class FolderSlot(val folder: FolderItem) : HomeGridSlot
    data class AppSlot(val app: AppInfo) : HomeGridSlot
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    iconCache: IconMemoryCache,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    widgetEditMode: Boolean,
    hasUpdateAvailable: Boolean,
    onOpenDrawer: () -> Unit,
    onExpandNotifications: () -> Unit,
    onOpenHomeMenu: () -> Unit,
    onOpenClock: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderLongClick: (FolderItem) -> Unit,
    onWidgetHeightChange: (Int, Int) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onExitWidgetEditMode: () -> Unit,
    onUpdateBadgeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    val layout = uiState.layout
    val scrollState = rememberScrollState()

    val gridSlots = remember(layout.folders, uiState.homeApps) {
        buildList {
            layout.folders.forEach { add(HomeGridSlot.FolderSlot(it)) }
            uiState.homeApps.forEach { add(HomeGridSlot.AppSlot(it)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var totalDragY = 0f
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragY = 0f
                        triggered = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        if (triggered) return@detectVerticalDragGestures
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
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onOpenHomeMenu,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Barra de edição de widgets quando ativa
            if (widgetEditMode) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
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
            } else if (hasUpdateAvailable) {
                // Pílula discreta no topo avisando de nova release no GitHub
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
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

            // Conteúdo principal da Home (Relógio + Widgets + Pastas/Atalhos)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (settings.showClock) {
                    HomeClockHeader(
                        onClick = onOpenClock,
                        modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
                    )
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Widgets reais via AppWidgetHost
                if (layout.widgets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        layout.widgets.forEach { widgetEntry ->
                            WidgetCard(
                                entry = widgetEntry,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                editMode = widgetEditMode,
                                onIncreaseHeight = { onWidgetHeightChange(widgetEntry.appWidgetId, 40) },
                                onDecreaseHeight = { onWidgetHeightChange(widgetEntry.appWidgetId, -40) },
                                onRemove = { onRemoveWidget(widgetEntry.appWidgetId) },
                            )
                        }
                    }
                }

                // Pastas e atalhos da tela inicial em grade sem nested lazy scroll
                if (gridSlots.isNotEmpty()) {
                    val cols = settings.gridColumns
                    val rows = remember(gridSlots, cols) { gridSlots.chunked(cols) }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowItems.forEach { slot ->
                                    when (slot) {
                                        is HomeGridSlot.FolderSlot -> {
                                            val folderApps = slot.folder.appKeys
                                                .mapNotNull { uiState.appsByKey[it] }
                                            FolderIconTile(
                                                folder = slot.folder,
                                                apps = folderApps,
                                                iconCache = iconCache,
                                                onClick = { onFolderClick(slot.folder) },
                                                onLongClick = { onFolderLongClick(slot.folder) },
                                                iconSize = if (cols >= 5) 48.dp else 54.dp,
                                                showLabel = settings.showAppLabelsOnHome,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }

                                        is HomeGridSlot.AppSlot -> {
                                            AppIconTile(
                                                app = slot.app,
                                                iconCache = iconCache,
                                                onClick = { onAppClick(slot.app) },
                                                onLongClick = { onAppLongClick(slot.app) },
                                                iconSize = if (cols >= 5) 48.dp else 54.dp,
                                                showLabel = settings.showAppLabelsOnHome,
                                                onWallpaper = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Indicador discreto para abrir a gaveta com toque ou deslize
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenDrawer,
                    )
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_up),
                    contentDescription = "Abrir gaveta de aplicativos",
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp),
                )
            }

            DockBar(
                dockApps = uiState.dockApps,
                iconCache = iconCache,
                onAppClick = onAppClick,
                onAppLongClick = onAppLongClick,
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
    val locale = remember { Locale("pt", "BR") }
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
            .padding(vertical = 8.dp),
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
