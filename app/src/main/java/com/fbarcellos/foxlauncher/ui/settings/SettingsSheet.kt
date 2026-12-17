package com.fbarcellos.foxlauncher.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.ColorSource
import com.fbarcellos.foxlauncher.data.model.DrawerMode
import com.fbarcellos.foxlauncher.data.model.LauncherSettings
import com.fbarcellos.foxlauncher.data.model.ThemeMode
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import com.fbarcellos.foxlauncher.ui.components.SquircleAppIcon
import com.fbarcellos.foxlauncher.ui.theme.FoxOrange

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: LauncherSettings,
    hiddenApps: List<AppInfo>,
    updateState: UpdateCheckResult,
    iconCache: IconMemoryCache,
    onDrawerModeChange: (DrawerMode) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorSourceChange: (ColorSource) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onDrawerRowsChange: (Int) -> Unit,
    onShowClockChange: (Boolean) -> Unit,
    onEnableBlurChange: (Boolean) -> Unit,
    onShowHomeLabelsChange: (Boolean) -> Unit,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    onCheckUpdatesNow: () -> Unit,
    onDownloadUpdate: (String) -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onToggleWidgetEditMode: () -> Unit,
    onOpenDefaultLauncherSettings: () -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenGitHubRepo: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showHiddenDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Cabeçalho com a raposinha do Fox Launcher
        Row(
            modifier = Modifier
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
                    text = "Versão ${BuildConfig.VERSION_NAME} • Leve e sem anúncios",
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Card de atualizações via GitHub Releases
            SettingsCard(title = "Atualizações (GitHub Releases)") {
                when (updateState) {
                    is UpdateCheckResult.Available -> {
                        Text(
                            text = "Nova versão ${updateState.release.tagName} disponível!",
                            style = MaterialTheme.typography.titleMedium,
                            color = FoxOrange,
                        )
                        if (updateState.release.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = updateState.release.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onDownloadUpdate(
                                    updateState.release.apkDownloadUrl ?: updateState.release.htmlUrl,
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = FoxOrange, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_update),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Baixar APK ${updateState.release.tagName}")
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

                FilledTonalButton(
                    onClick = onCheckUpdatesNow,
                    enabled = updateState != UpdateCheckResult.Checking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Verificar atualizações agora")
                }

                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Verificar automaticamente",
                    subtitle = "Checa silenciosamente 1 vez por dia",
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = onAutoCheckUpdatesChange,
                )
            }

            // Gaveta e Grade
            SettingsCard(title = "Gaveta de Apps e Grade") {
                Text(
                    text = "Estilo da gaveta",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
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

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Colunas de ícones",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4, 5).forEach { cols ->
                        FilterChip(
                            selected = settings.gridColumns == cols,
                            onClick = { onGridColumnsChange(cols) },
                            label = { Text("$cols colunas") },
                        )
                    }
                }

                if (settings.drawerMode == DrawerMode.HORIZONTAL) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Linhas por página na gaveta horizontal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(4, 5, 6).forEach { rows ->
                            FilterChip(
                                selected = settings.drawerRows == rows,
                                onClick = { onDrawerRowsChange(rows) },
                                label = { Text("$rows linhas") },
                            )
                        }
                    }
                }
            }

            // Aparência e Tema
            SettingsCard(title = "Aparência e Cores") {
                Text(
                    text = "Paleta de cores",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.colorSource == ColorSource.DYNAMIC_MATERIAL_YOU,
                        onClick = { onColorSourceChange(ColorSource.DYNAMIC_MATERIAL_YOU) },
                        label = { Text("Material You (Papel de parede)") },
                    )
                    FilterChip(
                        selected = settings.colorSource == ColorSource.FOX_ORANGE,
                        onClick = { onColorSourceChange(ColorSource.FOX_ORANGE) },
                        label = { Text("Laranja Fox") },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Modo do tema",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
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

                Spacer(modifier = Modifier.height(8.dp))
                ToggleRow(
                    title = "Desfoque (Blur) estilo One UI",
                    subtitle = "Aplica desfoque suave ao abrir gaveta e pastas",
                    checked = settings.enableBlur,
                    onCheckedChange = onEnableBlurChange,
                )
            }

            // Tela Inicial e Widgets
            SettingsCard(title = "Tela Inicial e Widgets") {
                ToggleRow(
                    title = "Relógio na tela inicial",
                    subtitle = "Mostra hora e data limpas no topo",
                    checked = settings.showClock,
                    onCheckedChange = onShowClockChange,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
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
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+ Widget")
                    }
                    FilledTonalButton(
                        onClick = {
                            onClose()
                            onToggleWidgetEditMode()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Editar widgets")
                    }
                }
            }

            // Apps Ocultos & Sistema
            SettingsCard(title = "Organização e Sistema") {
                SettingsNavRow(
                    iconRes = R.drawable.ic_hide,
                    title = "Apps ocultos",
                    subtitle = if (hiddenApps.isEmpty()) {
                        "Nenhum app oculto no momento"
                    } else {
                        "${hiddenApps.size} app(s) oculto(s) — toque para gerenciar"
                    },
                    onClick = { showHiddenDialog = true },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                )
                SettingsNavRow(
                    iconRes = R.drawable.ic_wallpaper,
                    title = "Papel de parede",
                    subtitle = "Escolher plano de fundo do sistema",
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
                    title = "Definir como launcher padrão",
                    subtitle = "Abrir configurações de Tela Inicial do Android",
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
            }
        }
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
                                SquircleAppIcon(app = app, iconCache = iconCache, size = 36.dp)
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
                TextButton(onClick = { showHiddenDialog = false }) {
                    Text("Fechar")
                }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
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
