package com.fbarcellos.foxlauncher.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import kotlin.math.hypot

/**
 * FrameLayout que detecta toque longo sobre um AppWidgetHostView sem quebrar
 * os cliques ou rolagens normais dentro do widget.
 */
private class LongPressInterceptFrameLayout(
    context: Context,
    private var onLongPressTriggered: () -> Unit,
) : FrameLayout(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var interceptedLongPress = false

    private val longPressRunnable = Runnable {
        interceptedLongPress = true
        onLongPressTriggered()
    }

    fun updateCallback(callback: () -> Unit) {
        onLongPressTriggered = callback
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                interceptedLongPress = false
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, 420L)
            }

            MotionEvent.ACTION_MOVE -> {
                if (!interceptedLongPress &&
                    hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()) > touchSlop
                ) {
                    removeCallbacks(longPressRunnable)
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
            }
        }
        return interceptedLongPress
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL
        ) {
            removeCallbacks(longPressRunnable)
            interceptedLongPress = false
        }
        return interceptedLongPress || super.onTouchEvent(event)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(longPressRunnable)
        super.onDetachedFromWindow()
    }
}

/**
 * Pilha de Widgets estilo One UI (suporta 1 widget ou vários empilhados com deslizamento horizontal):
 * - Segurar qualquer widget ativa o modo edição imediatamente.
 * - No modo edição: arraste o widget diretamente pela tela para mover para qualquer célula ou página,
 *   empilhe outros widgets ou redimensione largura/altura pelas alças visuais.
 */
@Composable
fun WidgetStackCard(
    stack: PlacedWidgetStack,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    editMode: Boolean,
    gridColumns: Int,
    gridRows: Int,
    onEnterEditMode: () -> Unit,
    onHoldChange: (Boolean) -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onAddToStack: () -> Unit,
    onResize: (deltaCols: Int, deltaRows: Int) -> Unit,
    onMove: (deltaPage: Int, deltaRow: Int, deltaCol: Int) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val accentColor = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(24.dp)
    val pagerState = rememberPagerState(pageCount = { stack.widgetIds.size.coerceAtLeast(1) })
    val activeWidgetId = stack.widgetIds.getOrElse(pagerState.currentPage) { stack.widgetIds.first() }

    var cardTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
    val currentOnEnterEditMode by rememberUpdatedState(onEnterEditMode)
    val currentOnHoldChange by rememberUpdatedState(onHoldChange)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords -> cardTopLeftInRoot = coords.positionInRoot() }
            .padding(4.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .then(
                    if (editMode) {
                        Modifier
                            .background(Color.Black.copy(alpha = 0.28f))
                            .border(2.dp, accentColor, shape)
                    } else {
                        Modifier
                    },
                ),
        ) {
            val widthDp = maxWidth.value.coerceAtLeast(80f)
            val heightDp = maxHeight.value.coerceAtLeast(80f)

            val handleLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                currentOnEnterEditMode()
            }

            if (stack.widgetIds.size == 1) {
                SingleWidgetHostBox(
                    appWidgetId = stack.widgetIds.first(),
                    widthDp = widthDp,
                    heightDp = heightDp,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    onLongPress = handleLongPress,
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !editMode,
                    modifier = Modifier.fillMaxSize(),
                ) { index ->
                    SingleWidgetHostBox(
                        appWidgetId = stack.widgetIds[index],
                        widthDp = widthDp,
                        heightDp = heightDp,
                        appWidgetHost = appWidgetHost,
                        appWidgetManager = appWidgetManager,
                        onLongPress = handleLongPress,
                    )
                }

                // Indicador da Pilha Inteligente na base
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(stack.widgetIds.size) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .size(if (active) 7.dp else 5.dp)
                                .clip(CircleShape)
                                .background(if (active) accentColor else Color.White.copy(alpha = 0.55f)),
                        )
                    }
                }
            }
        }

        // Camada de arrasto livre + alças de redimensionamento quando em modo edição
        if (editMode) {
            // Arrastar em qualquer ponto central do widget move livremente pela grade e entre páginas!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(Color.Black.copy(alpha = 0.18f))
                    .pointerInput(stack.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            currentOnHoldChange(true)
                            try {
                                var pointerPos = down.position
                                val dragChange = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                                    change.consume()
                                    pointerPos = change.position
                                }
                                if (dragChange != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnDragStart(cardTopLeftInRoot + pointerPos)
                                    val completed = drag(dragChange.id) { change ->
                                        change.consume()
                                        currentOnDragMove(cardTopLeftInRoot + change.position)
                                    }
                                    if (completed) currentOnDragEnd() else currentOnDragCancel()
                                }
                            } finally {
                                currentOnHoldChange(false)
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC161616),
                ) {
                    Text(
                        text = "Arraste para mover",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Barra superior: Empilhar, trocar página e remover
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xE61C1614),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WidgetMiniChip(
                        iconRes = R.drawable.ic_stack,
                        contentDescription = "Empilhar outro widget",
                        tint = accentColor,
                        onClick = onAddToStack,
                    )
                    WidgetMiniTextChip("◀") { onMove(-1, 0, 0) }
                    WidgetMiniTextChip("▶") { onMove(1, 0, 0) }
                    WidgetMiniTextChip("↑") { onMove(0, -1, 0) }
                    WidgetMiniTextChip("↓") { onMove(0, 1, 0) }
                    WidgetMiniChip(
                        iconRes = R.drawable.ic_delete,
                        contentDescription = "Remover widget",
                        tint = Color(0xFFFF6B6B),
                        onClick = { onRemoveWidget(activeWidgetId) },
                    )
                }
            }

            // Alça lateral direita: ajustar largura em colunas (1..gridColumns)
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD91C1614))
                    .padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (stack.spanCols < gridColumns) {
                    WidgetResizeHandle("+L") { onResize(1, 0) }
                }
                if (stack.spanCols > 1) {
                    WidgetResizeHandle("-L") { onResize(-1, 0) }
                }
            }

            // Alça inferior: ajustar altura em linhas (1..gridRows)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD91C1614))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (stack.spanRows > 1) {
                    WidgetResizeHandle("-A") { onResize(0, -1) }
                }
                Text(
                    text = "${stack.spanCols}x${stack.spanRows}",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (stack.spanRows < gridRows) {
                    WidgetResizeHandle("+A") { onResize(0, 1) }
                }
            }
        }
    }
}

@Composable
private fun SingleWidgetHostBox(
    appWidgetId: Int,
    widthDp: Float,
    heightDp: Float,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    onLongPress: () -> Unit,
) {
    val providerInfo = appWidgetManager.getAppWidgetInfo(appWidgetId)
    if (providerInfo == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Widget indisponível",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(12.dp),
            )
        }
        return
    }

    key(appWidgetId) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val container = LongPressInterceptFrameLayout(ctx, onLongPress).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
                runCatching {
                    val hostView = appWidgetHost.createView(
                        ctx.applicationContext,
                        appWidgetId,
                        providerInfo,
                    )
                    hostView.setAppWidget(appWidgetId, providerInfo)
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
                container.updateCallback(onLongPress)
                val hostView = container.getChildAt(0) as? AppWidgetHostView
                hostView?.updateAppWidgetSize(
                    Bundle.EMPTY,
                    listOf(SizeF(widthDp, heightDp)),
                )
            },
        )
    }
}

@Composable
private fun WidgetMiniChip(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun WidgetMiniTextChip(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun WidgetResizeHandle(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
