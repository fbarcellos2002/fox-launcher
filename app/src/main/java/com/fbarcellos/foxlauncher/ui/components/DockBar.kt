package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.BadgeStyle

@Composable
fun DockBar(
    dockApps: List<AppInfo>,
    iconCache: IconMemoryCache,
    badgeCounts: Map<String, Int>,
    badgeStyle: BadgeStyle,
    iconScalePercent: Int,
    iconPackVersion: Int,
    draggedDockAppKey: String?,
    isDropHighlighted: Boolean,
    isDraggingFromDock: Boolean,
    hoveredSlotIndex: Int?,
    onBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onHoldChange: (Boolean) -> Unit,
    onStartDragFromDock: (AppInfo, Offset) -> Unit,
    onDragMoveFromDock: (Offset) -> Unit,
    onDragEndFromDock: () -> Unit,
    onDragCancelFromDock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = LocalConfiguration.current
    val isCompactHeight = config.screenHeightDp < 540
    val baseDockSize = when {
        isCompactHeight -> 38.dp
        config.screenWidthDp < 360 -> 44.dp
        else -> 50.dp
    }
    val dockIconSize = (baseDockSize * (iconScalePercent / 100f)).coerceIn(30.dp, 58.dp)
    val dockVerticalPadding = if (isCompactHeight) 6.dp else 10.dp

    val willInsertWithSpace = isDropHighlighted &&
        !isDraggingFromDock &&
        dockApps.size < LauncherPreferences.MAX_DOCK_APPS
    val willReplaceFullDock = isDropHighlighted &&
        !isDraggingFromDock &&
        dockApps.size >= LauncherPreferences.MAX_DOCK_APPS

    val accent = MaterialTheme.colorScheme.primary
    val dividerColor = if (isDropHighlighted) accent else Color.White.copy(alpha = 0.22f)
    val dividerHeight = if (isDropHighlighted) 1.5.dp else 0.75.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Linha bem fina separando a barra fixa inferior da página da Home
        Box(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(dividerHeight)
                .clip(RoundedCornerShape(50))
                .background(dividerColor),
        )

        Row(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = dockVerticalPadding),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dockApps.isEmpty()) {
                Text(
                    text = if (isDropHighlighted) "Solte para fixar no Dock" else "Arraste ou segure um app para fixar no Dock",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            } else {
                dockApps.forEachIndexed { index, app ->
                    val isDraggingThis = draggedDockAppKey == app.componentKey
                    val showInsertBefore = willInsertWithSpace && hoveredSlotIndex == index
                    val isHoveredReplaceOrReorder = isDropHighlighted &&
                        hoveredSlotIndex == index &&
                        !isDraggingThis &&
                        (willReplaceFullDock || isDraggingFromDock)

                    // Marcador fino de inserção à esquerda quando há espaço (empurra os demais para o lado)
                    if (showInsertBefore) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp)
                                .width(3.dp)
                                .height(dockIconSize * 0.82f)
                                .clip(RoundedCornerShape(50))
                                .background(accent),
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(SquircleShape)
                                .then(
                                    if (isHoveredReplaceOrReorder) {
                                        Modifier
                                            .background(accent.copy(alpha = 0.22f))
                                            .border(1.8.dp, accent, SquircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIconTile(
                                app = app,
                                iconCache = iconCache,
                                onClick = { onAppClick(app) },
                                onLongClick = { onAppLongClick(app) },
                                iconSize = dockIconSize,
                                showLabel = false,
                                onWallpaper = true,
                                iconPackVersion = iconPackVersion,
                                badgeCount = badgeCounts[app.packageName] ?: 0,
                                badgeStyle = badgeStyle,
                                dragEnabled = true,
                                onHoldChange = onHoldChange,
                                onDragStart = { pos -> onStartDragFromDock(app, pos) },
                                onDragMove = onDragMoveFromDock,
                                onDragEnd = onDragEndFromDock,
                                onDragCancel = onDragCancelFromDock,
                                modifier = Modifier.alpha(if (isDraggingThis) 0.25f else 1f),
                            )
                        }
                    }
                }

                // Slot "+" discreto à direita quando há vaga livre (< 5) durante o arrasto
                if (willInsertWithSpace) {
                    val isHoveredAdd = hoveredSlotIndex == dockApps.size
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dockIconSize)
                                .clip(SquircleShape)
                                .background(
                                    if (isHoveredAdd) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f),
                                )
                                .border(
                                    width = if (isHoveredAdd) 1.8.dp else 1.dp,
                                    color = if (isHoveredAdd) accent else Color.White.copy(alpha = 0.35f),
                                    shape = SquircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = "Adicionar ao Dock",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
