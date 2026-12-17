package com.fbarcellos.foxlauncher.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.ui.components.AppIconTile
import com.fbarcellos.foxlauncher.ui.theme.FoxOrange

@Composable
fun AppDrawerSheet(
    apps: List<AppInfo>,
    settings: LauncherSettings,
    iconCache: IconMemoryCache,
    hasUpdateAvailable: Boolean,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onSettingsClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(apps, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    val scrimAlpha = if (settings.enableBlur) 0.56f else 0.84f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = scrimAlpha))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp),
    ) {
        // Alça superior estilo One UI (arrastar para baixo fecha a gaveta)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var totalDrag = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalDrag = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            totalDrag += dragAmount
                            if (totalDrag > 90f) {
                                onDismiss()
                                totalDrag = 0f
                            }
                        },
                    )
                }
                .padding(top = 8.dp, bottom = 10.dp),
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

        DrawerSearchBar(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            onSearchSubmit = {
                filteredApps.firstOrNull()?.let { first ->
                    onAppClick(first)
                }
            },
            hasUpdateAvailable = hasUpdateAvailable,
            onSettingsClick = onSettingsClick,
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (filteredApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (searchQuery.isBlank()) "Nenhum aplicativo encontrado" else "Nenhum app corresponde a \"$searchQuery\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (searchQuery.isNotBlank() || settings.drawerMode == DrawerMode.VERTICAL) {
            // Modo Vertical (ou resultados de busca instantânea)
            LazyVerticalGrid(
                columns = GridCells.Fixed(settings.gridColumns),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                items(
                    items = filteredApps,
                    key = { it.componentKey },
                ) { app ->
                    AppIconTile(
                        app = app,
                        iconCache = iconCache,
                        onClick = { onAppClick(app) },
                        onLongClick = { onAppLongClick(app) },
                        iconSize = if (settings.gridColumns >= 5) 48.dp else 54.dp,
                        showLabel = true,
                        onWallpaper = false,
                    )
                }
            }
        } else {
            // Modo Horizontal Paginado estilo Samsung One UI Home
            val pageSize = (settings.gridColumns * settings.drawerRows).coerceAtLeast(12)
            val pages = remember(filteredApps, pageSize) {
                filteredApps.chunked(pageSize)
            }
            val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { pageIndex ->
                val pageApps = pages.getOrElse(pageIndex) { emptyList() }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(settings.gridColumns),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = pageApps,
                        key = { it.componentKey },
                    ) { app ->
                        AppIconTile(
                            app = app,
                            iconCache = iconCache,
                            onClick = { onAppClick(app) },
                            onLongClick = { onAppLongClick(app) },
                            iconSize = if (settings.gridColumns >= 5) 48.dp else 54.dp,
                            showLabel = true,
                            onWallpaper = false,
                        )
                    }
                }
            }

            // Indicadores de página estilo One UI
            if (pages.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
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
                                    if (active) FoxOrange else Color.White.copy(alpha = 0.35f),
                                ),
                        )
                    }
                }
            }
        }
    }
}
