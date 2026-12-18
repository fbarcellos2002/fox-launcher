package com.fbarcellos.foxlauncher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.IconPackInfo
import com.fbarcellos.foxlauncher.data.UpdateChecker
import com.fbarcellos.foxlauncher.data.UpdateDownloader
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.CompatibilityProfile
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.DrawerSortMode
import com.fbarcellos.foxlauncher.data.model.FolderStyle
import com.fbarcellos.foxlauncher.data.model.HomeSwipeDownAction
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.LeftPageMode
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo
import com.fbarcellos.foxlauncher.data.model.SearchBarPosition
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.data.model.UpdateDownloadState
import com.fbarcellos.foxlauncher.ui.components.SquircleAppIcon
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: LauncherSettings,
    hiddenApps: List<AppInfo>,
    installedIconPacks: List<IconPackInfo>,
    iconPackVersion: Int,
    updateState: UpdateCheckResult,
    updateDownloadState: UpdateDownloadState,
    iconCache: IconMemoryCache,
    isNotificationAccessGranted: Boolean,
    isDefaultLauncher: Boolean,
    detectedRomLabel: String,
    onDrawerModeChange: (DrawerMode) -> Unit,
    onSearchBarPositionChange: (SearchBarPosition) -> Unit,
    onDrawerSortModeChange: (DrawerSortMode) -> Unit,
    onShowAlphabetIndexChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorSourceChange: (ColorSource) -> Unit,
    onIconScalePercentChange: (Int) -> Unit,
    onIconPackChange: (String) -> Unit,
    onBadgeStyleChange: (BadgeStyle) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onHomeRowsChange: (Int) -> Unit,
    onDrawerRowsChange: (Int) -> Unit,
    onEnableBlurChange: (Boolean) -> Unit,
    onShowHomeLabelsChange: (Boolean) -> Unit,
    onLeftPageModeChange: (LeftPageMode) -> Unit,
    onCompatibilityProfileChange: (CompatibilityProfile) -> Unit,
    onLockHomeLayoutChange: (Boolean) -> Unit,
    onHomeSwipeDownActionChange: (HomeSwipeDownAction) -> Unit,
    onFolderStyleChange: (FolderStyle) -> Unit,
    onShowRecentAppsInDrawerChange: (Boolean) -> Unit,
    onLockHiddenAppsChange: (Boolean) -> Unit,
    onRequestHiddenAppsUnlock: (onUnlocked: () -> Unit) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onStartUpdateDownload: (ReleaseInfo) -> Unit,
    onInstallDownloadedUpdate: (String) -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onToggleWidgetEditMode: () -> Unit,
    onOpenPageManager: () -> Unit,
    onAddHomePage: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenDefaultLauncherSettings: () -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenSelfAppSettings: () -> Unit,
    onOpenGitHubRepo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showHiddenDialog by remember { mutableStateOf(false) }
    var showIconPackDialog by remember { mutableStateOf(false) }
    var showChangelogDialog by remember { mutableStateOf(false) }

    val activeIconPackLabel = remember(settings.iconPackPackage, installedIconPacks) {
        if (settings.iconPackPackage.isBlank()) {
            "Padrão do sistema"
        } else {
            installedIconPacks.firstOrNull { it.packageName == settings.iconPackPackage }?.label
                ?: settings.iconPackPackage
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Cabeçalho com a raposinha do Fox Launcher
        Row(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_fox_logo),
                contentDescription = "Fox Launcher",
                modifier = Modifier.size(44.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Fox Launcher",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME} • Felipe Barcellos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Fechar configurações",
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Card de destaque no topo para definir como launcher padrão em 1 toque (ROLE_HOME)
            if (!isDefaultLauncher) {
                SettingsCard(title = "Launcher padrão") {
                    Text(
                        text = "O Fox Launcher ainda não está definido como tela inicial padrão. Ative para usar o botão Home e App Shortcuts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onOpenDefaultLauncherSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_home),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Definir Fox Launcher como padrão")
                    }
                }
            }

            // Card de atualizações via GitHub Releases
            SettingsCard(title = "Atualizações") {
                when (updateState) {
                    is UpdateCheckResult.Available -> {
                        val release = updateState.release
                        val readyDownload = (updateDownloadState as? UpdateDownloadState.ReadyToInstall)
                            ?.takeIf { it.tagName == release.tagName }

                        Text(
                            text = "Nova versão ${release.tagName} disponível!",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (release.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = release.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        when {
                            updateDownloadState is UpdateDownloadState.Downloading -> {
                                if (updateDownloadState.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { (updateDownloadState.percent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Baixando ${release.tagName}... ${updateDownloadState.percent}% (${UpdateDownloader.formatBytes(updateDownloadState.downloadedBytes)} / ${UpdateDownloader.formatBytes(updateDownloadState.totalBytes)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Baixando ${release.tagName}... ${UpdateDownloader.formatBytes(updateDownloadState.downloadedBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onCancelUpdateDownload,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Cancelar download")
                                }
                            }

                            readyDownload != null -> {
                                Button(
                                    onClick = { onInstallDownloadedUpdate(readyDownload.apkFilePath) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_update),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Instalar ${release.tagName}")
                                }
                            }

                            else -> {
                                if (updateDownloadState is UpdateDownloadState.Error) {
                                    Text(
                                        text = "Falha no download: ${updateDownloadState.message}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                }
                                Button(
                                    onClick = {
                                        if (release.apkDownloadUrl != null) {
                                            onStartUpdateDownload(release)
                                        } else {
                                            onOpenReleasePage(release.htmlUrl)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_update),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val sizeHint = if (release.apkSizeBytes > 0L) {
                                        " (${UpdateDownloader.formatBytes(release.apkSizeBytes)})"
                                    } else {
                                        ""
                                    }
                                    Text(
                                        if (release.apkDownloadUrl != null) {
                                            "Baixar e instalar ${release.tagName}$sizeHint"
                                        } else {
                                            "Ver ${release.tagName} no GitHub"
                                        },
                                    )
                                }
                                TextButton(
                                    onClick = { onOpenReleasePage(release.htmlUrl) },
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Text("Abrir página no GitHub", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    UpdateCheckResult.Checking -> {
                        Text(
                            text = "Verificando novas releases no GitHub...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    UpdateCheckResult.UpToDate -> {
                        Text(
                            text = "Você já está na versão mais recente (v${BuildConfig.VERSION_NAME}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    is UpdateCheckResult.Error -> {
                        Text(
                            text = "Não foi possível verificar agora: ${updateState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    UpdateCheckResult.Idle -> {
                        Text(
                            text = "Acompanha novas versões diretamente do repositório no GitHub.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onCheckUpdatesNow,
                        enabled = updateState != UpdateCheckResult.Checking &&
                            updateDownloadState !is UpdateDownloadState.Downloading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Verificar agora", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { showChangelogDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Log de versões", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Verificar automaticamente",
                    subtitle = "Checa silenciosamente 1 vez por dia",
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = onAutoCheckUpdatesChange,
                )
            }

            // Gaveta de Apps e Grade
            SettingsCard(title = "Gaveta de Apps e Grade") {
                SectionSubLabel("Estilo da gaveta")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.drawerMode == DrawerMode.VERTICAL,
                        onClick = { onDrawerModeChange(DrawerMode.VERTICAL) },
                        label = { Text("Vertical contínua") },
                    )
                    FilterChip(
                        selected = settings.drawerMode == DrawerMode.HORIZONTAL,
                        onClick = { onDrawerModeChange(DrawerMode.HORIZONTAL) },
                        label = { Text("Horizontal (One UI)") },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                SectionSubLabel("Posição da barra de busca")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.searchBarPosition == SearchBarPosition.BOTTOM,
                        onClick = { onSearchBarPositionChange(SearchBarPosition.BOTTOM) },
                        label = { Text("Rodapé (One UI)") },
                    )
                    FilterChip(
                        selected = settings.searchBarPosition == SearchBarPosition.TOP,
                        onClick = { onSearchBarPositionChange(SearchBarPosition.TOP) },
                        label = { Text("Topo") },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                SectionSubLabel("Ordenação da gaveta")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.drawerSortMode == DrawerSortMode.ALPHABETICAL,
                        onClick = { onDrawerSortModeChange(DrawerSortMode.ALPHABETICAL) },
                        label = { Text("Alfabética (A–Z)") },
                    )
                    FilterChip(
                        selected = settings.drawerSortMode == DrawerSortMode.CUSTOM,
                        onClick = { onDrawerSortModeChange(DrawerSortMode.CUSTOM) },
                        label = { Text("Personalizada") },
                    )
                }

                if (settings.drawerMode == DrawerMode.VERTICAL && settings.drawerSortMode == DrawerSortMode.ALPHABETICAL) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ToggleRow(
                        title = "Índice lateral A–Z",
                        subtitle = "Barra rápida na borda direita para pular letras",
                        checked = settings.showAlphabetIndex,
                        onCheckedChange = onShowAlphabetIndexChange,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                SectionSubLabel("Colunas da grade")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 5, 6).forEach { cols ->
                        FilterChip(
                            selected = settings.gridColumns == cols,
                            onClick = { onGridColumnsChange(cols) },
                            label = { Text("$cols colunas") },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                SectionSubLabel("Linhas na Tela Inicial")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 5, 6, 7).forEach { rows ->
                        FilterChip(
                            selected = settings.homeRows == rows,
                            onClick = { onHomeRowsChange(rows) },
                            label = { Text("$rows linhas") },
                        )
                    }
                }

                if (settings.drawerMode == DrawerMode.HORIZONTAL) {
                    Spacer(modifier = Modifier.height(10.dp))
                    SectionSubLabel("Linhas por página na gaveta horizontal")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(4, 5, 6, 7).forEach { rows ->
                            FilterChip(
                                selected = settings.drawerRows == rows,
                                onClick = { onDrawerRowsChange(rows) },
                                label = { Text("$rows linhas") },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Apps recentes na gaveta",
                    subtitle = "Exibe seus últimos apps abertos em uma faixa rápida no topo",
                    checked = settings.showRecentAppsInDrawer,
                    onCheckedChange = onShowRecentAppsInDrawerChange,
                )
            }

            // Aparência, Ícones Temáticos e Icon Packs
            SettingsCard(title = "Aparência e Ícones") {
                SectionSubLabel("Paleta de cores")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.colorSource == ColorSource.DYNAMIC_MATERIAL_YOU,
                        onClick = { onColorSourceChange(ColorSource.DYNAMIC_MATERIAL_YOU) },
                        label = { Text("Material You") },
                    )
                    FilterChip(
                        selected = settings.colorSource == ColorSource.FOX_ORANGE,
                        onClick = { onColorSourceChange(ColorSource.FOX_ORANGE) },
                        label = { Text("Laranja Fox") },
                    )
                    FilterChip(
                        selected = settings.colorSource == ColorSource.AMORZINHO_BLUE,
                        onClick = { onColorSourceChange(ColorSource.AMORZINHO_BLUE) },
                        label = { Text("Amorzinho 💙") },
                    )
                    FilterChip(
                        selected = settings.colorSource == ColorSource.CRIMSON_MONO,
                        onClick = { onColorSourceChange(ColorSource.CRIMSON_MONO) },
                        label = { Text("Vermelho & Preto") },
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                SectionSubLabel("Modo do tema")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeMode.SYSTEM to "Sistema",
                        ThemeMode.LIGHT to "Claro",
                        ThemeMode.DARK to "Escuro",
                        ThemeMode.AMOLED to "AMOLED",
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(label) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                SectionSubLabel("Tamanho dos ícones (${settings.iconScalePercent}%)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        75 to "Pequeno",
                        85 to "Compacto",
                        95 to "Médio",
                        105 to "Grande",
                    ).forEach { (pct, label) ->
                        FilterChip(
                            selected = settings.iconScalePercent in (pct - 3)..(pct + 3),
                            onClick = { onIconScalePercentChange(pct) },
                            label = { Text(label) },
                        )
                    }
                }
                Slider(
                    value = settings.iconScalePercent.toFloat(),
                    onValueChange = { onIconScalePercentChange(it.roundToInt()) },
                    valueRange = 65f..115f,
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )

                SettingsNavRow(
                    iconRes = R.drawable.ic_palette,
                    title = "Pacote de ícones (Icon Pack)",
                    subtitle = activeIconPackLabel,
                    onClick = { showIconPackDialog = true },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )

                ToggleRow(
                    title = "Desfoque (Blur) estilo One UI",
                    subtitle = "Desfoque suave ao abrir gaveta e pastas",
                    checked = settings.enableBlur,
                    onCheckedChange = onEnableBlurChange,
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )

                SectionSubLabel("Estilo visual das pastas")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FolderStyle.TRANSLUCENT to "Translúcido",
                        FolderStyle.ACCENT_TINT to "Cor do tema",
                        FolderStyle.DARK_GLASS to "Vidro escuro",
                        FolderStyle.SOLID_SURFACE to "Sólido",
                    ).forEach { (style, label) ->
                        FilterChip(
                            selected = settings.folderStyle == style,
                            onClick = { onFolderStyleChange(style) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // Badges de Notificação
            SettingsCard(title = "Notificações") {
                SectionSubLabel("Badges nos ícones")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        BadgeStyle.OFF to "Desativado",
                        BadgeStyle.DOT to "Bolinha",
                        BadgeStyle.COUNT to "Número",
                    ).forEach { (style, label) ->
                        FilterChip(
                            selected = settings.badgeStyle == style,
                            onClick = { onBadgeStyleChange(style) },
                            label = { Text(label) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                SettingsNavRow(
                    iconRes = R.drawable.ic_notifications,
                    title = "Acesso a notificações",
                    subtitle = if (isNotificationAccessGranted) {
                        "Ativo — badges funcionando nos ícones"
                    } else {
                        "Toque para autorizar badges de notificação"
                    },
                    onClick = onOpenNotificationAccessSettings,
                )
            }

            // Tela Inicial, Páginas e Widgets
            SettingsCard(title = "Tela Inicial, Páginas e Widgets") {
                SectionSubLabel("Página à esquerda (deslizar para a direita na Home)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.leftPageMode == LeftPageMode.NOTES,
                        onClick = { onLeftPageModeChange(LeftPageMode.NOTES) },
                        label = { Text("Bloco de notas") },
                    )
                    FilterChip(
                        selected = settings.leftPageMode == LeftPageMode.EXTRA_HOME_PAGE,
                        onClick = { onLeftPageModeChange(LeftPageMode.EXTRA_HOME_PAGE) },
                        label = { Text("Página extra") },
                    )
                    FilterChip(
                        selected = settings.leftPageMode == LeftPageMode.OFF,
                        onClick = { onLeftPageModeChange(LeftPageMode.OFF) },
                        label = { Text("Desativado") },
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SectionSubLabel("Gesto: deslizar para baixo na Home")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        HomeSwipeDownAction.NOTIFICATIONS to "Notificações",
                        HomeSwipeDownAction.SEARCH_DRAWER to "Buscar apps",
                        HomeSwipeDownAction.OPEN_NOTES to "Abrir Notas",
                    ).forEach { (action, label) ->
                        FilterChip(
                            selected = settings.homeSwipeDownAction == action,
                            onClick = { onHomeSwipeDownActionChange(action) },
                            label = { Text(label) },
                        )
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                ToggleRow(
                    title = "Travar layout da Tela Inicial",
                    subtitle = "Impede mover ou remover ícones, pastas e widgets por acidente",
                    checked = settings.lockHomeLayout,
                    onCheckedChange = onLockHomeLayoutChange,
                )
                ToggleRow(
                    title = "Nomes dos apps na Home",
                    subtitle = "Exibe rótulos abaixo dos ícones da tela inicial",
                    checked = settings.showAppLabelsOnHome,
                    onCheckedChange = onShowHomeLabelsChange,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            onClose()
                            onOpenWidgetPicker()
                        },
                        enabled = !settings.lockHomeLayout,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+ Widget")
                    }
                    FilledTonalButton(
                        onClick = {
                            onClose()
                            onToggleWidgetEditMode()
                        },
                        enabled = !settings.lockHomeLayout,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Editar/Empilhar")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            onClose()
                            onOpenPageManager()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Gerenciar páginas")
                    }
                    FilledTonalButton(
                        onClick = {
                            onAddHomePage()
                            onClose()
                        },
                        enabled = !settings.lockHomeLayout,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+ Nova página")
                    }
                }
            }

            // Organização e Sistema
            SettingsCard(title = "Organização e Sistema") {
                SectionSubLabel("Compatibilidade do sistema ($detectedRomLabel)")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.compatibilityProfile == CompatibilityProfile.AUTO,
                        onClick = { onCompatibilityProfileChange(CompatibilityProfile.AUTO) },
                        label = { Text("Automático") },
                    )
                    FilterChip(
                        selected = settings.compatibilityProfile == CompatibilityProfile.MAXIMUM_FLUIDITY,
                        onClick = { onCompatibilityProfileChange(CompatibilityProfile.MAXIMUM_FLUIDITY) },
                        label = { Text("Máxima fluidez") },
                    )
                    FilterChip(
                        selected = settings.compatibilityProfile == CompatibilityProfile.FULL_VISUAL,
                        onClick = { onCompatibilityProfileChange(CompatibilityProfile.FULL_VISUAL) },
                        label = { Text("Visual completo") },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (settings.compatibilityProfile) {
                        CompatibilityProfile.AUTO ->
                            "Ajusta automaticamente desfoque de janela e taxa de atualização para este sistema."
                        CompatibilityProfile.MAXIMUM_FLUIDITY ->
                            "Desativa desfoques pesados de GPU/janela para máxima estabilidade em qualquer aparelho."
                        CompatibilityProfile.FULL_VISUAL ->
                            "Mantém todos os efeitos visuais e tentativa de trava de 120Hz suportados pelo aparelho."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SettingsNavRow(
                    iconRes = R.drawable.ic_settings,
                    title = "Bateria e segundo plano",
                    subtitle = "Defina \"Sem restrições\" se o sistema fechar o launcher na limpeza",
                    onClick = onOpenSelfAppSettings,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SettingsNavRow(
                    iconRes = R.drawable.ic_hide,
                    title = if (settings.lockHiddenApps) "Apps ocultos (Protegido)" else "Apps ocultos",
                    subtitle = if (hiddenApps.isEmpty()) {
                        "Nenhum app oculto no momento"
                    } else {
                        "${hiddenApps.size} app(s) oculto(s) — toque para gerenciar"
                    },
                    onClick = {
                        if (settings.lockHiddenApps) {
                            onRequestHiddenAppsUnlock { showHiddenDialog = true }
                        } else {
                            showHiddenDialog = true
                        }
                    },
                )
                ToggleRow(
                    title = "Proteger apps ocultos com biometria/PIN",
                    subtitle = "Solicita desbloqueio do aparelho ao abrir a lista de ocultos",
                    checked = settings.lockHiddenApps,
                    onCheckedChange = { wantLock ->
                        if (wantLock) {
                            onRequestHiddenAppsUnlock { onLockHiddenAppsChange(true) }
                        } else {
                            onRequestHiddenAppsUnlock { onLockHiddenAppsChange(false) }
                        }
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SectionSubLabel("Backup e restauração completa (.json)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Exportar backup", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Restaurar backup", style = MaterialTheme.typography.labelMedium)
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SettingsNavRow(
                    iconRes = R.drawable.ic_wallpaper,
                    title = "Papel de parede",
                    subtitle = "Bloqueio e Tela Inicial lado a lado",
                    onClick = {
                        onClose()
                        onOpenWallpaperPicker()
                    },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SettingsNavRow(
                    iconRes = R.drawable.ic_home,
                    title = if (isDefaultLauncher) "Launcher padrão (Ativo ✓)" else "Definir como launcher padrão",
                    subtitle = if (isDefaultLauncher) {
                        "Fox Launcher é sua tela inicial padrão — toque para alterar"
                    } else {
                        "Toque para definir como tela inicial padrão"
                    },
                    onClick = onOpenDefaultLauncherSettings,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SettingsNavRow(
                    iconRes = R.drawable.ic_info,
                    title = "Projeto no GitHub",
                    subtitle = "github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                    onClick = onOpenGitHubRepo,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                Text(
                    text = "Desenvolvido por Felipe Barcellos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showChangelogDialog) {
        ReleaseChangelogDialog(
            onDismiss = { showChangelogDialog = false },
        )
    }

    if (showIconPackDialog) {
        AlertDialog(
            onDismissRequest = { showIconPackDialog = false },
            title = { Text("Pacote de ícones") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onIconPackChange("")
                                showIconPackDialog = false
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (settings.iconPackPackage.isBlank()) "✓ Padrão do sistema" else "Padrão do sistema",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }

                    if (installedIconPacks.isEmpty()) {
                        Text(
                            text = "Nenhum Icon Pack compatível encontrado. Instale qualquer pacote de ícones padrão (ex.: OneYou, Whicons, CandyCons, Delta) na Play Store para aparecer aqui.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    } else {
                        installedIconPacks.forEach { pack ->
                            val selected = settings.iconPackPackage == pack.packageName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onIconPackChange(pack.packageName)
                                        showIconPackDialog = false
                                    }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (selected) "✓ ${pack.label}" else pack.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIconPackDialog = false }) { Text("Fechar") }
            },
        )
    }

    if (showHiddenDialog) {
        AlertDialog(
            onDismissRequest = { showHiddenDialog = false },
            title = { Text("Apps ocultos") },
            text = {
                if (hiddenApps.isEmpty()) {
                    Text(
                        text = "Para ocultar um app, segure o ícone dele na gaveta e escolha \"Ocultar na gaveta\".",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                        items(hiddenApps, key = { it.componentKey }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SquircleAppIcon(
                                    app = app,
                                    iconCache = iconCache,
                                    size = 36.dp,
                                    iconPackVersion = iconPackVersion,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { onUnhideApp(app) }) {
                                    Text("Exibir")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHiddenDialog = false }) { Text("Fechar") }
            },
        )
    }
}

@Composable
private fun SectionSubLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun ReleaseChangelogDialog(
    onDismiss: () -> Unit,
) {
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var releases by remember { mutableStateOf<List<ReleaseInfo>>(emptyList()) }

    LaunchedEffect(Unit) {
        val result = UpdateChecker.fetchReleaseHistory(limit = 15)
        result.onSuccess { list ->
            releases = list
            errorMessage = null
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "Sem conexão com o GitHub"
        }
        isLoading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log de atualizações") },
        text = {
            when {
                isLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Carregando histórico...", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                errorMessage != null -> {
                    Text(
                        text = "Não foi possível carregar o histórico agora: $errorMessage",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                releases.isEmpty() -> {
                    Text(
                        text = "Nenhuma versão publicada ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(releases, key = { it.tagName }) { rel ->
                            val isCurrent = rel.versionName == BuildConfig.VERSION_NAME
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (isCurrent) "${rel.tagName} (atual)" else rel.tagName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (rel.publishedAt.isNotBlank()) {
                                        Text(
                                            text = rel.publishedAt,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (rel.releaseNotes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = rel.releaseNotes,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
