package com.fbarcellos.foxlauncher.ui.wallpaper

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.wallpaper.WallpaperCropSpec
import com.fbarcellos.foxlauncher.wallpaper.WallpaperHelper
import com.fbarcellos.foxlauncher.wallpaper.WallpaperTarget
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Estúdio próprio de Papel de Parede do Fox Launcher:
 * - Visualização lado a lado de Tela de Bloqueio e Tela Inicial na proporção exata do aparelho.
 * - Escolha fotos independentes (ou a mesma nas duas) direto da galeria, sem loja de fabricante.
 * - Ajuste ao vivo de posição (arrastar) e zoom (pinça ou controle deslizante) antes de salvar.
 */
@Composable
fun WallpaperStudioSheet(
    lockDraftFile: File?,
    homeDraftFile: File?,
    draftRevision: Int,
    lockCrop: WallpaperCropSpec,
    homeCrop: WallpaperCropSpec,
    savedPreviewTick: Int,
    isBusy: Boolean,
    onPickImageFor: (WallpaperTarget) -> Unit,
    onUpdateCrop: (WallpaperTarget, WallpaperCropSpec) -> Unit,
    onCopyImageToOther: (from: WallpaperTarget) -> Unit,
    onClearSelection: (WallpaperTarget) -> Unit,
    onSaveChanges: () -> Unit,
    onOpenSystemPickerFallback: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp
    val screenAspect = remember(context) { WallpaperHelper.getScreenAspectRatio(context) }
    val previewMaxHeight = if (isLandscape) {
        (config.screenHeightDp * 0.62f).dp.coerceIn(150.dp, 340.dp)
    } else {
        (config.screenHeightDp * 0.44f).dp.coerceIn(200.dp, 390.dp)
    }

    var focusedTarget by remember { mutableStateOf(WallpaperTarget.LOCK) }
    var showMockupGuides by remember { mutableStateOf(true) }

    LaunchedEffect(lockDraftFile, draftRevision) {
        if (lockDraftFile != null) focusedTarget = WallpaperTarget.LOCK
    }
    LaunchedEffect(homeDraftFile, draftRevision) {
        if (homeDraftFile != null) focusedTarget = WallpaperTarget.HOME
    }

    var lockSelectedBmp by remember { mutableStateOf<Bitmap?>(null) }
    var homeSelectedBmp by remember { mutableStateOf<Bitmap?>(null) }
    var isLoadingLock by remember { mutableStateOf(false) }
    var isLoadingHome by remember { mutableStateOf(false) }
    var lockSavedBmp by remember(savedPreviewTick) { mutableStateOf<Bitmap?>(null) }
    var homeSavedBmp by remember(savedPreviewTick) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(lockDraftFile, draftRevision) {
        if (lockDraftFile != null) {
            isLoadingLock = true
            lockSelectedBmp = WallpaperHelper.loadDraftPreview(lockDraftFile)
            isLoadingLock = false
        } else {
            lockSelectedBmp = null
            isLoadingLock = false
        }
    }
    LaunchedEffect(homeDraftFile, draftRevision) {
        if (homeDraftFile != null) {
            isLoadingHome = true
            homeSelectedBmp = WallpaperHelper.loadDraftPreview(homeDraftFile)
            isLoadingHome = false
        } else {
            homeSelectedBmp = null
            isLoadingHome = false
        }
    }
    LaunchedEffect(savedPreviewTick) {
        lockSavedBmp = WallpaperHelper.loadSavedPreview(context, WallpaperTarget.LOCK)
        homeSavedBmp = WallpaperHelper.loadSavedPreview(context, WallpaperTarget.HOME)
    }

    val lockDisplayImg = remember(lockSelectedBmp, lockSavedBmp) {
        (lockSelectedBmp ?: lockSavedBmp)?.asImageBitmap()
    }
    val homeDisplayImg = remember(homeSelectedBmp, homeSavedBmp) {
        (homeSelectedBmp ?: homeSavedBmp)?.asImageBitmap()
    }

    val hasPendingLock = lockDraftFile != null && lockSelectedBmp != null
    val hasPendingHome = homeDraftFile != null && homeSelectedBmp != null
    val hasAnyPending = hasPendingLock || hasPendingHome

    val focusedHasEditablePhoto = if (focusedTarget == WallpaperTarget.LOCK) hasPendingLock else hasPendingHome
    val focusedCrop = if (focusedTarget == WallpaperTarget.LOCK) lockCrop else homeCrop

    val now = remember { Date() }
    val locale = remember { Locale.forLanguageTag("pt-BR") }
    val previewTime = remember(now) { SimpleDateFormat("HH:mm", locale).format(now) }
    val previewDate = remember(now) { SimpleDateFormat("EEE, d MMM", locale).format(now) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.98f))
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
        // Cabeçalho
        Row(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = if (isLandscape) 6.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Papel de Parede",
                    style = if (isLandscape) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Compare e ajuste Bloqueio e Tela Inicial lado a lado",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Fechar papel de parede",
                )
            }
        }

        val previewsRow: @Composable (Modifier) -> Unit = { rowMod ->
            Row(
                modifier = rowMod.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                WallpaperPhonePreviewCard(
                    title = "Bloqueio",
                    badgeText = when {
                        hasPendingLock -> "Nova"
                        lockSavedBmp != null -> "Atual"
                        else -> null
                    },
                    imageBitmap = lockDisplayImg,
                    isLoading = isLoadingLock,
                    crop = if (hasPendingLock) lockCrop else WallpaperCropSpec(),
                    editable = hasPendingLock,
                    isFocused = focusedTarget == WallpaperTarget.LOCK,
                    isLockScreen = true,
                    screenAspect = screenAspect,
                    maxFrameHeight = previewMaxHeight,
                    showGuides = showMockupGuides,
                    previewTime = previewTime,
                    previewDate = previewDate,
                    onFocus = { focusedTarget = WallpaperTarget.LOCK },
                    onCropChange = { newCrop ->
                        focusedTarget = WallpaperTarget.LOCK
                        onUpdateCrop(WallpaperTarget.LOCK, newCrop)
                    },
                    onPickPhoto = {
                        focusedTarget = WallpaperTarget.LOCK
                        onPickImageFor(WallpaperTarget.LOCK)
                    },
                    modifier = Modifier.weight(1f),
                )

                WallpaperPhonePreviewCard(
                    title = "Inicial",
                    badgeText = when {
                        hasPendingHome -> "Nova"
                        homeSavedBmp != null -> "Atual"
                        else -> null
                    },
                    imageBitmap = homeDisplayImg,
                    isLoading = isLoadingHome,
                    crop = if (hasPendingHome) homeCrop else WallpaperCropSpec(),
                    editable = hasPendingHome,
                    isFocused = focusedTarget == WallpaperTarget.HOME,
                    isLockScreen = false,
                    screenAspect = screenAspect,
                    maxFrameHeight = previewMaxHeight,
                    showGuides = showMockupGuides,
                    previewTime = previewTime,
                    previewDate = previewDate,
                    onFocus = { focusedTarget = WallpaperTarget.HOME },
                    onCropChange = { newCrop ->
                        focusedTarget = WallpaperTarget.HOME
                        onUpdateCrop(WallpaperTarget.HOME, newCrop)
                    },
                    onPickPhoto = {
                        focusedTarget = WallpaperTarget.HOME
                        onPickImageFor(WallpaperTarget.HOME)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val controlsColumn: @Composable (Modifier) -> Unit = { colMod ->
            Column(
                modifier = colMod,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Barra de ajustes rápidos da foto selecionada (arrastar direto + zoom + sincronizar)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val activeLabel = if (focusedTarget == WallpaperTarget.LOCK) {
                                "Ajuste • Bloqueio"
                            } else {
                                "Ajuste • Tela Inicial"
                            }
                            Text(
                                text = activeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { showMockupGuides = !showMockupGuides },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = if (showMockupGuides) "Ocultar guias" else "Mostrar guias",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }

                        if (focusedHasEditablePhoto) {
                            Text(
                                text = "Arraste direto sobre a prévia para posicionar ou use o zoom abaixo.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Zoom",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(42.dp),
                                )
                                Slider(
                                    value = focusedCrop.scale,
                                    onValueChange = { nextScale ->
                                        onUpdateCrop(
                                            focusedTarget,
                                            focusedCrop.copy(scale = nextScale.coerceIn(1f, 3f)),
                                        )
                                    },
                                    valueRange = 1f..3f,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1fx", focusedCrop.scale),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(38.dp),
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onUpdateCrop(focusedTarget, WallpaperCropSpec()) },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Centralizar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onCopyImageToOther(focusedTarget) },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Usar nas duas", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                }
                            }

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                TextButton(
                                    onClick = { onClearSelection(focusedTarget) },
                                    enabled = !isBusy,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "Descartar foto escolhida",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Use o botão \"Escolher foto\" abaixo de cada prévia para selecionar as imagens e ajustar o enquadramento antes de salvar.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Botão principal de salvar
                val saveButtonLabel = when {
                    hasPendingLock && hasPendingHome -> "Salvar Bloqueio e Tela Inicial"
                    hasPendingLock -> "Salvar na Tela de Bloqueio"
                    hasPendingHome -> "Salvar na Tela Inicial"
                    else -> "Escolha uma foto para salvar"
                }

                Button(
                    onClick = onSaveChanges,
                    enabled = hasAnyPending && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Aplicando papel de parede...")
                    } else {
                        Text(saveButtonLabel, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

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

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    previewsRow(Modifier)
                }
                controlsColumn(
                    Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                previewsRow(Modifier)
                controlsColumn(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun WallpaperPhonePreviewCard(
    title: String,
    badgeText: String?,
    imageBitmap: ImageBitmap?,
    isLoading: Boolean,
    crop: WallpaperCropSpec,
    editable: Boolean,
    isFocused: Boolean,
    isLockScreen: Boolean,
    screenAspect: Float,
    maxFrameHeight: androidx.compose.ui.unit.Dp,
    showGuides: Boolean,
    previewTime: String,
    previewDate: String,
    onFocus: () -> Unit,
    onCropChange: (WallpaperCropSpec) -> Unit,
    onPickPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val borderColor = if (isFocused) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val borderWidth = if (isFocused) 2.2.dp else 1.dp

    val currentCrop by rememberUpdatedState(crop)
    val currentBmp by rememberUpdatedState(imageBitmap)
    val currentOnCropChange by rememberUpdatedState(onCropChange)
    val currentOnFocus by rememberUpdatedState(onFocus)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Rótulo superior + badge Atual/Nova
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                color = if (isFocused) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (editable) accent else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (editable) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
        }

        // Moldura realista do celular na proporção exata da tela (apenas preview e ajuste de enquadramento)
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val frameWidth = minOf(maxWidth, maxFrameHeight * screenAspect)
            Box(
                modifier = Modifier
                    .width(frameWidth)
                    .aspectRatio(screenAspect)
                    .clip(PreviewFrameShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.surface,
                            ),
                        ),
                    )
                    .border(borderWidth, borderColor, PreviewFrameShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { currentOnFocus() },
                    )
                .then(
                    if (editable && imageBitmap != null) {
                        Modifier.pointerInput(screenAspect, imageBitmap) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val bmp = currentBmp ?: return@detectTransformGestures
                                val prev = currentCrop
                                val nextScale = (prev.scale * zoom).coerceIn(1f, 3f)

                                val rect = WallpaperHelper.computeCropRect(
                                    srcW = bmp.width,
                                    srcH = bmp.height,
                                    targetAspect = screenAspect,
                                    crop = prev.copy(scale = nextScale),
                                )
                                val maxShiftX = ((bmp.width - rect.width()) / 2f).coerceAtLeast(0f)
                                val maxShiftY = ((bmp.height - rect.height()) / 2f).coerceAtLeast(0f)

                                val nextOffsetX = if (maxShiftX > 1f && size.width > 0) {
                                    val srcDeltaX = pan.x * (rect.width().toFloat() / size.width.toFloat())
                                    (prev.offsetXFraction + srcDeltaX / maxShiftX).coerceIn(-1f, 1f)
                                } else {
                                    0f
                                }
                                val nextOffsetY = if (maxShiftY > 1f && size.height > 0) {
                                    val srcDeltaY = pan.y * (rect.height().toFloat() / size.height.toFloat())
                                    (prev.offsetYFraction + srcDeltaY / maxShiftY).coerceIn(-1f, 1f)
                                } else {
                                    0f
                                }
                                currentOnCropChange(
                                    WallpaperCropSpec(
                                        scale = nextScale,
                                        offsetXFraction = nextOffsetX,
                                        offsetYFraction = nextOffsetY,
                                    ),
                                )
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.5.dp,
                    color = accent,
                )
            } else if (imageBitmap != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dstW = size.width.roundToInt().coerceAtLeast(1)
                    val dstH = size.height.roundToInt().coerceAtLeast(1)
                    val rect = WallpaperHelper.computeCropRect(
                        srcW = imageBitmap.width,
                        srcH = imageBitmap.height,
                        targetAspect = dstW.toFloat() / dstH.toFloat(),
                        crop = crop,
                    )
                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset(rect.left, rect.top),
                        srcSize = IntSize(rect.width(), rect.height()),
                        dstSize = IntSize(dstW, dstH),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_wallpaper),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isLockScreen) "Prévia do Bloqueio" else "Prévia da Inicial",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Guias sutis da Tela de Bloqueio ou Tela Inicial (não interceptam gestos)
            if (showGuides) {
                val textShadow = PreviewGuideShadow
                if (isLockScreen) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 24.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = previewTime,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Light,
                            style = MaterialTheme.typography.displayLarge.copy(shadow = textShadow),
                        )
                        Text(
                            text = previewDate,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            style = MaterialTheme.typography.labelSmall.copy(shadow = textShadow),
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp),
                    ) {
                        Text(
                            text = previewTime,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Light,
                            style = MaterialTheme.typography.titleLarge.copy(shadow = textShadow),
                        )
                    }
                    // Mini simulação do Dock minimalista na base
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.8.dp)
                                .background(Color.White.copy(alpha = 0.35f)),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            repeat(4) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.White.copy(alpha = 0.42f)),
                                )
                            }
                        }
                    }
                }
            }

            // Pílula de indicação de ajuste quando uma nova foto está pronta
            if (editable && imageBitmap != null) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = "Ajustável",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FilledTonalButton(
            onClick = onPickPhoto,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (imageBitmap == null) "Escolher foto" else "Trocar foto",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val PreviewFrameShape = RoundedCornerShape(22.dp)
private val PreviewGuideShadow = Shadow(Color.Black.copy(alpha = 0.65f), Offset(0f, 2f), 6f)
