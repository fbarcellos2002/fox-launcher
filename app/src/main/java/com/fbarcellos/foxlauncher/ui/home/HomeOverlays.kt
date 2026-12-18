package com.fbarcellos.foxlauncher.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.FolderStyle
import com.fbarcellos.foxlauncher.ui.components.DragPayload
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import com.fbarcellos.foxlauncher.ui.components.LauncherDragController
import com.fbarcellos.foxlauncher.ui.components.SquircleAppIcon
import kotlin.math.roundToInt

/**
 * Ícone flutuante que acompanha o dedo durante qualquer Drag-and-Drop
 * (da Gaveta para a Home, dentro da Home ou a partir do Dock).
 */
@Composable
fun DragPreviewOverlay(
    dragController: LauncherDragController,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
    folderStyle: FolderStyle = FolderStyle.TRANSLUCENT,
) {
    val activeDrag = dragController.payload ?: return
    val density = LocalDensity.current
    val iconHalfPx = with(density) { 30.dp.toPx() }

    // Lê pointerInRoot exclusivamente na fase de layout (offset lambda) -> 0 recomposições por frame!
    Box(
        modifier = Modifier
            .offset {
                val pos = dragController.pointerInRoot
                IntOffset(
                    x = (pos.x - iconHalfPx).roundToInt(),
                    y = (pos.y - iconHalfPx * 1.45f).roundToInt(),
                )
            }
            .graphicsLayer {
                scaleX = 1.12f
                scaleY = 1.12f
            },
    ) {
        when (activeDrag) {
            is DragPayload.FromHomeWidget -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_widgets),
                            contentDescription = "Movendo widget",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Widget ${activeDrag.stack.spanCols}x${activeDrag.stack.spanRows}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            is DragPayload.FromHomeFolder -> {
                FolderIconTile(
                    folderId = activeDrag.item.id,
                    folderName = activeDrag.item.name,
                    apps = activeDrag.previewApps,
                    iconCache = iconCache,
                    onClick = {},
                    onLongClick = {},
                    iconSize = 60.dp,
                    showLabel = false,
                    iconPackVersion = iconPackVersion,
                    folderStyle = folderStyle,
                )
            }

            is DragPayload.FromDrawer,
            is DragPayload.FromHomeApp,
            is DragPayload.FromDockApp,
            -> {
                val app = when (activeDrag) {
                    is DragPayload.FromDrawer -> activeDrag.app
                    is DragPayload.FromHomeApp -> activeDrag.app
                    is DragPayload.FromDockApp -> activeDrag.app
                    else -> return@Box
                }
                SquircleAppIcon(
                    app = app,
                    iconCache = iconCache,
                    size = 60.dp,
                    iconPackVersion = iconPackVersion,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeQuickMenuSheet(
    hasWidgets: Boolean,
    canRemoveCurrentPage: Boolean,
    isDefaultLauncher: Boolean,
    isHomeLayoutLocked: Boolean,
    onSetDefaultLauncher: () -> Unit,
    onAddWidget: () -> Unit,
    onEditWidgets: () -> Unit,
    onOpenPageManager: () -> Unit,
    onToggleLockHomeLayout: () -> Unit,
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
                if (!isHomeLayoutLocked) {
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
                    iconRes = R.drawable.ic_home,
                    label = "Páginas",
                    onClick = onOpenPageManager,
                    modifier = Modifier.weight(1f),
                )
                QuickMenuTile(
                    iconRes = R.drawable.ic_lock,
                    label = if (isHomeLayoutLocked) "Destravar" else "Travar",
                    onClick = onToggleLockHomeLayout,
                    modifier = Modifier.weight(1f),
                )
                if (!isHomeLayoutLocked) {
                    QuickMenuTile(
                        iconRes = R.drawable.ic_add,
                        label = "Nova pág.",
                        onClick = onAddPage,
                        modifier = Modifier.weight(1f),
                    )
                    if (canRemoveCurrentPage) {
                        QuickMenuTile(
                            iconRes = R.drawable.ic_delete,
                            label = "Remover",
                            onClick = onRemoveCurrentPage,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (!isDefaultLauncher) {
                QuickMenuTile(
                    iconRes = R.drawable.ic_home,
                    label = "Definir Fox Launcher como padrão",
                    onClick = onSetDefaultLauncher,
                    modifier = Modifier.fillMaxWidth(),
                )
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
        contentColor = MaterialTheme.colorScheme.onSurface,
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
