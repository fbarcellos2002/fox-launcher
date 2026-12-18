package com.fbarcellos.foxlauncher.ui.drawer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.MathEvaluator
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.CompatibilityProfile
import com.fbarcellos.foxlauncher.data.model.DrawerFolder
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.QuickNote
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.data.model.TaskList
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Immutable
sealed interface DrawerEntry {
    val entryId: String
    val sortLabel: String

    data class FolderEntry(val folder: DrawerFolder, val apps: List<AppInfo>) : DrawerEntry {
        override val entryId: String get() = "folder:${folder.id}"
        override val sortLabel: String get() = folder.name
    }

    data class AppEntry(val app: AppInfo) : DrawerEntry {
        override val entryId: String get() = "app:${app.componentKey}"
        override val sortLabel: String get() = app.label
    }
}

private val ALPHABET_LETTERS = listOf('#') + ('A'..'Z').toList()

@Composable
fun AppDrawerSheet(
    entries: List<DrawerEntry>,
    allVisibleApps: List<AppInfo>,
    recentApps: List<AppInfo>,
    notes: List<QuickNote>,
    taskLists: List<TaskList>,
    letterIndexMap: Map<Char, Int>,
    settings: LauncherSettings,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
    badgeCounts: Map<String, Int>,
    hasUpdateAvailable: Boolean,
    isDraggingToHome: Boolean,
    focusSearchTick: Int,
    drawerProgress: () -> Float,
    onDrawerDragDelta: (Float) -> Unit,
    onDrawerDragEnd: (Float) -> Unit,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (DrawerFolder) -> Unit,
    onFolderLongClick: (DrawerFolder) -> Unit,
    onStartDragAppToHome: (AppInfo, Offset) -> Unit,
    onDragMoveToHome: (Offset) -> Unit,
    onDragEndToHome: () -> Unit,
    onDragCancelToHome: () -> Unit,
    onSortModeSelect: (DrawerSortMode) -> Unit,
    onCreateDrawerFolder: (String) -> Unit,
    onCopyMathResult: (String) -> Unit,
    onOpenNoteFromSearch: (String) -> Unit,
    onOpenTaskListFromSearch: (String) -> Unit,
    onWebSearch: (String) -> Unit,
    onPlayStoreSearch: (String) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderDraft by remember { mutableStateOf("") }
    var activeLetterBubble by remember { mutableStateOf<Char?>(null) }

    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    val currentDrawerProgress by rememberUpdatedState(drawerProgress)

    // Foca a barra de pesquisa automaticamente quando aberta pelo gesto "Buscar apps"
    LaunchedEffect(focusSearchTick) {
        if (focusSearchTick > 0) {
            delay(140L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    // Limpa busca, teclado e bolha A-Z automaticamente quando a gaveta termina de fechar (0 recomposições ao abrir)
    LaunchedEffect(Unit) {
        snapshotFlow { currentDrawerProgress() <= 0.001f }
            .distinctUntilChanged()
            .collect { closed ->
                if (closed) {
                    if (searchQuery.isNotEmpty()) searchQuery = ""
                    activeLetterBubble = null
                    showNewFolderDialog = false
                    focusManager.clearFocus(force = true)
                }
            }
    }

    val trimmedQuery = searchQuery.trim()
    val mathResult = remember(trimmedQuery) { MathEvaluator.evaluateOrNull(trimmedQuery) }

    val searchFilteredApps = remember(allVisibleApps, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            allVisibleApps.filter {
                it.label.contains(trimmedQuery, ignoreCase = true) ||
                    it.originalLabel.contains(trimmedQuery, ignoreCase = true) ||
                    it.packageName.contains(trimmedQuery, ignoreCase = true)
            }
        }
    }

    val searchMatchingNotes = remember(notes, trimmedQuery) {
        if (trimmedQuery.length < 2) {
            emptyList()
        } else {
            notes.filter {
                it.title.contains(trimmedQuery, ignoreCase = true) ||
                    it.content.contains(trimmedQuery, ignoreCase = true)
            }.take(4)
        }
    }

    val searchMatchingTaskLists = remember(taskLists, trimmedQuery) {
        if (trimmedQuery.length < 2) {
            emptyList()
        } else {
            taskLists.filter { list ->
                list.title.contains(trimmedQuery, ignoreCase = true) ||
                    list.tasks.any { it.text.contains(trimmedQuery, ignoreCase = true) }
            }.take(4)
        }
    }

    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp
    val effectiveGridColumns = if (isLandscape) {
        (settings.gridColumns + 2).coerceAtMost(8)
    } else {
        settings.gridColumns
    }
    val effectiveDrawerRows = if (config.screenHeightDp < 520) 3 else settings.drawerRows
    val baseDrawerIconSize = if (effectiveGridColumns >= 5) 46.dp else 52.dp
    val drawerIconSize = (baseDrawerIconSize * (settings.iconScalePercent / 100f)).coerceIn(30.dp, 60.dp)

    val blurActive = settings.enableBlur &&
        settings.compatibilityProfile != CompatibilityProfile.MAXIMUM_FLUIDITY
    val scrimAlpha = if (blurActive) 0.64f else 0.88f
    val showAlphaBar = settings.drawerMode == DrawerMode.VERTICAL &&
        settings.drawerSortMode == DrawerSortMode.ALPHABETICAL &&
        settings.showAlphabetIndex &&
        trimmedQuery.isEmpty() &&
        entries.isNotEmpty()
    val showRecentsStrip = settings.showRecentAppsInDrawer &&
        trimmedQuery.isEmpty() &&
        recentApps.isNotEmpty() &&
        !isLandscape
    val allowDragToHome = !settings.lockHomeLayout

    val dragRangePx = with(LocalDensity.current) {
        (config.screenHeightDp.dp.toPx() * 0.45f).coerceAtLeast(300f)
    }
    var isHoldingTile by remember { mutableStateOf(false) }
    val blockDrawerGestures by rememberUpdatedState(isDraggingToHome || isHoldingTile)
    val currentOnDragDelta by rememberUpdatedState(onDrawerDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDrawerDragEnd)

    val drawerDismissNestedScroll = remember(dragRangePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (blockDrawerGestures) return Offset.Zero
                if (currentDrawerProgress() < 0.999f && available.y < 0f) {
                    currentOnDragDelta(-available.y / dragRangePx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !blockDrawerGestures) {
                    currentOnDragDelta(-available.y / dragRangePx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (blockDrawerGestures) return Velocity.Zero
                if (currentDrawerProgress() < 0.999f) {
                    currentOnDragEnd(-available.y / dragRangePx)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val searchBarBlock: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (settings.colorSource == ColorSource.AMORZINHO_BLUE) {
                Text(
                    text = "Easter Egg - Eu amo você, fia 💙",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            DrawerSearchBar(
                query = searchQuery,
                sortMode = settings.drawerSortMode,
                onQueryChange = { searchQuery = it },
                onSearchSubmit = {
                    when {
                        mathResult != null -> onCopyMathResult(mathResult.copyableValue)
                        searchFilteredApps.isNotEmpty() -> onAppClick(searchFilteredApps.first(), null)
                        trimmedQuery.isNotEmpty() -> onWebSearch(trimmedQuery)
                    }
                },
                onSortModeSelect = onSortModeSelect,
                onCreateDrawerFolder = {
                    newFolderDraft = ""
                    showNewFolderDialog = true
                },
                hasUpdateAvailable = hasUpdateAvailable,
                onSettingsClick = onSettingsClick,
                focusRequester = searchFocusRequester,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                enabled = !isDraggingToHome,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha))
                .nestedScroll(drawerDismissNestedScroll)
                .pointerInput(dragRangePx) {
                    val velocityTracker = VelocityTracker()
                    var draggingDrawer = false
                    detectVerticalDragGestures(
                        onDragStart = {
                            velocityTracker.resetTracking()
                            draggingDrawer = false
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (blockDrawerGestures) {
                                draggingDrawer = false
                                return@detectVerticalDragGestures
                            }
                            if (draggingDrawer || dragAmount > 0f || currentDrawerProgress() < 0.999f) {
                                draggingDrawer = true
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                currentOnDragDelta(-dragAmount / dragRangePx)
                            }
                        },
                        onDragEnd = {
                            if (draggingDrawer && !blockDrawerGestures) {
                                val vy = velocityTracker.calculateVelocity().y
                                draggingDrawer = false
                                currentOnDragEnd(-vy / dragRangePx)
                            } else {
                                draggingDrawer = false
                            }
                        },
                        onDragCancel = {
                            if (draggingDrawer) {
                                draggingDrawer = false
                                currentOnDragEnd(0f)
                            }
                        },
                    )
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .imePadding()
                .padding(horizontal = 14.dp),
        ) {
            // Alça visual superior indicando que dá para arrastar para baixo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)),
                )
            }

            if (settings.searchBarPosition == SearchBarPosition.TOP) {
                searchBarBlock()
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Fileira opcional de apps abertos recentemente pelo Fox Launcher
            if (showRecentsStrip) {
                val stripApps = recentApps.take(effectiveGridColumns.coerceAtMost(5))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            text = "Recentes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            stripApps.forEach { app ->
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    AppIconTile(
                                        app = app,
                                        iconCache = iconCache,
                                        onClick = { onAppClick(app, null) },
                                        onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                                        onLongClick = { onAppLongClick(app) },
                                        iconSize = (drawerIconSize * 0.88f).coerceAtLeast(30.dp),
                                        showLabel = true,
                                        onWallpaper = false,
                                        iconPackVersion = iconPackVersion,
                                        badgeCount = badgeCounts[app.packageName] ?: 0,
                                        badgeStyle = settings.badgeStyle,
                                        dragEnabled = allowDragToHome,
                                        onHoldChange = { isHoldingTile = it },
                                        onDragStart = { pos -> onStartDragAppToHome(app, pos) },
                                        onDragMove = onDragMoveToHome,
                                        onDragEnd = onDragEndToHome,
                                        onDragCancel = onDragCancelToHome,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Conteúdo principal da gaveta
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (trimmedQuery.isNotEmpty()) {
                    // Busca Inteligente (Calculadora + Apps + Notas/Tarefas + Web/Play Store)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(effectiveGridColumns),
                        userScrollEnabled = !isHoldingTile && !isDraggingToHome,
                        contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (mathResult != null) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "math_card") {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = mathResult.expression,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                            )
                                            Text(
                                                text = "= ${mathResult.formattedValue}",
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = { onCopyMathResult(mathResult.copyableValue) },
                                        ) {
                                            Text("Copiar")
                                        }
                                    }
                                }
                            }
                        }

                        if (searchFilteredApps.isNotEmpty()) {
                            items(
                                items = searchFilteredApps,
                                key = { it.componentKey },
                                contentType = { 0 },
                            ) { app ->
                                AppIconTile(
                                    app = app,
                                    iconCache = iconCache,
                                    onClick = { onAppClick(app, null) },
                                    onClickWithBounds = { bounds -> onAppClick(app, bounds) },
                                    onLongClick = { onAppLongClick(app) },
                                    iconSize = drawerIconSize,
                                    showLabel = true,
                                    onWallpaper = false,
                                    iconPackVersion = iconPackVersion,
                                    badgeCount = badgeCounts[app.packageName] ?: 0,
                                    badgeStyle = settings.badgeStyle,
                                    dragEnabled = allowDragToHome,
                                    onHoldChange = { isHoldingTile = it },
                                    onDragStart = { pos -> onStartDragAppToHome(app, pos) },
                                    onDragMove = onDragMoveToHome,
                                    onDragEnd = onDragEndToHome,
                                    onDragCancel = onDragCancelToHome,
                                )
                            }
                        }

                        if (searchMatchingNotes.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "notes_header") {
                                Text(
                                    text = "Notas",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                                )
                            }
                            items(
                                items = searchMatchingNotes,
                                span = { GridItemSpan(maxLineSpan) },
                                key = { "note_${it.id}" },
                            ) { note ->
                                SearchResultCard(
                                    iconRes = R.drawable.ic_edit,
                                    title = note.title.ifBlank { "Nota sem título" },
                                    subtitle = note.content.trim().ifBlank { "Toque para abrir no bloco de notas" },
                                    onClick = { onOpenNoteFromSearch(note.id) },
                                )
                            }
                        }

                        if (searchMatchingTaskLists.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "tasks_header") {
                                Text(
                                    text = "Listas de tarefas",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                                )
                            }
                            items(
                                items = searchMatchingTaskLists,
                                span = { GridItemSpan(maxLineSpan) },
                                key = { "tasks_${it.id}" },
                            ) { list ->
                                val pending = list.tasks.count { !it.done }
                                val preview = list.tasks.firstOrNull {
                                    it.text.contains(trimmedQuery, ignoreCase = true)
                                }?.text ?: "$pending tarefa(s) pendente(s)"
                                SearchResultCard(
                                    iconRes = R.drawable.ic_stack,
                                    title = list.title.ifBlank { "Tarefas" },
                                    subtitle = preview,
                                    onClick = { onOpenTaskListFromSearch(list.id) },
                                )
                            }
                        }

                        if (mathResult == null &&
                            searchFilteredApps.isEmpty() &&
                            searchMatchingNotes.isEmpty() &&
                            searchMatchingTaskLists.isEmpty()
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "empty_search") {
                                Text(
                                    text = "Nenhum app ou nota corresponde a \"$trimmedQuery\"",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                )
                            }
                        }

                        // Atalhos rápidos de busca externa (Web e Play Store)
                        item(span = { GridItemSpan(maxLineSpan) }, key = "external_search") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AssistChip(
                                    onClick = { onWebSearch(trimmedQuery) },
                                    label = { Text("Buscar na Web", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_search),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                AssistChip(
                                    onClick = { onPlayStoreSearch(trimmedQuery) },
                                    label = { Text("Play Store", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_add),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                } else if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Nenhum aplicativo encontrado",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (settings.drawerMode == DrawerMode.VERTICAL) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(effectiveGridColumns),
                            userScrollEnabled = !isHoldingTile && !isDraggingToHome,
                            contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            items(
                                items = entries,
                                key = { it.entryId },
                                contentType = { if (it is DrawerEntry.FolderEntry) 1 else 0 },
                            ) { entry ->
                                DrawerEntryTile(
                                    entry = entry,
                                    settings = settings,
                                    iconSize = drawerIconSize,
                                    iconCache = iconCache,
                                    iconPackVersion = iconPackVersion,
                                    badgeCounts = badgeCounts,
                                    allowDragToHome = allowDragToHome,
                                    onAppClick = onAppClick,
                                    onAppLongClick = onAppLongClick,
                                    onFolderClick = onFolderClick,
                                    onFolderLongClick = onFolderLongClick,
                                    onHoldChange = { isHoldingTile = it },
                                    onStartDragAppToHome = onStartDragAppToHome,
                                    onDragMoveToHome = onDragMoveToHome,
                                    onDragEndToHome = onDragEndToHome,
                                    onDragCancelToHome = onDragCancelToHome,
                                )
                            }
                        }

                        if (showAlphaBar) {
                            AlphabetFastScrollBar(
                                availableLetters = letterIndexMap.keys,
                                activeLetter = activeLetterBubble,
                                onSelectLetter = { letter ->
                                    activeLetterBubble = letter
                                    val target = letterIndexMap[letter]
                                        ?: letterIndexMap.entries.firstOrNull { it.key >= letter }?.value
                                    if (target != null) {
                                        coroutineScope.launch { gridState.scrollToItem(target) }
                                    }
                                },
                                onRelease = { activeLetterBubble = null },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp),
                            )
                        }
                    }

                    activeLetterBubble?.let { letter ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 44.dp)
                                .size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = letter.toString(),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                } else {
                    val pageSize = (effectiveGridColumns * effectiveDrawerRows).coerceAtLeast(12)
                    val pages = remember(entries, pageSize) { entries.chunked(pageSize) }
                    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })

                    val drawerPagerFling = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 380f,
                        ),
                    )

                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            flingBehavior = drawerPagerFling,
                            userScrollEnabled = !isHoldingTile && !isDraggingToHome,
                            beyondViewportPageCount = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) { pageIndex ->
                            val pageEntries = pages.getOrElse(pageIndex) { emptyList() }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(effectiveGridColumns),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                userScrollEnabled = false,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = pageEntries,
                                    key = { it.entryId },
                                    contentType = { if (it is DrawerEntry.FolderEntry) 1 else 0 },
                                ) { entry ->
                                    DrawerEntryTile(
                                        entry = entry,
                                        settings = settings,
                                        iconSize = drawerIconSize,
                                        iconCache = iconCache,
                                        iconPackVersion = iconPackVersion,
                                        badgeCounts = badgeCounts,
                                        allowDragToHome = allowDragToHome,
                                        onAppClick = onAppClick,
                                        onAppLongClick = onAppLongClick,
                                        onFolderClick = onFolderClick,
                                        onFolderLongClick = onFolderLongClick,
                                        onHoldChange = { isHoldingTile = it },
                                        onStartDragAppToHome = onStartDragAppToHome,
                                        onDragMoveToHome = onDragMoveToHome,
                                        onDragEndToHome = onDragEndToHome,
                                        onDragCancelToHome = onDragCancelToHome,
                                    )
                                }
                            }
                        }

                        if (pages.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(pages.size) { index ->
                                    val active = pagerState.currentPage == index
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp)
                                            .size(if (active) 8.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (settings.searchBarPosition == SearchBarPosition.BOTTOM) {
                Spacer(modifier = Modifier.height(8.dp))
                searchBarBlock()
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Nova pasta na gaveta") },
            text = {
                OutlinedTextField(
                    value = newFolderDraft,
                    onValueChange = { newFolderDraft = it },
                    singleLine = true,
                    placeholder = { Text("Ex.: Google, Bancos, Jogos") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateDrawerFolder(newFolderDraft.ifBlank { "Pasta" })
                        showNewFolderDialog = false
                    },
                ) {
                    Text("Criar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun SearchResultCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DrawerEntryTile(
    entry: DrawerEntry,
    settings: LauncherSettings,
    iconSize: Dp,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
    badgeCounts: Map<String, Int>,
    allowDragToHome: Boolean,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (DrawerFolder) -> Unit,
    onFolderLongClick: (DrawerFolder) -> Unit,
    onHoldChange: (Boolean) -> Unit,
    onStartDragAppToHome: (AppInfo, Offset) -> Unit,
    onDragMoveToHome: (Offset) -> Unit,
    onDragEndToHome: () -> Unit,
    onDragCancelToHome: () -> Unit,
) {
    when (entry) {
        is DrawerEntry.AppEntry -> {
            AppIconTile(
                app = entry.app,
                iconCache = iconCache,
                onClick = { onAppClick(entry.app, null) },
                onClickWithBounds = { bounds -> onAppClick(entry.app, bounds) },
                onLongClick = { onAppLongClick(entry.app) },
                iconSize = iconSize,
                showLabel = true,
                onWallpaper = false,
                iconPackVersion = iconPackVersion,
                badgeCount = badgeCounts[entry.app.packageName] ?: 0,
                badgeStyle = settings.badgeStyle,
                dragEnabled = allowDragToHome,
                onHoldChange = onHoldChange,
                onDragStart = { pos -> onStartDragAppToHome(entry.app, pos) },
                onDragMove = onDragMoveToHome,
                onDragEnd = onDragEndToHome,
                onDragCancel = onDragCancelToHome,
            )
        }

        is DrawerEntry.FolderEntry -> {
            val totalBadges = remember(entry.apps, badgeCounts) {
                entry.apps.sumOf { badgeCounts[it.packageName] ?: 0 }
            }
            FolderIconTile(
                folderId = entry.folder.id,
                folderName = entry.folder.name,
                apps = entry.apps,
                iconCache = iconCache,
                onClick = { onFolderClick(entry.folder) },
                onLongClick = { onFolderLongClick(entry.folder) },
                iconSize = iconSize,
                showLabel = true,
                onWallpaper = false,
                iconPackVersion = iconPackVersion,
                badgeCount = totalBadges,
                badgeStyle = settings.badgeStyle,
                folderStyle = settings.folderStyle,
            )
        }
    }
}

@Composable
private fun AlphabetFastScrollBar(
    availableLetters: Set<Char>,
    activeLetter: Char?,
    onSelectLetter: (Char) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(22.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.32f))
            .pointerInput(ALPHABET_LETTERS) {
                detectTapGestures(
                    onPress = { offset ->
                        val idx = ((offset.y / size.height.coerceAtLeast(1)) * ALPHABET_LETTERS.size)
                            .toInt()
                            .coerceIn(0, ALPHABET_LETTERS.lastIndex)
                        onSelectLetter(ALPHABET_LETTERS[idx])
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            }
            .pointerInput(ALPHABET_LETTERS) {
                detectVerticalDragGestures(
                    onDragEnd = onRelease,
                    onDragCancel = onRelease,
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val idx = ((change.position.y / size.height.coerceAtLeast(1)) * ALPHABET_LETTERS.size)
                            .toInt()
                            .coerceIn(0, ALPHABET_LETTERS.lastIndex)
                        onSelectLetter(ALPHABET_LETTERS[idx])
                    },
                )
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        ALPHABET_LETTERS.forEach { letter ->
            val isSelected = activeLetter == letter
            val hasApps = availableLetters.contains(letter)
            Text(
                text = letter.toString(),
                fontSize = if (isSelected) 11.sp else 9.sp,
                lineHeight = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    hasApps -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                },
            )
        }
    }
}
