package com.fbarcellos.foxlauncher.ui.drawer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.DrawerFolder
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.components.FolderIconTile
import kotlinx.coroutines.launch
import java.text.Normalizer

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

private fun firstBucketLetter(label: String): Char {
    val normalized = Normalizer.normalize(label.trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    val ch = normalized.firstOrNull()?.uppercaseChar() ?: '#'
    return if (ch in 'A'..'Z') ch else '#'
}

@Composable
fun AppDrawerSheet(
    entries: List<DrawerEntry>,
    allVisibleApps: List<AppInfo>,
    settings: LauncherSettings,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
    badgeCounts: Map<String, Int>,
    hasUpdateAvailable: Boolean,
    isDraggingToHome: Boolean,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onFolderClick: (DrawerFolder) -> Unit,
    onFolderLongClick: (DrawerFolder) -> Unit,
    onStartDragAppToHome: (AppInfo, Offset) -> Unit,
    onDragMoveToHome: (Offset) -> Unit,
    onDragEndToHome: () -> Unit,
    onDragCancelToHome: () -> Unit,
    onSortModeSelect: (DrawerSortMode) -> Unit,
    onCreateDrawerFolder: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderDraft by remember { mutableStateOf("") }
    var activeLetterBubble by remember { mutableStateOf<Char?>(null) }

    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()

    val searchFilteredApps = remember(allVisibleApps, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            allVisibleApps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    // Mapeia cada letra A-Z para o primeiro índice correspondente na lista da gaveta
    val letterIndexMap = remember(entries) {
        val map = LinkedHashMap<Char, Int>()
        entries.forEachIndexed { index, entry ->
            if (entry is DrawerEntry.AppEntry) {
                val bucket = firstBucketLetter(entry.app.label)
                if (!map.containsKey(bucket)) {
                    map[bucket] = index
                }
            }
        }
        map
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

    val scrimAlpha = if (settings.enableBlur) 0.58f else 0.86f
    val showAlphaBar = settings.drawerMode == DrawerMode.VERTICAL &&
        settings.drawerSortMode == DrawerSortMode.ALPHABETICAL &&
        settings.showAlphabetIndex &&
        searchQuery.isBlank() &&
        entries.isNotEmpty()

    val dismissThresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
    var isHoldingTile by remember { mutableStateOf(false) }
    var pullDownOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedPullOffset by animateFloatAsState(
        targetValue = pullDownOffsetPx,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 460f),
        label = "drawerPullDown",
    )
    val blockDrawerGestures by rememberUpdatedState(isDraggingToHome || isHoldingTile)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(isDraggingToHome, isHoldingTile) {
        if (isDraggingToHome || isHoldingTile) {
            pullDownOffsetPx = 0f
        }
    }

    // Captura arrasto para baixo quando a lista vertical chega ao topo (ou na busca),
    // mas NUNCA interfere enquanto o usuário segura/arrasta um app para a Tela Inicial!
    val drawerDismissNestedScroll = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (blockDrawerGestures) {
                    pullDownOffsetPx = 0f
                    return Offset.Zero
                }
                if (pullDownOffsetPx > 0f && available.y < 0f) {
                    val next = (pullDownOffsetPx + available.y).coerceAtLeast(0f)
                    val consumedY = next - pullDownOffsetPx
                    pullDownOffsetPx = next
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !blockDrawerGestures) {
                    pullDownOffsetPx = (pullDownOffsetPx + available.y)
                        .coerceAtMost(dismissThresholdPx * 2.4f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (blockDrawerGestures) {
                    pullDownOffsetPx = 0f
                    return Velocity.Zero
                }
                if (pullDownOffsetPx > 0f) {
                    val shouldDismiss = pullDownOffsetPx >= dismissThresholdPx ||
                        (pullDownOffsetPx > dismissThresholdPx * 0.35f && available.y > 600f)
                    pullDownOffsetPx = 0f
                    if (shouldDismiss) currentOnDismiss()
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
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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
                    searchFilteredApps.firstOrNull()?.let { first -> onAppClick(first) }
                },
                onSortModeSelect = onSortModeSelect,
                onCreateDrawerFolder = {
                    newFolderDraft = ""
                    showNewFolderDialog = true
                },
                hasUpdateAvailable = hasUpdateAvailable,
                onSettingsClick = onSettingsClick,
            )
        }
    }

    // Mantém estrutura fixa de Modifiers (clickable com enabled) para NUNCA cancelar o ponteiro
    // durante o arrasto de um app da gaveta para a Tela Inicial!
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (isDraggingToHome) 0f else 1f }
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
                .graphicsLayer {
                    translationY = if (isDraggingToHome) 0f else animatedPullOffset * 0.55f
                }
                .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha))
                .nestedScroll(drawerDismissNestedScroll)
                .pointerInput(dismissThresholdPx) {
                    detectVerticalDragGestures(
                        onDragStart = { pullDownOffsetPx = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            if (blockDrawerGestures) {
                                pullDownOffsetPx = 0f
                                return@detectVerticalDragGestures
                            }
                            if (dragAmount > 0f || pullDownOffsetPx > 0f) {
                                pullDownOffsetPx = (pullDownOffsetPx + dragAmount)
                                    .coerceIn(0f, dismissThresholdPx * 2.4f)
                            }
                        },
                        onDragEnd = {
                            val shouldDismiss = pullDownOffsetPx >= dismissThresholdPx
                            pullDownOffsetPx = 0f
                            if (shouldDismiss && !blockDrawerGestures) {
                                currentOnDismiss()
                            }
                        },
                        onDragCancel = { pullDownOffsetPx = 0f },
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

            // Conteúdo principal da gaveta
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (searchQuery.isNotBlank()) {
                    if (searchFilteredApps.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Nenhum app corresponde a \"$searchQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(effectiveGridColumns),
                            userScrollEnabled = !isHoldingTile && !isDraggingToHome,
                            contentPadding = PaddingValues(top = 6.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(searchFilteredApps, key = { it.componentKey }) { app ->
                                AppIconTile(
                                    app = app,
                                    iconCache = iconCache,
                                    onClick = { onAppClick(app) },
                                    onLongClick = { onAppLongClick(app) },
                                    iconSize = drawerIconSize,
                                    showLabel = true,
                                    onWallpaper = false,
                                    iconPackVersion = iconPackVersion,
                                    badgeCount = badgeCounts[app.packageName] ?: 0,
                                    badgeStyle = settings.badgeStyle,
                                    dragEnabled = true,
                                    onHoldChange = { isHoldingTile = it },
                                    onDragStart = { pos -> onStartDragAppToHome(app, pos) },
                                    onDragMove = onDragMoveToHome,
                                    onDragEnd = onDragEndToHome,
                                    onDragCancel = onDragCancelToHome,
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
                            items(entries, key = { it.entryId }) { entry ->
                                DrawerEntryTile(
                                    entry = entry,
                                    settings = settings,
                                    iconSize = drawerIconSize,
                                    iconCache = iconCache,
                                    iconPackVersion = iconPackVersion,
                                    badgeCounts = badgeCounts,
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

                        // Barra lateral alfabética A–Z estilo One UI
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

                    // Bolha flutuante da letra ativa ao deslizar na barra A–Z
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
                    // Modo Horizontal Paginado estilo Samsung One UI Home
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
                                items(pageEntries, key = { it.entryId }) { entry ->
                                    DrawerEntryTile(
                                        entry = entry,
                                        settings = settings,
                                        iconSize = drawerIconSize,
                                        iconCache = iconCache,
                                        iconPackVersion = iconPackVersion,
                                        badgeCounts = badgeCounts,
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

            // Barra de busca no rodapé (padrão One UI 6/7 para uso com uma mão)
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
private fun DrawerEntryTile(
    entry: DrawerEntry,
    settings: LauncherSettings,
    iconSize: Dp,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
    badgeCounts: Map<String, Int>,
    onAppClick: (AppInfo) -> Unit,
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
                onClick = { onAppClick(entry.app) },
                onLongClick = { onAppLongClick(entry.app) },
                iconSize = iconSize,
                showLabel = true,
                onWallpaper = false,
                iconPackVersion = iconPackVersion,
                badgeCount = badgeCounts[entry.app.packageName] ?: 0,
                badgeStyle = settings.badgeStyle,
                dragEnabled = true,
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
