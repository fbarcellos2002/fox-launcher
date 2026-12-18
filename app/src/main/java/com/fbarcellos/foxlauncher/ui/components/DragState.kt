package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack

sealed interface DragPayload {
    data class FromDrawer(val app: AppInfo) : DragPayload
    data class FromHomeApp(val item: PlacedApp, val app: AppInfo) : DragPayload
    data class FromHomeFolder(val item: PlacedFolder, val previewApps: List<AppInfo>) : DragPayload
    data class FromDockApp(val app: AppInfo) : DragPayload
    data class FromHomeWidget(val stack: PlacedWidgetStack) : DragPayload
}

@Stable
class LauncherDragController {
    var payload by mutableStateOf<DragPayload?>(null)
        private set

    var isHoldingTile by mutableStateOf(false)

    var pointerInRoot by mutableStateOf(Offset.Zero)
        private set

    var rootSizePx by mutableStateOf(Offset(1080f, 2400f))
    var homeGridBounds by mutableStateOf(Rect.Zero)
    var dockBounds by mutableStateOf(Rect.Zero)
    var removeZoneBounds by mutableStateOf(Rect.Zero)

    var gridColumns by mutableIntStateOf(4)
    var gridRows by mutableIntStateOf(5)

    val isDragging: Boolean
        get() = payload != null

    val isInteractingWithTile: Boolean
        get() = isDragging || isHoldingTile

    val isDraggingFromDrawer: Boolean
        get() = payload is DragPayload.FromDrawer

    val isOverRemoveZone: Boolean
        get() = payload != null &&
            payload !is DragPayload.FromDrawer &&
            !removeZoneBounds.isEmpty &&
            removeZoneBounds.contains(pointerInRoot)

    val isOverDock: Boolean
        get() = payload != null &&
            payload !is DragPayload.FromHomeFolder &&
            payload !is DragPayload.FromHomeWidget &&
            !dockBounds.isEmpty &&
            dockBounds.contains(pointerInRoot)

    /**
     * Retorna o índice do slot sob o dedo na barra inferior (Dock), ou null se fora do Dock.
     */
    fun hoveredDockSlot(slotCount: Int): Int? {
        if (!isOverDock || slotCount <= 0 || dockBounds.width <= 0f) return null
        val relX = (pointerInRoot.x - dockBounds.left).coerceIn(0f, dockBounds.width - 1f)
        return ((relX / dockBounds.width) * slotCount).toInt().coerceIn(0, slotCount - 1)
    }

    /**
     * Retorna (row, col) da célula da Home sob o dedo (fazendo clamp suave nas margens da Home
     * para nunca perder um app arrastado da gaveta), ou null se sobre Remover/Dock.
     */
    val hoveredCell: Pair<Int, Int>?
        get() {
            if (payload == null || isOverRemoveZone || isOverDock) return null
            if (homeGridBounds.isEmpty || homeGridBounds.width <= 0f || homeGridBounds.height <= 0f) {
                return null
            }

            val relX = (pointerInRoot.x - homeGridBounds.left).coerceIn(0f, homeGridBounds.width - 1f)
            val relY = (pointerInRoot.y - homeGridBounds.top).coerceIn(0f, homeGridBounds.height - 1f)
            val col = ((relX / homeGridBounds.width) * gridColumns).toInt().coerceIn(0, gridColumns - 1)
            val row = ((relY / homeGridBounds.height) * gridRows).toInt().coerceIn(0, gridRows - 1)
            return row to col
        }

    /**
     * -1 quando o dedo está próximo da borda esquerda, +1 perto da borda direita, 0 no centro.
     */
    val edgeDirection: Int
        get() {
            if (payload == null || isOverRemoveZone || isOverDock || rootSizePx.x <= 0f) return 0
            val edgePx = rootSizePx.x * 0.10f
            return when {
                pointerInRoot.x < edgePx -> -1
                pointerInRoot.x > rootSizePx.x - edgePx -> 1
                else -> 0
            }
        }

    fun startDrag(item: DragPayload, initialRootPosition: Offset) {
        isHoldingTile = true
        payload = item
        pointerInRoot = initialRootPosition
    }

    fun updatePointer(rootPosition: Offset) {
        if (payload != null) {
            pointerInRoot = rootPosition
        }
    }

    fun endDrag(): DragPayload? {
        val current = payload
        payload = null
        isHoldingTile = false
        return current
    }

    fun cancel() {
        payload = null
        isHoldingTile = false
    }
}

@Composable
fun rememberLauncherDragController(): LauncherDragController {
    return remember { LauncherDragController() }
}
