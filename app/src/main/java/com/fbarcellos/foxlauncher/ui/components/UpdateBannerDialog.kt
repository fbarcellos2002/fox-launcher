package com.fbarcellos.foxlauncher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.R
import com.fbarcellos.foxlauncher.data.UpdateDownloader
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo
import com.fbarcellos.foxlauncher.data.model.UpdateDownloadState

@Composable
fun UpdateBannerDialog(
    release: ReleaseInfo,
    downloadState: UpdateDownloadState,
    onStartDownload: () -> Unit,
    onInstallReady: (String) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenReleasePage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val readyDownload = (downloadState as? UpdateDownloadState.ReadyToInstall)
        ?.takeIf { it.tagName == release.tagName }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_fox_logo),
                    contentDescription = "Fox Launcher",
                    modifier = Modifier.size(34.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Atualização disponível",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} → ${release.tagName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = release.releaseNotes.ifBlank {
                        "Uma nova versão do Fox Launcher foi publicada nas Releases do GitHub."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))

                when {
                    downloadState is UpdateDownloadState.Downloading -> {
                        if (downloadState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { (downloadState.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Baixando ${release.tagName}... ${downloadState.percent}% (${UpdateDownloader.formatBytes(downloadState.downloadedBytes)} / ${UpdateDownloader.formatBytes(downloadState.totalBytes)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Baixando ${release.tagName}... ${UpdateDownloader.formatBytes(downloadState.downloadedBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    readyDownload != null -> {
                        Text(
                            text = "APK baixado com sucesso. Toque em \"Instalar agora\" para atualizar.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    downloadState is UpdateDownloadState.Error -> {
                        Text(
                            text = "Erro ao baixar: ${downloadState.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    release.apkSizeBytes > 0L -> {
                        Text(
                            text = "Download integrado no Fox Launcher (${UpdateDownloader.formatBytes(release.apkSizeBytes)}).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (downloadState !is UpdateDownloadState.Downloading) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = { onOpenReleasePage(release.htmlUrl) },
                    ) {
                        Text("Abrir página no GitHub", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            when {
                downloadState is UpdateDownloadState.Downloading -> {
                    TextButton(onClick = onDismiss) {
                        Text("Ocultar")
                    }
                }

                readyDownload != null -> {
                    Button(onClick = { onInstallReady(readyDownload.apkFilePath) }) {
                        Text("Instalar agora")
                    }
                }

                release.apkDownloadUrl != null -> {
                    Button(onClick = onStartDownload) {
                        Text(if (downloadState is UpdateDownloadState.Error) "Tentar novamente" else "Baixar e instalar")
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            onOpenReleasePage(release.htmlUrl)
                            onDismiss()
                        },
                    ) {
                        Text("Ver no GitHub")
                    }
                }
            }
        },
        dismissButton = {
            if (downloadState is UpdateDownloadState.Downloading) {
                TextButton(onClick = onCancelDownload) {
                    Text("Cancelar")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(if (readyDownload != null) "Fechar" else "Depois")
                }
            }
        },
    )
}
