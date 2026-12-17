package com.fbarcellos.foxlauncher.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.model.WidgetEntry
import com.fbarcellos.foxlauncher.ui.theme.FoxOrange

@Composable
fun WidgetCard(
    entry: WidgetEntry,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    editMode: Boolean,
    onIncreaseHeight: () -> Unit,
    onDecreaseHeight: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val providerInfo = appWidgetManager.getAppWidgetInfo(entry.appWidgetId)
    val shape = RoundedCornerShape(24.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        if (editMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = providerInfo?.loadLabel(context.packageManager) ?: "Widget",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalIconButton(
                        onClick = onDecreaseHeight,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_up),
                            contentDescription = "Diminuir altura",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onIncreaseHeight,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_down),
                            contentDescription = "Aumentar altura",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Remover widget",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(entry.heightDp.dp)
                .clip(shape)
                .then(
                    if (editMode) {
                        Modifier
                            .background(Color.Black.copy(alpha = 0.25f))
                            .border(1.5.dp, FoxOrange, shape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val widthDp = maxWidth.value.coerceAtLeast(120f)
            val heightDp = entry.heightDp.toFloat()

            if (providerInfo == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Widget indisponível (toque longo na Home para remover)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                key(entry.appWidgetId) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val container = FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                            }
                            runCatching {
                                val hostView = appWidgetHost.createView(
                                    ctx.applicationContext,
                                    entry.appWidgetId,
                                    providerInfo,
                                )
                                hostView.setAppWidget(entry.appWidgetId, providerInfo)
                                hostView.updateAppWidgetSize(
                                    Bundle.EMPTY,
                                    listOf(SizeF(widthDp, heightDp)),
                                )
                                container.addView(
                                    hostView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                            }
                            container
                        },
                        update = { container ->
                            val hostView = container.getChildAt(0) as? android.appwidget.AppWidgetHostView
                            hostView?.updateAppWidgetSize(
                                Bundle.EMPTY,
                                listOf(SizeF(widthDp, heightDp)),
                            )
                        },
                    )
                }
            }
        }
    }
}
