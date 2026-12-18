package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.AppShortcutItem
import com.fbarcellos.foxlauncher.data.AppShortcutsHelper
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.DrawerFolder
import com.fbarcellos.foxlauncher.data.model.PlacedFolder

enum class ActionSheetOrigin {
    HOME,
    DOCK,
    DRAWER,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionSheet(
    app: AppInfo,
    origin: ActionSheetOrigin,
    iconCache: IconMemoryCache,
    shortcutsHelper: AppShortcutsHelper,
    iconPackVersion: Int,
    isInHome: Boolean,
    isInDock: Boolean,
    isHidden: Boolean,
    isHomeLayoutLocked: Boolean,
    isCustomDrawerOrder: Boolean,
    homeFolders: List<PlacedFolder>,
    drawerFolders: List<DrawerFolder>,
    onDismiss: () -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onToggleHome: () -> Unit,
    onToggleDock: () -> Unit,
    onRenameApp: (String?) -> Unit,
    onAddToHomeFolder: (String) -> Unit,
    onCreateHomeFolderWithApp: (String) -> Unit,
    onAddToDrawerFolder: (String) -> Unit,
    onCreateDrawerFolderWithApp: (String) -> Unit,
    onMoveInDrawerOrder: (Int) -> Unit,
    onToggleHidden: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    var shortcuts by remember(app.packageName) { mutableStateOf<List<AppShortcutItem>>(emptyList()) }
    var showHomeFolderDialog by remember { mutableStateOf(false) }
    var showDrawerFolderDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember(app.componentKey, app.label) { mutableStateOf(app.label) }
    var newFolderName by remember { mutableStateOf("") }

    LaunchedEffect(app.packageName) {
        shortcuts = shortcutsHelper.loadShortcuts(app.packageName)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp),
            ) {
                SquircleAppIcon(
                    app = app,
                    iconCache = iconCache,
                    size = 46.dp,
                    iconPackVersion = iconPackVersion,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Atalhos rápidos nativos do app (App Shortcuts estilo One UI)
            if (shortcuts.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp)) {
                        Text(
                            text = "Atalhos rápidos",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                        shortcuts.forEach { shortcut ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        onLaunchShortcut(shortcut)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (shortcut.icon != null) {
                                    Image(
                                        bitmap = shortcut.icon,
                                        contentDescription = shortcut.label,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = shortcut.label.take(1).uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = shortcut.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(6.dp))

            if (!isHomeLayoutLocked) {
                SheetActionItem(
                    iconRes = R.drawable.ic_home,
                    label = if (isInHome) "Remover da Tela Inicial" else "Adicionar à Tela Inicial",
                    onClick = {
                        onToggleHome()
                        onDismiss()
                    },
                )

                SheetActionItem(
                    iconRes = R.drawable.ic_add,
                    label = if (isInDock) "Remover do Dock" else "Fixar no Dock inferior",
                    onClick = {
                        onToggleDock()
                        onDismiss()
                    },
                )

                SheetActionItem(
                    iconRes = R.drawable.ic_folder,
                    label = "Colocar em pasta na Tela Inicial",
                    onClick = {
                        newFolderName = ""
                        showHomeFolderDialog = true
                    },
                )
            }

            SheetActionItem(
                iconRes = R.drawable.ic_edit,
                label = "Renomear app",
                onClick = {
                    renameDraft = app.label
                    showRenameDialog = true
                },
            )

            if (origin == ActionSheetOrigin.DRAWER) {
                SheetActionItem(
                    iconRes = R.drawable.ic_folder,
                    label = "Colocar em pasta da Gaveta",
                    onClick = {
                        newFolderName = ""
                        showDrawerFolderDialog = true
                    },
                )

                if (isCustomDrawerOrder) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(
                            onClick = {
                                onMoveInDrawerOrder(-1)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("← Mover antes")
                        }
                        TextButton(
                            onClick = {
                                onMoveInDrawerOrder(1)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Mover depois →")
                        }
                    }
                }
            }

            SheetActionItem(
                iconRes = R.drawable.ic_hide,
                label = if (isHidden) "Mostrar na gaveta" else "Ocultar na gaveta",
                onClick = {
                    onToggleHidden()
                    onDismiss()
                },
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            )

            SheetActionItem(
                iconRes = R.drawable.ic_info,
                label = "Informações do app",
                onClick = {
                    onDismiss()
                    onAppInfo()
                },
            )

            SheetActionItem(
                iconRes = R.drawable.ic_delete,
                label = "Desinstalar",
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    onDismiss()
                    onUninstall()
                },
            )
        }
    }

    if (showRenameDialog) {
        val isCustomized = app.label != app.originalLabel
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Renomear app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it.take(32) },
                        singleLine = true,
                        placeholder = { Text(app.originalLabel) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isCustomized) {
                        TextButton(
                            onClick = {
                                onRenameApp(null)
                                showRenameDialog = false
                                onDismiss()
                            },
                        ) {
                            Text("Restaurar nome original (${app.originalLabel})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = renameDraft.trim()
                        onRenameApp(if (cleaned.isEmpty() || cleaned == app.originalLabel) null else cleaned)
                        showRenameDialog = false
                        onDismiss()
                    },
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancelar") }
            },
        )
    }

    if (showHomeFolderDialog) {
        FolderPickOrCreateDialog(
            title = "Pasta na Tela Inicial",
            existingFolders = homeFolders.map { it.id to it.name },
            newFolderName = newFolderName,
            onNameChange = { newFolderName = it },
            onSelectExisting = { id ->
                onAddToHomeFolder(id)
                showHomeFolderDialog = false
                onDismiss()
            },
            onCreateNew = {
                onCreateHomeFolderWithApp(newFolderName.ifBlank { "Nova pasta" })
                showHomeFolderDialog = false
                onDismiss()
            },
            onDismiss = { showHomeFolderDialog = false },
        )
    }

    if (showDrawerFolderDialog) {
        FolderPickOrCreateDialog(
            title = "Pasta na Gaveta de Apps",
            existingFolders = drawerFolders.map { it.id to it.name },
            newFolderName = newFolderName,
            onNameChange = { newFolderName = it },
            onSelectExisting = { id ->
                onAddToDrawerFolder(id)
                showDrawerFolderDialog = false
                onDismiss()
            },
            onCreateNew = {
                onCreateDrawerFolderWithApp(newFolderName.ifBlank { "Nova pasta" })
                showDrawerFolderDialog = false
                onDismiss()
            },
            onDismiss = { showDrawerFolderDialog = false },
        )
    }
}

@Composable
private fun FolderPickOrCreateDialog(
    title: String,
    existingFolders: List<Pair<String, String>>,
    newFolderName: String,
    onNameChange: (String) -> Unit,
    onSelectExisting: (String) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingFolders.isNotEmpty()) {
                    Text(
                        text = "Pastas existentes:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    existingFolders.forEach { (id, name) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectExisting(id) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_folder),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider()
                }

                Text(
                    text = "Ou criar nova pasta:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = onNameChange,
                    singleLine = true,
                    placeholder = { Text("Ex.: Social, Bancos, Jogos") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateNew) { Text("Criar pasta") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun SheetActionItem(
    iconRes: Int,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
        )
    }
}
