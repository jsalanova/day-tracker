package com.diaadia.app.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

internal class Privacy(private val activity: ComponentActivity) {
    private val prefs = activity.getSharedPreferences("privacy", Context.MODE_PRIVATE)
    var enabled by mutableStateOf(prefs.getBoolean("locked", false))
        private set
    var lockAll by mutableStateOf(prefs.getBoolean("lock_all", false))
        private set
    var authenticated by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    val locked get() = enabled && !authenticated
    lateinit var request: () -> Unit

    fun toggle() {
        if (locked) {
            request()
            return
        }
        if (!enabled && !activity.getSystemService(KeyguardManager::class.java).isDeviceSecure) {
            error = "Configura primero un PIN, patrón o contraseña en los ajustes de seguridad de Android."
            return
        }
        enabled = !enabled
        if (!enabled) lockAll = false
        authenticated = false
        error = null
        prefs.edit().putBoolean("locked", enabled).putBoolean("lock_all", lockAll).apply()
    }

    fun toggleLockAll(value: Boolean) {
        if (locked) {
            request()
            return
        }
        if (!enabled) return
        lockAll = value
        prefs.edit().putBoolean("lock_all", value).apply()
    }
}

internal val LocalPrivacy = staticCompositionLocalOf<Privacy> { error("Falta el control de privacidad") }

@Suppress("DEPRECATION")
@Composable
internal fun PrivacyProvider(content: @Composable () -> Unit) {
    val activity = LocalContext.current as ComponentActivity
    val privacy = remember(activity) { Privacy(activity) }
    val keyguard = activity.getSystemService(KeyguardManager::class.java)
    val credential = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        privacy.authenticated = it.resultCode == Activity.RESULT_OK
    }
    var pending by remember { mutableStateOf<CancellationSignal?>(null) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                privacy.authenticated = false
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            pending?.cancel()
            activity.lifecycle.removeObserver(observer)
        }
    }
    SideEffect {
        if (privacy.enabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        privacy.request = {
            privacy.error = null
            if (!keyguard.isDeviceSecure) {
                privacy.error = "Configura un bloqueo de pantalla en Android para desbloquear tus datos."
            } else if (Build.VERSION.SDK_INT >= 29) {
                pending?.cancel()
                val signal = CancellationSignal()
                pending = signal
                BiometricPrompt.Builder(activity).setTitle("Desbloquear datos privados")
                    .setDeviceCredentialAllowed(true).build()
                    .authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            if (pending != signal) return
                            privacy.authenticated = true
                            pending = null
                        }
                        override fun onAuthenticationError(code: Int, message: CharSequence) {
                            if (pending != signal) return
                            privacy.error = message.toString()
                            pending = null
                        }
                    })
            } else {
                credential.launch(keyguard.createConfirmDeviceCredentialIntent("Día a Día", "Desbloquear datos privados"))
            }
        }
    }
    CompositionLocalProvider(LocalPrivacy provides privacy, content = content)
}

@Composable
internal fun PrivateContent(content: @Composable () -> Unit) {
    val privacy = LocalPrivacy.current
    if (!privacy.locked) {
        content()
        return
    }
    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Contenido privado", style = MaterialTheme.typography.titleMedium)
        Button({ privacy.request() }) { Text("Desbloquear") }
        privacy.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
internal fun PrivacySettings() {
    val privacy = LocalPrivacy.current
    Card(
        Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Proteger diario, ánimo y cápsulas", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Biometría o bloqueo del dispositivo. Se vuelve a bloquear al salir de la app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(privacy.enabled, { privacy.toggle() })
            }
            if (privacy.enabled) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Bloquear toda la aplicación", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Protege también Inicio, Estadísticas y Jardín al abrir Día a Día.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(privacy.lockAll, { privacy.toggleLockAll(it) })
                }
            }
            privacy.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (privacy.authenticated) TextButton({ privacy.authenticated = false }) { Text("Bloquear ahora") }
        }
    }
}
