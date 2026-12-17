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
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo

@Composable
fun UpdateBannerDialog(
    release: ReleaseInfo,
    onDownloadClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val downloadUrl = release.apkDownloadUrl ?: release.htmlUrl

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
                    .heightIn(max = 280.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = release.releaseNotes.ifBlank {
                        "Uma nova versão do Fox Launcher foi publicada nas Releases do GitHub."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "O download abre diretamente o instalador APK da Release oficial no GitHub.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDownloadClick(downloadUrl)
                    onDismiss()
                },
            ) {
                Text(if (release.apkDownloadUrl != null) "Baixar APK" else "Ver Release")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Depois")
            }
        },
    )
}
