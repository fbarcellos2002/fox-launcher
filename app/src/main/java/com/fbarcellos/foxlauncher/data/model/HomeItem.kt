package com.fbarcellos.foxlauncher.data.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface HomeItem {
    val id: String
    val page: Int
    val row: Int
    val col: Int
    val spanCols: Int
    val spanRows: Int
}

@Immutable
data class PlacedApp(
    override val id: String,
    override val page: Int,
    override val row: Int,
    override val col: Int,
    val componentKey: String,
) : HomeItem {
    override val spanCols: Int get() = 1
    override val spanRows: Int get() = 1
}

@Immutable
data class PlacedFolder(
    override val id: String,
    override val page: Int,
    override val row: Int,
    override val col: Int,
    val name: String,
    val appKeys: List<String>,
) : HomeItem {
    override val spanCols: Int get() = 1
    override val spanRows: Int get() = 1
}

@Immutable
data class PlacedWidgetStack(
    override val id: String,
    override val page: Int,
    override val row: Int,
    override val col: Int,
    override val spanCols: Int = 4,
    override val spanRows: Int = 2,
    val widgetIds: List<Int>,
) : HomeItem

@Immutable
data class DrawerFolder(
    val id: String,
    val name: String,
    val appKeys: List<String>,
)

@Immutable
data class NoteTask(
    val id: String,
    val text: String,
    val done: Boolean = false,
)

@Immutable
data class QuickNote(
    val id: String,
    val title: String,
    val content: String,
    val tasks: List<NoteTask> = emptyList(),
    val updatedAt: Long,
    val pinned: Boolean = false,
)

@Immutable
data class TaskList(
    val id: String,
    val title: String,
    val tasks: List<NoteTask> = emptyList(),
    val updatedAt: Long,
    val pinned: Boolean = false,
)

@Immutable
data class HomeLayoutState(
    val pageCount: Int = 1,
    val defaultHomePageIndex: Int = 0,
    val dockKeys: List<String> = emptyList(),
    val homeItems: List<HomeItem> = emptyList(),
    val drawerFolders: List<DrawerFolder> = emptyList(),
    val drawerCustomOrder: List<String> = emptyList(),
    val notes: List<QuickNote> = emptyList(),
    val taskLists: List<TaskList> = emptyList(),
    val hiddenKeys: Set<String> = emptySet(),
    val recentAppKeys: List<String> = emptyList(),
    val customAppLabels: Map<String, String> = emptyMap(),
    val initialized: Boolean = false,
)

object HomeGridMath {

    fun occupiesCell(item: HomeItem, page: Int, row: Int, col: Int): Boolean {
        if (item.page != page) return false
        return row in item.row until (item.row + item.spanRows) &&
            col in item.col until (item.col + item.spanCols)
    }

    fun itemAtCell(
        items: List<HomeItem>,
        page: Int,
        row: Int,
        col: Int,
        ignoreId: String? = null,
    ): HomeItem? {
        return items.firstOrNull { it.id != ignoreId && occupiesCell(it, page, row, col) }
    }

    fun isAreaFree(
        items: List<HomeItem>,
        page: Int,
        row: Int,
        col: Int,
        spanCols: Int,
        spanRows: Int,
        gridCols: Int,
        gridRows: Int,
        ignoreId: String? = null,
    ): Boolean {
        if (row < 0 || col < 0) return false
        if (col + spanCols > gridCols || row + spanRows > gridRows) return false

        for (other in items) {
            if (other.id == ignoreId || other.page != page) continue
            val colsOverlap = col < other.col + other.spanCols && col + spanCols > other.col
            val rowsOverlap = row < other.row + other.spanRows && row + spanRows > other.row
            if (colsOverlap && rowsOverlap) return false
        }
        return true
    }

    data class GridSlot(val page: Int, val row: Int, val col: Int)

    fun findFirstFreeSlot(
        items: List<HomeItem>,
        preferredPage: Int,
        spanCols: Int,
        spanRows: Int,
        gridCols: Int,
        gridRows: Int,
        pageCount: Int,
        ignoreId: String? = null,
    ): GridSlot {
        val clampedSpanCols = spanCols.coerceIn(1, gridCols)
        val clampedSpanRows = spanRows.coerceIn(1, gridRows)
        val totalPages = pageCount.coerceAtLeast(1)

        val pagesToCheck = buildList {
            if (preferredPage == -1 || preferredPage in 0 until totalPages) add(preferredPage)
            for (p in 0 until totalPages) {
                if (p != preferredPage) add(p)
            }
        }

        for (p in pagesToCheck) {
            for (r in 0..(gridRows - clampedSpanRows)) {
                for (c in 0..(gridCols - clampedSpanCols)) {
                    if (isAreaFree(items, p, r, c, clampedSpanCols, clampedSpanRows, gridCols, gridRows, ignoreId)) {
                        return GridSlot(page = p, row = r, col = c)
                    }
                }
            }
        }

        // Sem espaço nas páginas atuais: aloca no topo de uma nova página
        return GridSlot(page = totalPages, row = 0, col = 0)
    }
}
