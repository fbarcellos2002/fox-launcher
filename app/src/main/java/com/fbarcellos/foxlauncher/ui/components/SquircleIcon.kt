package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.data.model.FolderStyle
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Quadrado com bordas arredondadas proporcional ao tamanho do ícone.
 */
val SquircleShape = RoundedCornerShape(percent = 24)
private val TileContainerShape = RoundedCornerShape(16.dp)
private val BadgePillShape = RoundedCornerShape(50)
private val TileLabelShadow = Shadow(
    color = Color.Black.copy(alpha = 0.65f),
    offset = Offset(0f, 1.5f),
    blurRadius = 4f,
)

@Composable
fun SquircleAppIcon(
    app: AppInfo,
    iconCache: IconMemoryCache,
    size: Dp = 54.dp,
    iconPackVersion: Int = 0,
    badgeCount: Int = 0,
    badgeStyle: BadgeStyle = BadgeStyle.OFF,
    modifier: Modifier = Modifier,
) {
    // Fast-path sem coroutine nem alocação de string quando o ícone já está no LruCache
    var iconBitmap by remember(app.componentKey, iconPackVersion) {
        mutableStateOf(
            iconCache.getCached(
                componentKey = app.componentKey,
                packVersion = iconPackVersion,
            ),
        )
    }

    if (iconBitmap == null) {
        LaunchedEffect(app.componentKey, iconPackVersion) {
            iconBitmap = iconCache.loadIcon(
                componentKey = app.componentKey,
                packageName = app.packageName,
                activityName = app.activityName,
                packVersion = iconPackVersion,
            )
        }
    }

    Box(modifier = modifier.size(size)) {
        val bitmap = iconBitmap
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(SquircleShape)
                .then(
                    if (bitmap == null) {
                        Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = app.label.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        NotificationBadge(
            count = badgeCount,
            style = badgeStyle,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 3.dp, y = (-3).dp),
        )
    }
}

@Composable
fun NotificationBadge(
    count: Int,
    style: BadgeStyle,
    modifier: Modifier = Modifier,
) {
    if (count <= 0 || style == BadgeStyle.OFF) return

    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary

    when (style) {
        BadgeStyle.OFF -> Unit
        BadgeStyle.DOT -> {
            Box(
                modifier = modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .border(1.5.dp, Color.White, CircleShape),
            )
        }

        BadgeStyle.COUNT -> {
            val label = if (count > 99) "99+" else count.toString()
            Box(
                modifier = modifier
                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .clip(BadgePillShape)
                    .background(accentColor)
                    .border(1.2.dp, Color.White, BadgePillShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = onAccentColor,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Gesto inteligente unificado:
 * - Toque curto -> onClick
 * - Deslizar imediato -> não consome (deixa LazyVerticalGrid / HorizontalPager rolar liso!)
 * - Segurar ~320ms e soltar sem arrastar -> onLongClick (menu de atalhos/ações)
 * - Segurar ~320ms e arrastar -> consome imediatamente e inicia Drag-and-Drop contínuo!
 */
@Composable
fun Modifier.draggableTileGesture(
    key: Any,
    dragEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onHoldChange: (Boolean) -> Unit = {},
    onDragStart: (Offset) -> Unit = {},
    onDragMove: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
): Modifier {
    val haptic = LocalHapticFeedback.current
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnHoldChange by rememberUpdatedState(onHoldChange)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentDragEnabled by rememberUpdatedState(dragEnabled)

    var itemTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
    var isHoldingVisual by remember { mutableStateOf(false) }

    return this
        .graphicsLayer {
            val s = if (isHoldingVisual) 0.92f else 1f
            scaleX = s
            scaleY = s
        }
        .then(
            if (dragEnabled) {
                Modifier.onGloballyPositioned { coords ->
                    itemTopLeftInRoot = coords.positionInRoot()
                }
            } else {
                Modifier
            },
        )
        .pointerInput(key) {
            val touchSlop = viewConfiguration.touchSlop
            val longPressMs = 320L

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerId = down.id
                val downPos = down.position
                var movedBeforeLongPress = false
                var upBeforeLongPress = false

                // Fase 1: aguarda tempo de toque longo ou toque curto / scroll
                withTimeoutOrNull(longPressMs) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            upBeforeLongPress = true
                            break
                        }
                        if ((change.position - downPos).getDistance() > touchSlop) {
                            movedBeforeLongPress = true
                            break
                        }
                    }
                }

                if (upBeforeLongPress) {
                    if (!movedBeforeLongPress) {
                        currentOnClick()
                    }
                    return@awaitEachGesture
                }
                if (movedBeforeLongPress) {
                    // Usuário estava rolando lista/pager: não interfere!
                    return@awaitEachGesture
                }

                // Fase 2: toque longo atingido! Consome todos os eventos a partir daqui.
                down.consume()
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                isHoldingVisual = true
                currentOnHoldChange(true)

                try {
                    if (!currentDragEnabled) {
                        currentOnLongClick()
                        return@awaitEachGesture
                    }

                    var startedDragging = false
                    val dragAnchor = downPos
                    val dragStartThreshold = (touchSlop * 0.45f).coerceAtLeast(6f)

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == pointerId }
                        if (change == null) {
                            if (startedDragging) currentOnDragCancel()
                            break
                        }

                        change.consume()

                        if (!change.pressed) {
                            if (startedDragging) {
                                currentOnDragEnd()
                            } else {
                                currentOnLongClick()
                            }
                            break
                        }

                        val dist = (change.position - dragAnchor).getDistance()
                        if (!startedDragging && dist >= dragStartThreshold) {
                            startedDragging = true
                            isHoldingVisual = false
                            currentOnDragStart(itemTopLeftInRoot + change.position)
                        } else if (startedDragging) {
                            currentOnDragMove(itemTopLeftInRoot + change.position)
                        }
                    }
                } finally {
                    isHoldingVisual = false
                    currentOnHoldChange(false)
                }
            }
        }
}

@Composable
fun AppIconTile(
    app: AppInfo,
    iconCache: IconMemoryCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickWithBounds: ((Rect?) -> Unit)? = null,
    iconSize: Dp = 54.dp,
    showLabel: Boolean = true,
    onWallpaper: Boolean = false,
    iconPackVersion: Int = 0,
    badgeCount: Int = 0,
    badgeStyle: BadgeStyle = BadgeStyle.OFF,
    dragEnabled: Boolean = false,
    onHoldChange: (Boolean) -> Unit = {},
    onDragStart: (Offset) -> Unit = {},
    onDragMove: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
) {
    val labelColor = if (onWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val baseLabelStyle = MaterialTheme.typography.labelSmall
    val labelStyle = remember(baseLabelStyle, onWallpaper) {
        if (onWallpaper) baseLabelStyle.copy(shadow = TileLabelShadow) else baseLabelStyle
    }
    var iconBoundsInWindow by remember { mutableStateOf<Rect?>(null) }

    Column(
        modifier = modifier
            .clip(TileContainerShape)
            .draggableTileGesture(
                key = app.componentKey,
                dragEnabled = dragEnabled,
                onClick = {
                    if (onClickWithBounds != null) {
                        onClickWithBounds(iconBoundsInWindow)
                    } else {
                        onClick()
                    }
                },
                onLongClick = onLongClick,
                onHoldChange = onHoldChange,
                onDragStart = onDragStart,
                onDragMove = onDragMove,
                onDragEnd = onDragEnd,
                onDragCancel = onDragCancel,
            )
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SquircleAppIcon(
            app = app,
            iconCache = iconCache,
            size = iconSize,
            iconPackVersion = iconPackVersion,
            badgeCount = badgeCount,
            badgeStyle = badgeStyle,
            modifier = if (onClickWithBounds != null) {
                Modifier.onGloballyPositioned { coords ->
                    iconBoundsInWindow = coords.boundsInWindow()
                }
            } else {
                Modifier
            },
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = app.label,
                style = labelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun FolderIconTile(
    folderId: String,
    folderName: String,
    apps: List<AppInfo>,
    iconCache: IconMemoryCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 54.dp,
    showLabel: Boolean = true,
    onWallpaper: Boolean = true,
    iconPackVersion: Int = 0,
    badgeCount: Int = 0,
    badgeStyle: BadgeStyle = BadgeStyle.OFF,
    folderStyle: FolderStyle = FolderStyle.TRANSLUCENT,
    dragEnabled: Boolean = false,
    onHoldChange: (Boolean) -> Unit = {},
    onDragStart: (Offset) -> Unit = {},
    onDragMove: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
) {
    val previewApps = remember(apps) { apps.take(4) }
    val labelColor = if (onWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val baseLabelStyle = MaterialTheme.typography.labelSmall
    val labelStyle = remember(baseLabelStyle, onWallpaper) {
        if (onWallpaper) baseLabelStyle.copy(shadow = TileLabelShadow) else baseLabelStyle
    }
    val folderBg = when (folderStyle) {
        FolderStyle.TRANSLUCENT -> if (onWallpaper) {
            Color.White.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        }
        FolderStyle.ACCENT_TINT -> MaterialTheme.colorScheme.primary.copy(alpha = if (onWallpaper) 0.34f else 0.22f)
        FolderStyle.DARK_GLASS -> Color.Black.copy(alpha = if (onWallpaper) 0.48f else 0.32f)
        FolderStyle.SOLID_SURFACE -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    }
    val folderBorderColor = when (folderStyle) {
        FolderStyle.TRANSLUCENT -> Color.Transparent
        FolderStyle.ACCENT_TINT -> MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)
        FolderStyle.DARK_GLASS -> Color.White.copy(alpha = 0.18f)
        FolderStyle.SOLID_SURFACE -> MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
    }

    Column(
        modifier = modifier
            .clip(TileContainerShape)
            .draggableTileGesture(
                key = folderId,
                dragEnabled = dragEnabled,
                onClick = onClick,
                onLongClick = onLongClick,
                onHoldChange = onHoldChange,
                onDragStart = onDragStart,
                onDragMove = onDragMove,
                onDragEnd = onDragEnd,
                onDragCancel = onDragCancel,
            )
            .padding(vertical = 4.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(iconSize)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(SquircleShape)
                    .background(folderBg)
                    .then(
                        if (folderBorderColor != Color.Transparent) {
                            Modifier.border(1.dp, folderBorderColor, SquircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MiniFolderSlot(previewApps.getOrNull(0), iconCache, iconPackVersion)
                        MiniFolderSlot(previewApps.getOrNull(1), iconCache, iconPackVersion)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MiniFolderSlot(previewApps.getOrNull(2), iconCache, iconPackVersion)
                        MiniFolderSlot(previewApps.getOrNull(3), iconCache, iconPackVersion)
                    }
                }
            }

            NotificationBadge(
                count = badgeCount,
                style = badgeStyle,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp),
            )
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = folderName,
                style = labelStyle,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MiniFolderSlot(
    app: AppInfo?,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
) {
    if (app != null) {
        SquircleAppIcon(
            app = app,
            iconCache = iconCache,
            size = 18.dp,
            iconPackVersion = iconPackVersion,
        )
    } else {
        Spacer(modifier = Modifier.size(18.dp))
    }
}
