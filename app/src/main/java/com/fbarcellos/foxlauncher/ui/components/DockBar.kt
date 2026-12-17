package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.ui.theme.FoxOrange

@Composable
fun DockBar(
    dockApps: List<AppInfo>,
    iconCache: IconMemoryCache,
    badgeCounts: Map<String, Int>,
    badgeStyle: BadgeStyle,
    themedIcons: Boolean,
    iconPackVersion: Int,
    draggedDockAppKey: String?,
    isDropHighlighted: Boolean,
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
    val dividerColor = if (isDropHighlighted) FoxOrange else Color.White.copy(alpha = 0.24f)
    val dividerHeight = if (isDropHighlighted) 2.dp else 0.75.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInRoot()) },
    ) {
        // Linha fina separando a barra fixa inferior da página da Home
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(dividerHeight)
                .clip(RoundedCornerShape(50))
                .background(dividerColor),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isDropHighlighted) {
                        Modifier.background(FoxOrange.copy(alpha = 0.14f))
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                dockApps.forEach { app ->
                    val isDraggingThis = draggedDockAppKey == app.componentKey
                    AppIconTile(
                        app = app,
                        iconCache = iconCache,
                        onClick = { onAppClick(app) },
                        onLongClick = { onAppLongClick(app) },
                        iconSize = 52.dp,
                        showLabel = false,
                        onWallpaper = true,
                        themed = themedIcons,
                        iconPackVersion = iconPackVersion,
                        badgeCount = badgeCounts[app.packageName] ?: 0,
                        badgeStyle = badgeStyle,
                        dragEnabled = true,
                        onHoldChange = onHoldChange,
                        onDragStart = { pos -> onStartDragFromDock(app, pos) },
                        onDragMove = onDragMoveFromDock,
                        onDragEnd = onDragEndFromDock,
                        onDragCancel = onDragCancelFromDock,
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (isDraggingThis) 0.25f else 1f),
                    )
                }
            }
        }
    }
}
