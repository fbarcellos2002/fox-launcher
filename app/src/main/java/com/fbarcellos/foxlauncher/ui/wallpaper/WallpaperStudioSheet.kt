package com.fbarcellos.foxlauncher.ui.wallpaper

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.wallpaper.WallpaperHelper
import com.fbarcellos.foxlauncher.wallpaper.WallpaperTarget

/**
 * Estúdio próprio de Papel de Parede do Fox Launcher:
 * - Aplica fotos direto na Tela Inicial, Tela de Bloqueio ou Ambas (sem abrir loja de fabricante).
 * - Suporta vídeo em movimento sem som (Live Wallpaper nativo + opção integrada direto na Home).
 */
@Composable
fun WallpaperStudioSheet(
    selectedImageUri: Uri?,
    hasSavedVideo: Boolean,
    videoVersion: Int,
    homeVideoWallpaperEnabled: Boolean,
    isBusy: Boolean,
    onPickImage: () -> Unit,
    onApplyImage: (Uri, WallpaperTarget) -> Unit,
    onPickVideo: () -> Unit,
    onApplyLiveVideoWallpaper: () -> Unit,
    onToggleHomeVideoWallpaper: (Boolean) -> Unit,
    onRemoveVideo: () -> Unit,
    onOpenSystemPickerFallback: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var imagePreview by remember(selectedImageUri) { mutableStateOf<Bitmap?>(null) }
    var videoThumbnail by remember(hasSavedVideo, videoVersion) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(selectedImageUri) {
        imagePreview = if (selectedImageUri != null) {
            WallpaperHelper.loadPreviewBitmap(context, selectedImageUri)
        } else {
            null
        }
    }

    LaunchedEffect(hasSavedVideo, videoVersion) {
        videoThumbnail = if (hasSavedVideo) {
            WallpaperHelper.loadVideoThumbnail(context)
        } else {
            null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Cabeçalho
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Papel de Parede",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Definir direto pela galeria, sem loja de temas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Fechar papel de parede",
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
            // Cartão 1: Foto / Imagem estática
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Foto ou Imagem",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Escolha qualquer imagem do celular e aplique direto na Tela Inicial, Tela de Bloqueio ou em ambas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val previewBmp = imagePreview
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = "Prévia do papel de parede",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    FilledTonalButton(
                        onClick = onPickImage,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_wallpaper),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedImageUri == null) "Escolher imagem da galeria" else "Trocar imagem")
                    }

                    if (selectedImageUri != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onApplyImage(selectedImageUri, WallpaperTarget.HOME) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Inicial", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onApplyImage(selectedImageUri, WallpaperTarget.LOCK) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Bloqueio", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onApplyImage(selectedImageUri, WallpaperTarget.BOTH) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Aplicando...")
                            } else {
                                Text("Aplicar na Tela Inicial e Bloqueio")
                            }
                        }
                    }
                }
            }

            // Cartão 2: Vídeo em movimento (sem som)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Vídeo em movimento (sem som)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Use qualquer vídeo MP4/WebM como papel de parede animado mudo. Ele pausa automaticamente ao apagar a tela ou abrir outro app para economizar bateria.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val thumbBmp = videoThumbnail
                    if (thumbBmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        ) {
                            Image(
                                bitmap = thumbBmp.asImageBitmap(),
                                contentDescription = "Prévia do vídeo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = "Vídeo salvo • Sem som",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    FilledTonalButton(
                        onClick = onPickVideo,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (hasSavedVideo) "Escolher outro vídeo" else "Escolher vídeo da galeria")
                    }

                    if (hasSavedVideo) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onApplyLiveVideoWallpaper,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Aplicar na Tela Inicial e Bloqueio")
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Vídeo direto no fundo da Home",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "Alternativa integrada caso o sistema bloqueie Live Wallpapers",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = homeVideoWallpaperEnabled,
                                onCheckedChange = onToggleHomeVideoWallpaper,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(
                            onClick = onRemoveVideo,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text("Remover vídeo salvo", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Opção discreta caso queira usar o seletor padrão do sistema
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TextButton(onClick = onOpenSystemPickerFallback) {
                    Text(
                        text = "Abrir seletor padrão do sistema",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
