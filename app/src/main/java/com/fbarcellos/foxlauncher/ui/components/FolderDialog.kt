package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.IconMemoryCache
import com.fbarcellos.foxlauncher.data.model.AppInfo
import com.fbarcellos.foxlauncher.data.model.BadgeStyle
import com.fbarcellos.foxlauncher.data.model.FolderStyle

/**
 * Pasta centralizada estilo Samsung One UI (usada tanto na Home quanto na Gaveta de Apps).
 */
@Composable
fun FolderDialog(
    folderId: String,
    folderName: String,
    folderApps: List<AppInfo>,
    allInstalledApps: List<AppInfo>,
    iconCache: IconMemoryCache,
    iconPackVersion: Int,
    badgeCounts: Map<String, Int>,
    badgeStyle: BadgeStyle,
    folderStyle: FolderStyle = FolderStyle.TRANSLUCENT,
    onDismiss: () -> Unit,
    onAppClick: (AppInfo, Rect?) -> Unit,
    onRemoveAppFromFolder: (AppInfo) -> Unit,
    onAddAppToFolder: (AppInfo) -> Unit,
    onRenameFolder: (String) -> Unit,
    onDeleteFolder: () -> Unit,
) {
    var editingName by remember(folderId) { mutableStateOf(false) }
    var nameDraft by remember(folderId, folderName) { mutableStateOf(folderName) }
    var showAddPicker by remember(folderId) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (editingName) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    singleLine = true,
                    placeholder = { Text("Nome da pasta") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            onRenameFolder(nameDraft)
                            editingName = false
                        },
                    ),
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                onRenameFolder(nameDraft)
                                editingName = false
                            },
                        ) {
                            Text("OK")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(0.85f),
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { editingName = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = "Renomear pasta",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val cardColor = when (folderStyle) {
                FolderStyle.TRANSLUCENT -> MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
                FolderStyle.ACCENT_TINT -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                FolderStyle.DARK_GLASS -> Color(0xE0111317)
                FolderStyle.SOLID_SURFACE -> MaterialTheme.colorScheme.surface
            }
            val cardContentColor = when (folderStyle) {
                FolderStyle.ACCENT_TINT -> MaterialTheme.colorScheme.onPrimaryContainer
                FolderStyle.DARK_GLASS -> Color.White
                else -> MaterialTheme.colorScheme.onSurface
            }

            Surface(
                shape = RoundedCornerShape(32.dp),
                color = cardColor,
                contentColor = cardContentColor,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (folderApps.isEmpty()) {
                        Text(
                            text = "Pasta vazia. Toque em + para adicionar apps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                        ) {
                            items(folderApps, key = { it.componentKey }) { app ->
                                AppIconTile(
                                    app = app,
                                    iconCache = iconCache,
                                    onClick = {
                                        onDismiss()
                                        onAppClick(app, null)
                                    },
                                    onClickWithBounds = { bounds ->
                                        onDismiss()
                                        onAppClick(app, bounds)
                                    },
                                    onLongClick = { onRemoveAppFromFolder(app) },
                                    iconSize = 52.dp,
                                    showLabel = true,
                                    onWallpaper = folderStyle == FolderStyle.DARK_GLASS,
                                    iconPackVersion = iconPackVersion,
                                    badgeCount = badgeCounts[app.packageName] ?: 0,
                                    badgeStyle = badgeStyle,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Segure um ícone para remover desta pasta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(onClick = { showAddPicker = true }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Adicionar")
                        }

                        IconButton(onClick = onDeleteFolder) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = "Excluir pasta",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddPicker) {
        val currentKeys = remember(folderApps) { folderApps.map { it.componentKey }.toSet() }
        val candidates = remember(allInstalledApps, currentKeys) {
            allInstalledApps.filterNot { currentKeys.contains(it.componentKey) }
        }
        AlertDialog(
            onDismissRequest = { showAddPicker = false },
            title = { Text("Adicionar à pasta") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(candidates, key = { it.componentKey }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onAddAppToFolder(app)
                                    showAddPicker = false
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SquircleAppIcon(
                                app = app,
                                iconCache = iconCache,
                                size = 38.dp,
                                iconPackVersion = iconPackVersion,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddPicker = false }) { Text("Fechar") }
            },
        )
    }
}
