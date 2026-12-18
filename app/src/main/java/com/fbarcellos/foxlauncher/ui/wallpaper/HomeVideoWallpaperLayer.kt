package com.fbarcellos.foxlauncher.ui.wallpaper

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fbarcellos.foxlauncher.wallpaper.WallpaperHelper

/**
 * Camada leve de papel de parede em vídeo sem som integrada diretamente no fundo da Home.
 * Pausa automaticamente em onPause/onStop ou quando a Home está coberta por overlays,
 * garantindo funcionamento mesmo em ROMs (como Xiaomi MIUI/HyperOS) que restringem Live Wallpapers.
 */
@Composable
fun HomeVideoWallpaperLayer(
    videoVersion: Int,
    shouldPlay: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val videoFile = remember(videoVersion) { WallpaperHelper.videoWallpaperFile(context) }

    var isActivityResumed by remember { mutableStateOf(true) }
    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isActivityResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isActivityResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activePlay = shouldPlay && isActivityResumed

    LaunchedEffect(activePlay, isPrepared, playerRef) {
        val player = playerRef ?: return@LaunchedEffect
        if (!isPrepared) return@LaunchedEffect
        runCatching {
            if (activePlay && !player.isPlaying) {
                player.start()
            } else if (!activePlay && player.isPlaying) {
                player.pause()
            }
        }
    }

    if (!videoFile.exists() || videoFile.length() == 0L) return

    androidx.compose.runtime.key(videoVersion) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { ctx ->
                val textureView = TextureView(ctx)
                textureView.apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var surface: Surface? = null

                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            val s = Surface(st)
                            surface = s
                            runCatching {
                                val mp = MediaPlayer().apply {
                                    setDataSource(videoFile.absolutePath)
                                    setSurface(s)
                                    setVolume(0f, 0f)
                                    isLooping = true
                                    setOnVideoSizeChangedListener { _, videoW, videoH ->
                                        applyCenterCropTransform(textureView, width, height, videoW, videoH)
                                    }
                                    setOnPreparedListener { ready ->
                                        isPrepared = true
                                        applyCenterCropTransform(
                                            textureView,
                                            width,
                                            height,
                                            ready.videoWidth,
                                            ready.videoHeight,
                                        )
                                        if (activePlay) runCatching { ready.start() }
                                    }
                                    prepareAsync()
                                }
                                playerRef = mp
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                            val mp = playerRef ?: return
                            if (isPrepared) {
                                applyCenterCropTransform(textureView, width, height, mp.videoWidth, mp.videoHeight)
                            }
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            isPrepared = false
                            val mp = playerRef
                            playerRef = null
                            runCatching { mp?.stop() }
                            runCatching { mp?.release() }
                            runCatching { surface?.release() }
                            surface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            onRelease = {
                isPrepared = false
                val mp = playerRef
                playerRef = null
                runCatching { mp?.stop() }
                runCatching { mp?.release() }
            },
        )
    }
}

private fun applyCenterCropTransform(
    textureView: TextureView,
    viewW: Int,
    viewH: Int,
    videoW: Int,
    videoH: Int,
) {
    if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
    val viewRatio = viewW.toFloat() / viewH.toFloat()
    val videoRatio = videoW.toFloat() / videoH.toFloat()

    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewW / 2f, viewH / 2f)
    }
    textureView.setTransform(matrix)
}
