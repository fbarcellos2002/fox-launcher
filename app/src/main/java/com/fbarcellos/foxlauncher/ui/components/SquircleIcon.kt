package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.FolderItem

/**
 * Superelipse (Squircle) inspirada nos ícones da Samsung One UI.
 */
val SquircleShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.5f, 0f)
    cubicTo(w * 0.90f, 0f, w, h * 0.10f, w, h * 0.5f)
    cubicTo(w, h * 0.90f, w * 0.90f, h, w * 0.5f, h)
    cubicTo(w * 0.10f, h, 0f, h * 0.90f, 0f, h * 0.5f)
    cubicTo(0f, h * 0.10f, w * 0.10f, 0f, w * 0.5f, 0f)
    close()
}

@Composable
fun SquircleAppIcon(
    app: AppInfo,
    iconCache: IconMemoryCache,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier,
) {
    val iconBitmap: ImageBitmap? by produceState(
        initialValue = iconCache.getCached(app.componentKey),
        key1 = app.componentKey,
    ) {
        if (value == null) {
            value = iconCache.loadIcon(
                componentKey = app.componentKey,
                packageName = app.packageName,
                activityName = app.activityName,
            )
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(SquircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = iconBitmap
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconTile(
    app: AppInfo,
    iconCache: IconMemoryCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 54.dp,
    showLabel: Boolean = true,
    onWallpaper: Boolean = false,
) {
    val labelColor = if (onWallpaper) Color.White else MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelSmall.let { base ->
        if (onWallpaper) {
            base.copy(
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 4f,
                ),
            )
        } else {
            base
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SquircleAppIcon(
            app = app,
            iconCache = iconCache,
            size = iconSize,
        )
        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderIconTile(
    folder: FolderItem,
    apps: List<AppInfo>,
    iconCache: IconMemoryCache,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 54.dp,
    showLabel: Boolean = true,
) {
    val previewApps = apps.take(4)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(SquircleShape)
                .background(Color.White.copy(alpha = 0.22f))
                .padding(7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniFolderSlot(previewApps.getOrNull(0), iconCache)
                    MiniFolderSlot(previewApps.getOrNull(1), iconCache)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiniFolderSlot(previewApps.getOrNull(2), iconCache)
                    MiniFolderSlot(previewApps.getOrNull(3), iconCache)
                }
            }
        }
        if (showLabel) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.labelSmall.copy(
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.65f),
                        offset = Offset(0f, 1.5f),
                        blurRadius = 4f,
                    ),
                ),
                color = Color.White,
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
) {
    if (app != null) {
        SquircleAppIcon(
            app = app,
            iconCache = iconCache,
            size = 18.dp,
        )
    } else {
        Spacer(modifier = Modifier.size(18.dp))
    }
}
