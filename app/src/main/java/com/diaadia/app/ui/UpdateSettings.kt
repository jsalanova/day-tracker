package com.diaadia.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diaadia.app.logic.AppUpdater
import com.diaadia.app.logic.ReleaseInfo
import com.diaadia.app.logic.UpdateCheckResult
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private fun formatFileSizeMb(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale("es"), "%.1f MB", mb)
}

@Composable
internal fun AutoUpdateChecker() {
    val context = LocalContext.current
    var pendingRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    LaunchedEffect(Unit) {
        if (!AppUpdater.shouldAutoCheck(context)) return@LaunchedEffect
        val result = AppUpdater.checkForUpdate(context)
        if (result is UpdateCheckResult.Available && result.release.tagName != AppUpdater.skippedTag(context)) {
            pendingRelease = result.release
        }
    }

    pendingRelease?.let { release ->
        UpdateAvailableDialog(
            release = release,
            onDismiss = { pendingRelease = null },
            onSkipVersion = {
                AppUpdater.skipTag(context, release.tagName)
                pendingRelease = null
            },
        )
    }
}

@Composable
internal fun UpdateSettingsCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var autoCheck by remember { mutableStateOf(AppUpdater.isAutoCheckEnabled(context)) }
    var checking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var availableRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    availableRelease?.let { release ->
        UpdateAvailableDialog(
            release = release,
            onDismiss = { availableRelease = null },
            onSkipVersion = {
                AppUpdater.skipTag(context, release.tagName)
                availableRelease = null
            },
        )
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("🔄 Actualizaciones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Versión instalada: v${AppUpdater.currentVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    enabled = !checking,
                    onClick = {
                        checking = true
                        statusMessage = null
                        isError = false
                        AppUpdater.clearSkippedTag(context)
                        scope.launch {
                            when (val res = AppUpdater.checkForUpdate(context)) {
                                is UpdateCheckResult.Available -> {
                                    statusMessage = "Nueva versión ${res.release.tagName} disponible."
                                    availableRelease = res.release
                                }
                                is UpdateCheckResult.UpToDate -> {
                                    statusMessage = "Tienes la última versión (v${res.currentVersion})."
                                }
                                UpdateCheckResult.NoReleases -> {
                                    statusMessage = "Aún no hay versiones publicadas en GitHub."
                                }
                                is UpdateCheckResult.Error -> {
                                    isError = true
                                    statusMessage = res.message
                                }
                            }
                            checking = false
                        }
                    },
                ) {
                    if (checking) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (checking) "Buscando…" else "Buscar")
                }
            }

            if (statusMessage != null) {
                Text(
                    statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }

            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Aviso automático de nuevas versiones", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(
                        "Comprueba GitHub Releases una vez al día al abrir la app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoCheck,
                    onCheckedChange = {
                        autoCheck = it
                        AppUpdater.setAutoCheckEnabled(context, it)
                    },
                )
            }
        }
    }
}

@Composable
internal fun UpdateAvailableDialog(
    release: ReleaseInfo,
    onDismiss: () -> Unit,
    onSkipVersion: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var needsPermissionHint by remember { mutableStateOf(false) }

    val sizeLabel = formatFileSizeMb(release.apkSizeBytes)

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("✨ Nueva versión ${release.tagName}", fontWeight = FontWeight.Bold)
                Text(
                    "Actual: v${AppUpdater.currentVersion}" + if (sizeLabel.isNotEmpty()) " · $sizeLabel" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (release.notes.isNotBlank()) {
                    Text("Novedades:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(release.notes, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(
                        "Hay una nueva actualización de Día a Día lista para instalar. Tus hábitos y datos se conservan intactos.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "Descargando ${release.apkName}… ${(progress * 100).toInt()} %",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (needsPermissionHint) {
                    Text(
                        "Activa «Permitir desde esta fuente» para Día a Día en los ajustes que se acaban de abrir y vuelve a pulsar «Instalar APK».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !downloading,
                onClick = {
                    errorText = null
                    val readyFile = downloadedFile
                    if (readyFile != null && readyFile.exists()) {
                        val launched = AppUpdater.installApk(context, readyFile)
                        needsPermissionHint = !launched
                        if (launched) onDismiss()
                    } else {
                        downloading = true
                        progress = 0f
                        scope.launch {
                            val res = AppUpdater.downloadApk(context, release) { p -> progress = p }
                            downloading = false
                            res.onSuccess { file ->
                                downloadedFile = file
                                val launched = AppUpdater.installApk(context, file)
                                needsPermissionHint = !launched
                                if (launched) onDismiss()
                            }.onFailure { err ->
                                errorText = err.message ?: "Error al descargar la actualización."
                            }
                        }
                    }
                },
            ) {
                Text(
                    when {
                        downloading -> "Descargando…"
                        downloadedFile != null -> "Instalar APK"
                        else -> "Descargar e instalar"
                    },
                )
            }
        },
        dismissButton = {
            if (!downloading) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onSkipVersion) { Text("Omitir") }
                    TextButton(onClick = onDismiss) { Text("Más tarde") }
                }
            }
        },
    )
}
