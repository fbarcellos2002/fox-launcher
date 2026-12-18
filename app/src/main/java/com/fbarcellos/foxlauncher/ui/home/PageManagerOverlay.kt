package com.fbarcellos.foxlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.LauncherPreferences
import com.fbarcellos.foxlauncher.data.model.HomeItem
import com.fbarcellos.foxlauncher.data.model.PlacedApp
import com.fbarcellos.foxlauncher.data.model.PlacedFolder
import com.fbarcellos.foxlauncher.data.model.PlacedWidgetStack

/**
 * Visão Geral de Páginas estilo One UI (aberta com gesto de pinça na Home ou pelo menu rápido):
 * permite definir qual página é a principal, reordenar páginas levando todos os itens junto,
 * adicionar novas páginas e remover páginas vazias.
 */
@Composable
fun PageManagerOverlay(
    pageCount: Int,
    defaultPageIndex: Int,
    currentLogicalPage: Int,
    homeItems: List<HomeItem>,
    isLocked: Boolean,
    onSelectPage: (Int) -> Unit,
    onSetDefaultPage: (Int) -> Unit,
    onSwapPages: (Int, Int) -> Unit,
    onAddPage: () -> Unit,
    onRemoveEmptyPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val safePages = pageCount.coerceAtLeast(1)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Páginas da Tela Inicial",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        text = if (isLocked) {
                            "Layout travado — toque em uma página para navegar"
                        } else {
                            "Defina a página principal ou reorganize a ordem"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Fechar",
                        tint = Color.White,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(safePages) { pageIdx ->
                    val pageItems = homeItems.filter { it.page == pageIdx }
                    val appCount = pageItems.count { it is PlacedApp }
                    val folderCount = pageItems.count { it is PlacedFolder }
                    val widgetCount = pageItems.count { it is PlacedWidgetStack }
                    val isDefault = pageIdx == defaultPageIndex
                    val isCurrent = pageIdx == currentLogicalPage
                    val isEmpty = pageItems.isEmpty()

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .width(190.dp)
                            .border(
                                width = if (isDefault) 2.dp else 1.dp,
                                color = if (isDefault) {
                                    MaterialTheme.colorScheme.primary
                                } else if (isCurrent) {
                                    Color.White.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                },
                                shape = RoundedCornerShape(24.dp),
                            )
                            .clip(RoundedCornerShape(24.dp))
                            .clickable {
                                onSelectPage(pageIdx)
                                onDismiss()
                            },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Página ${pageIdx + 1}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (isDefault) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_home),
                                        contentDescription = "Página principal",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isEmpty) {
                                    Text(
                                        text = "Página vazia",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        if (appCount > 0) {
                                            Text("$appCount app(s)", style = MaterialTheme.typography.labelMedium)
                                        }
                                        if (folderCount > 0) {
                                            Text("$folderCount pasta(s)", style = MaterialTheme.typography.labelMedium)
                                        }
                                        if (widgetCount > 0) {
                                            Text("$widgetCount widget(s)", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }

                            if (!isLocked) {
                                if (!isDefault) {
                                    FilledTonalButton(
                                        onClick = { onSetDefaultPage(pageIdx) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_home),
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Definir principal", style = MaterialTheme.typography.labelSmall)
                                    }
                                } else {
                                    Text(
                                        text = "✓ Página principal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = { onSwapPages(pageIdx, pageIdx - 1) },
                                        enabled = pageIdx > 0,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("←")
                                    }
                                    if (isEmpty && safePages > 1) {
                                        IconButton(
                                            onClick = { onRemoveEmptyPage(pageIdx) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_delete),
                                                contentDescription = "Remover página vazia",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = { onSwapPages(pageIdx, pageIdx + 1) },
                                        enabled = pageIdx < safePages - 1,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("→")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isLocked && safePages < LauncherPreferences.MAX_HOME_PAGES) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onAddPage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Adicionar nova página")
                }
            }
        }
    }
}
