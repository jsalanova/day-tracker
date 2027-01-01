package com.diaadia.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diaadia.app.data.AppDatabase
import com.diaadia.app.data.BackupAppearance
import com.diaadia.app.data.BackupCipher
import com.diaadia.app.data.DailyBackup
import com.diaadia.app.data.encryptedBackup
import com.diaadia.app.data.restoreBackup
import com.diaadia.app.logic.CsvExporter
import com.diaadia.app.logic.financeSettings
import com.diaadia.app.logic.rpgProfile
import com.diaadia.app.logic.saveFinanceCurrency
import com.diaadia.app.logic.saveRpgProfile
import com.diaadia.app.widget.HabitWidget
import com.diaadia.app.widget.GardenWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.text.DateFormat
import java.util.Date

internal class BackupViewModel(app: Application) : AndroidViewModel(app) {
    private val context get() = getApplication<Application>()
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    fun configure(folder: Uri?, password: CharArray?) = runBackup("No se pudo configurar la copia diaria. Revisa los permisos de la carpeta.") {
        try {
            DailyBackup(context).configure(folder, password)
            if (folder == null) "Copias diarias desactivadas. Se conservan los archivos existentes."
            else "Copia diaria programada."
        } finally {
            password?.fill('\u0000')
        }
    }

    private fun runBackup(error: String, operation: suspend () -> String?) {
        if (busy) return
        busy = true
        message = null
        viewModelScope.launch {
            try {
                message = operation()
            } catch (e: CancellationException) {
                throw e
            } catch (_: java.io.IOException) {
                message = error
            } catch (_: java.security.GeneralSecurityException) {
                message = error
            } catch (_: android.database.SQLException) {
                message = error
            } catch (_: SecurityException) {
                message = "No hay permiso para acceder al archivo seleccionado."
            } catch (_: IllegalArgumentException) {
                message = error
            } catch (_: IllegalStateException) {
                message = error
            } finally {
                busy = false
            }
        }
    }

    fun save(db: AppDatabase, uri: Uri, password: CharArray) = runBackup("No se pudo guardar la copia cifrada.") {
        try {
            withContext(Dispatchers.IO) {
                val current = context.appearance()
                val file = db.encryptedBackup(
                    BackupAppearance(
                        current.palette.key,
                        current.hearts,
                        context.gardenStyle(),
                        com.diaadia.app.logic.Reminder.config(context),
                        context.rpgProfile(),
                        context.financeSettings().currency.code,
                    ),
                    password,
                )
                checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(file) }
            }
            "Copia cifrada guardada."
        } finally {
            password.fill('\u0000')
        }
    }

    fun exportCsv(db: AppDatabase, uri: Uri) = runBackup("No se pudo exportar a CSV.") {
        withContext(Dispatchers.IO) {
            val dao = db.dao()
            val habits = dao.observeHabits().first() + dao.observeArchivedHabits().first()
            val entries = dao.observeEntries().first()
            val journal = dao.observeJournal().first()
            checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { out ->
                CsvExporter.write(habits, entries, journal, out)
            }
        }
        "Datos exportados en formato CSV."
    }

    fun restore(db: AppDatabase, uri: Uri, password: CharArray) = runBackup(
        "No se pudo restaurar. Comprueba el archivo y la contraseña. Se mantienen tus datos."
    ) {
        try {
            withContext(Dispatchers.IO) {
                val payload = checkNotNull(context.contentResolver.openInputStream(uri)).use {
                    BackupCipher.decrypt(it, password)
                }
                val appearance = try {
                    db.restoreBackup(payload, Palette.entries.map { it.key }.toSet())
                } finally {
                    payload.fill(0)
                }
                try {
                    val savedAppearance = context.getSharedPreferences("appearance", Context.MODE_PRIVATE).edit()
                        .putString("palette", appearance.palette).putBoolean("hearts", appearance.hearts).commit()
                    val savedGarden = context.saveGardenStyle(appearance.gardenStyle)
                    val savedRpg = context.saveRpgProfile(appearance.rpgProfile, commit = true)
                    val savedFinance = context.saveFinanceCurrency(appearance.financeCurrency, commit = true)
                    val savedReminder = appearance.reminder?.let {
                        com.diaadia.app.logic.Reminder.restoreConfig(context, it)
                    } ?: true
                    val saved = savedAppearance && savedGarden && savedRpg && savedFinance && savedReminder
                    com.diaadia.app.logic.Reminder.schedule(context, com.diaadia.app.data.HabitRepository.get(context).habits(), changed = true)
                    com.diaadia.app.logic.Reminder.refresh(context)
                    HabitWidget().updateAll(context)
                    GardenWidget().updateAll(context)
                    if (saved) "Copia restaurada. Se han reemplazado los datos de este dispositivo."
                    else "Datos reemplazados, pero no se pudo guardar toda la configuración."
                } catch (e: CancellationException) {
                    throw e
                } catch (_: RuntimeException) {
                    "Datos reemplazados. Revisa la apariencia y los widgets."
                }
            }
        } finally {
            password.fill('\u0000')
        }
    }
}

@Composable
fun BackupSettings(vm: HabitViewModel) {
    val backup: BackupViewModel = viewModel()
    val privacy = LocalPrivacy.current
    var folder by rememberSaveable { mutableStateOf<Uri?>(null) }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder = it }
    var destination by rememberSaveable { mutableStateOf<Uri?>(null) }
    var source by rememberSaveable { mutableStateOf<Uri?>(null) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        destination = it
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source = it }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null && !privacy.locked) backup.exportCsv(vm.repo.db, uri)
    }
    fun choose(restoring: Boolean) {
        if (privacy.locked) return
        backup.message = null
        try {
            if (restoring) open.launch(arrayOf("*/*"))
            else create.launch("Dia-a-Dia-${LocalDate.now()}.diaadia")
        } catch (_: android.content.ActivityNotFoundException) {
            backup.message = "No se encontró un selector de archivos."
        }
    }
    fun chooseCsv() {
        if (privacy.locked) return
        backup.message = null
        try {
            exportCsv.launch("Dia-a-Dia-${LocalDate.now()}.csv")
        } catch (_: android.content.ActivityNotFoundException) {
            backup.message = "No se encontró un selector de archivos."
        }
    }

    PrivateContent {
        DailyBackupSettings(backup, folder, choose = {
            try {
                tree.launch(null)
            } catch (_: android.content.ActivityNotFoundException) {
                backup.message = "No se encontró un selector de carpetas."
            }
        }, clear = { folder = null })
        BackupCard(backup, ::choose, ::chooseCsv)
        val uri = source ?: destination
        if (uri != null) {
            val restoring = source != null
            fun close() {
                destination = null
                source = null
            }
            BackupPasswordDialog(restoring, ::close) { password ->
                if (!privacy.locked) {
                    close()
                    if (restoring) backup.restore(vm.repo.db, uri, password)
                    else backup.save(vm.repo.db, uri, password)
                }
            }
        }
    }
}

@Composable
private fun DailyBackupSettings(backup: BackupViewModel, folder: Uri?, choose: () -> Unit, clear: () -> Unit) {
    val context = LocalContext.current
    val daily = remember(context) { DailyBackup(context) }
    val state by daily.updates.collectAsState(initial = daily.status())
    val selected = state.folder
    Card(
        Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (selected == null) "Copia diaria" else "Copia diaria activada", style = MaterialTheme.typography.titleMedium)
            Text("Android hará una copia cifrada cada 24 h aproximadamente. Se conservan las 7 últimas automáticas de la carpeta, sin tocar las manuales.",
                style = MaterialTheme.typography.bodyMedium)
            if (selected != null) {
                Text("Carpeta: ${android.provider.DocumentsContract.getTreeDocumentId(selected)}")
                Text(if (state.last == 0L) "Primera copia pendiente" else
                    "Última copia: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(state.last))}")
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            OutlinedButton(choose, Modifier.fillMaxWidth(), enabled = !backup.busy) {
                Text(if (selected == null) "Elegir carpeta y activar" else "Cambiar carpeta o contraseña")
            }
            if (selected != null) TextButton({ backup.configure(null, null) }, enabled = !backup.busy) {
                Text("Desactivar copia diaria")
            }
        }
    }
    if (folder != null) {
        BackupPasswordDialog(false, clear, automatic = true) { password ->
            clear()
            backup.configure(folder, password)
        }
    }
}

@Composable
private fun BackupCard(backup: BackupViewModel, choose: (Boolean) -> Unit, chooseCsv: () -> Unit) {
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Guarda tus datos y la apariencia en un archivo cifrado. El bloqueo local no se copia ni se modifica.",
                style = MaterialTheme.typography.bodyMedium)
            if (backup.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            backup.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Button({ choose(false) }, Modifier.fillMaxWidth(), enabled = !backup.busy) { Text("Crear copia") }
            OutlinedButton({ choose(true) }, Modifier.fillMaxWidth(), enabled = !backup.busy) { Text("Restaurar copia") }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("También puedes exportar tu historial de hábitos y diario en formato CSV abierto (compatible con Excel o Sheets).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(chooseCsv, Modifier.fillMaxWidth(), enabled = !backup.busy) { Text("Exportar a CSV") }
        }
    }
}

@Composable
internal fun BackupPasswordDialog(restoring: Boolean, dismiss: () -> Unit, automatic: Boolean = false, confirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (automatic) "Proteger copias diarias" else if (restoring) "¿Reemplazar tus datos?" else "Proteger la copia") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (restoring) {
                    Text("Se reemplazarán todos los datos y la apariencia de este dispositivo por los de la copia. Esta acción no se puede deshacer.",
                        color = MaterialTheme.colorScheme.error)
                } else {
                    if (automatic) Text("Android Keystore protegerá la contraseña en este dispositivo para crear las copias sin pedirla cada día.")
                    Text("Usa al menos 8 caracteres. Si olvidas la contraseña, no podrás recuperar la copia.")
                }
                PasswordField("Contraseña de la copia", password) { password = it }
                if (!restoring) {
                    PasswordField("Repite la contraseña", repeated) { repeated = it }
                    if (repeated.isNotEmpty() && password != repeated) {
                        Text("Las contraseñas no coinciden.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { confirm(password.toCharArray()) },
                enabled = password.isNotBlank() && (restoring || (password.length >= 8 && password == repeated)),
            ) { Text(if (automatic) "Activar" else if (restoring) "Reemplazar datos" else "Guardar copia") }
        },
        dismissButton = { TextButton(dismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun PasswordField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, label = { Text(label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}
