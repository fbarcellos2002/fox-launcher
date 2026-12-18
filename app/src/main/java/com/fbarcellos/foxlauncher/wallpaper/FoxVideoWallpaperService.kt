package com.fbarcellos.foxlauncher.wallpaper

import android.graphics.Color
import android.media.MediaPlayer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Live Wallpaper nativo do Fox Launcher para reproduzir vídeo em movimento SEM SOM
 * na Tela Inicial e na Tela de Bloqueio, pausando imediatamente quando não visível
 * para preservar bateria.
 */
class FoxVideoWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = VideoWallpaperEngine()

    private inner class VideoWallpaperEngine : Engine() {

        private var mediaPlayer: MediaPlayer? = null
        private var currentSurfaceHolder: SurfaceHolder? = null
        private var loadedFileTimestamp: Long = -1L
        private var isSurfaceReady = false
        private var isPrepared = false

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            currentSurfaceHolder = holder
            isSurfaceReady = true
            startOrReloadPlayer(holder)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            currentSurfaceHolder = holder
            isSurfaceReady = true
            if (mediaPlayer == null) {
                startOrReloadPlayer(holder)
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            val holder = currentSurfaceHolder
            if (visible) {
                val file = WallpaperHelper.videoWallpaperFile(applicationContext)
                if (file.exists() && file.lastModified() != loadedFileTimestamp && holder != null && isSurfaceReady) {
                    startOrReloadPlayer(holder)
                } else if (isPrepared) {
                    runCatching {
                        if (mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                    }
                } else if (holder != null && isSurfaceReady) {
                    startOrReloadPlayer(holder)
                }
            } else {
                // Pausa imediatamente ao apagar a tela ou abrir outro app para economizar bateria
                runCatching {
                    if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            isSurfaceReady = false
            currentSurfaceHolder = null
            releasePlayer()
        }

        override fun onDestroy() {
            super.onDestroy()
            releasePlayer()
        }

        private fun startOrReloadPlayer(holder: SurfaceHolder) {
            releasePlayer()
            val file = WallpaperHelper.videoWallpaperFile(applicationContext)
            if (!file.exists() || file.length() == 0L) {
                drawFallbackSurface(holder)
                return
            }

            loadedFileTimestamp = file.lastModified()
            runCatching {
                val player = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setSurface(holder.surface)
                    setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                    setVolume(0f, 0f)
                    isLooping = true
                    setOnPreparedListener { mp ->
                        isPrepared = true
                        if (isVisible) {
                            runCatching { mp.start() }
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        releasePlayer()
                        true
                    }
                    prepareAsync()
                }
                mediaPlayer = player
            }.onFailure {
                releasePlayer()
                drawFallbackSurface(holder)
            }
        }

        private fun drawFallbackSurface(holder: SurfaceHolder) {
            runCatching {
                val canvas = holder.lockCanvas() ?: return
                try {
                    canvas.drawColor(Color.parseColor("#0D0D10"))
                } finally {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }

        private fun releasePlayer() {
            isPrepared = false
            val player = mediaPlayer
            mediaPlayer = null
            if (player != null) {
                runCatching {
                    if (player.isPlaying) player.stop()
                }
                runCatching { player.release() }
            }
        }
    }
}
