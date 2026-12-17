package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.FolderItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionSheet(
    app: AppInfo,
    iconCache: IconMemoryCache,
    isInHome: Boolean,
    isInDock: Boolean,
    isHidden: Boolean,
    folders: List<FolderItem>,
    onDismiss: () -> Unit,
    onToggleHome: () -> Unit,
    onMoveHomeLeft: () -> Unit,
    onMoveHomeRight: () -> Unit,
    onToggleDock: () -> Unit,
    onAddToExistingFolder: (String) -> Unit,
    onCreateFolderWithApp: (String) -> Unit,
    onToggleHidden: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    var showFolderChoice by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 14.dp),
            ) {
                SquircleAppIcon(app = app, iconCache = iconCache, size = 46.dp)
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(6.dp))

            SheetActionItem(
                iconRes = R.drawable.ic_home,
                label = if (isInHome) "Remover da Tela Inicial" else "Adicionar à Tela Inicial",
                onClick = {
                    onToggleHome()
                    onDismiss()
                },
            )

            if (isInHome) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = {
                            onMoveHomeLeft()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("← Mover antes")
                    }
                    TextButton(
                        onClick = {
                            onMoveHomeRight()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Mover depois →")
                    }
                }
            }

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
                label = "Colocar em uma pasta",
                onClick = { showFolderChoice = true },
            )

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

    if (showFolderChoice) {
        AlertDialog(
            onDismissRequest = { showFolderChoice = false },
            title = { Text("Organizar em pasta") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (folders.isNotEmpty()) {
                        Text(
                            text = "Pastas existentes:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        folders.forEach { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onAddToExistingFolder(folder.id)
                                        showFolderChoice = false
                                        onDismiss()
                                    }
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
                                Text(folder.name, style = MaterialTheme.typography.bodyMedium)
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
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        placeholder = { Text("Ex.: Social, Bancos, Jogos") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onCreateFolderWithApp(newFolderName.ifBlank { "Nova pasta" })
                        showFolderChoice = false
                        onDismiss()
                    },
                ) {
                    Text("Criar pasta")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFolderChoice = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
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
            .padding(horizontal = 12.dp, vertical = 13.dp),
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
