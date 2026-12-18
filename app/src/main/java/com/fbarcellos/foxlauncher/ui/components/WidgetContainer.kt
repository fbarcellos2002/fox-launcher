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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack
import kotlin.math.abs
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
    private var lastAppliedWidthDp = -1f
    private var lastAppliedHeightDp = -1f

    private val longPressRunnable = Runnable {
        interceptedLongPress = true
        onLongPressTriggered()
    }

    fun updateCallback(callback: () -> Unit) {
        onLongPressTriggered = callback
    }

    /**
     * Só envia updateAppWidgetSize (IPC Binder) quando a dimensão do widget muda de verdade,
     * evitando dezenas de chamadas síncronas por segundo durante o arrasto!
     */
    fun applyWidgetSizeIfChanged(hostView: AppWidgetHostView?, widthDp: Float, heightDp: Float) {
        if (hostView == null) return
        if (abs(widthDp - lastAppliedWidthDp) < 1f && abs(heightDp - lastAppliedHeightDp) < 1f) {
            return
        }
        lastAppliedWidthDp = widthDp
        lastAppliedHeightDp = heightDp
        hostView.updateAppWidgetSize(Bundle.EMPTY, listOf(SizeF(widthDp, heightDp)))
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

private enum class ResizeEdge { LEFT, TOP, RIGHT, BOTTOM }

/**
 * Pilha de Widgets estilo One UI:
 * - Segurar qualquer widget ativa a moldura de edição apenas nele.
 * - Arraste o corpo do widget para mover livremente pela grade ou para outra página.
 * - Puxe qualquer uma das 4 bordas (esquerda, direita, topo, base) para esticar ou diminuir.
 */
@Composable
fun WidgetStackCard(
    stack: PlacedWidgetStack,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    editMode: Boolean,
    cellWidthPx: Float,
    cellHeightPx: Float,
    onEnterEditMode: () -> Unit,
    onWidgetInteraction: () -> Unit,
    onHoldChange: (Boolean) -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onAddToStack: () -> Unit,
    onResizeEdge: (deltaLeft: Int, deltaTop: Int, deltaRight: Int, deltaBottom: Int) -> Unit,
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
    val currentOnWidgetInteraction by rememberUpdatedState(onWidgetInteraction)
    val currentOnHoldChange by rememberUpdatedState(onHoldChange)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)
    val currentOnResizeEdge by rememberUpdatedState(onResizeEdge)
    val currentCellWidthPx by rememberUpdatedState(cellWidthPx.coerceAtLeast(64f))
    val currentCellHeightPx by rememberUpdatedState(cellHeightPx.coerceAtLeast(64f))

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
                            .background(Color.Black.copy(alpha = 0.22f))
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

        // Modo edição: arraste pelo centro para mover + puxe qualquer uma das 4 bordas para redimensionar
        if (editMode) {
            // Camada central: arrastar move o widget livremente pela grade e entre páginas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .pointerInput(stack.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            currentOnHoldChange(true)
                            currentOnWidgetInteraction()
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
                                currentOnWidgetInteraction()
                            }
                        }
                    },
            )

            // 4 alças puxáveis nas bordas (esquerda, direita, topo e base)
            EdgeResizeHandle(
                edge = ResizeEdge.LEFT,
                accentColor = accentColor,
                cellSizePx = currentCellWidthPx,
                onHoldChange = currentOnHoldChange,
                onInteraction = currentOnWidgetInteraction,
                onStep = { step ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnResizeEdge(step, 0, 0, 0)
                },
                modifier = Modifier.align(Alignment.CenterStart),
            )
            EdgeResizeHandle(
                edge = ResizeEdge.RIGHT,
                accentColor = accentColor,
                cellSizePx = currentCellWidthPx,
                onHoldChange = currentOnHoldChange,
                onInteraction = currentOnWidgetInteraction,
                onStep = { step ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnResizeEdge(0, 0, step, 0)
                },
                modifier = Modifier.align(Alignment.CenterEnd),
            )
            EdgeResizeHandle(
                edge = ResizeEdge.TOP,
                accentColor = accentColor,
                cellSizePx = currentCellHeightPx,
                onHoldChange = currentOnHoldChange,
                onInteraction = currentOnWidgetInteraction,
                onStep = { step ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnResizeEdge(0, step, 0, 0)
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
            EdgeResizeHandle(
                edge = ResizeEdge.BOTTOM,
                accentColor = accentColor,
                cellSizePx = currentCellHeightPx,
                onHoldChange = currentOnHoldChange,
                onInteraction = currentOnWidgetInteraction,
                onStep = { step ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnResizeEdge(0, 0, 0, step)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // Ações minimalistas no canto superior direito: Empilhar e Remover
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xE6141414),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WidgetMiniChip(
                        iconRes = R.drawable.ic_stack,
                        contentDescription = "Empilhar outro widget",
                        tint = accentColor,
                        onClick = {
                            currentOnWidgetInteraction()
                            onAddToStack()
                        },
                    )
                    WidgetMiniChip(
                        iconRes = R.drawable.ic_delete,
                        contentDescription = "Remover widget",
                        tint = Color(0xFFFF6B6B),
                        onClick = { onRemoveWidget(activeWidgetId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EdgeResizeHandle(
    edge: ResizeEdge,
    accentColor: Color,
    cellSizePx: Float,
    onHoldChange: (Boolean) -> Unit,
    onInteraction: () -> Unit,
    onStep: (delta: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHorizontalEdge = edge == ResizeEdge.LEFT || edge == ResizeEdge.RIGHT
    var handleTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
    val currentHandleRoot by rememberUpdatedState(handleTopLeftInRoot)
    val currentCellPx by rememberUpdatedState(cellSizePx)
    val currentOnHold by rememberUpdatedState(onHoldChange)
    val currentOnInteraction by rememberUpdatedState(onInteraction)
    val currentOnStep by rememberUpdatedState(onStep)

    Box(
        modifier = modifier
            .onGloballyPositioned { coords -> handleTopLeftInRoot = coords.positionInRoot() }
            .then(
                if (isHorizontalEdge) {
                    Modifier.width(30.dp).height(64.dp)
                } else {
                    Modifier.width(68.dp).height(28.dp)
                },
            )
            .pointerInput(edge) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    currentOnHold(true)
                    currentOnInteraction()
                    var anchorRootPos = currentHandleRoot + down.position
                    try {
                        drag(down.id) { change ->
                            change.consume()
                            currentOnInteraction()
                            val currentRootPos = currentHandleRoot + change.position
                            val totalDelta = currentRootPos - anchorRootPos
                            // Positivo = expandir para fora; Negativo = encolher para dentro
                            val outward = when (edge) {
                                ResizeEdge.RIGHT -> totalDelta.x
                                ResizeEdge.LEFT -> -totalDelta.x
                                ResizeEdge.BOTTOM -> totalDelta.y
                                ResizeEdge.TOP -> -totalDelta.y
                            }
                            val stepPx = currentCellPx * 0.62f
                            if (outward >= stepPx) {
                                currentOnStep(+1)
                                anchorRootPos = currentRootPos
                            } else if (outward <= -stepPx) {
                                currentOnStep(-1)
                                anchorRootPos = currentRootPos
                            }
                        }
                    } finally {
                        currentOnHold(false)
                        currentOnInteraction()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (isHorizontalEdge) {
                        Modifier.width(6.dp).height(32.dp)
                    } else {
                        Modifier.width(34.dp).height(6.dp)
                    },
                )
                .clip(RoundedCornerShape(50))
                .background(accentColor)
                .border(1.2.dp, Color.White.copy(alpha = 0.90f), RoundedCornerShape(50)),
        )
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
                    container.applyWidgetSizeIfChanged(hostView, widthDp, heightDp)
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
                container.applyWidgetSizeIfChanged(hostView, widthDp, heightDp)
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
