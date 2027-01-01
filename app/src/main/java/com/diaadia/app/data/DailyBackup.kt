package com.diaadia.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.diaadia.app.logic.Reminder
import com.diaadia.app.logic.financeSettings
import com.diaadia.app.logic.rpgProfile
import com.diaadia.app.ui.appearance
import com.diaadia.app.ui.gardenStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.MessageDigest
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object BackupKey {
    private const val ALIAS = "diaadia.daily.password"
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    fun seal(password: CharArray): String {
        val key = store().getKey(ALIAS, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val bytes = password.concatToString().toByteArray()
        return try {
            Base64.encodeToString(cipher.iv + cipher.doFinal(bytes), Base64.NO_WRAP)
        } finally {
            bytes.fill(0)
        }
    }

    fun open(value: String): CharArray {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val key = store().getKey(ALIAS, null) ?: throw GeneralSecurityException("Clave no disponible")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        val plain = cipher.doFinal(bytes, 12, bytes.size - 12)
        return try {
            plain.decodeToString().toCharArray()
        } finally {
            plain.fill(0)
        }
    }
}

internal data class DailyStatus(val folder: Uri?, val last: Long, val error: String?)

internal class DailyBackup(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("daily_backup", Context.MODE_PRIVATE)
    private val resolver = app.contentResolver
    private val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

    fun status() = DailyStatus(prefs.getString("folder", null)?.let(Uri::parse),
        prefs.getLong("last", 0L), prefs.getString("error", null))

    val updates = callbackFlow {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> trySend(status()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(status())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    suspend fun configure(folder: Uri?, password: CharArray?) = withContext(Dispatchers.IO) {
        lock.withLock {
            val old = status().folder
            val work = WorkManager.getInstance(app)
            if (folder == null) {
                check(prefs.edit().remove("folder").remove("password").remove("error").commit())
                work.cancelUniqueWork(WORK)
            } else {
                val sealed = BackupKey.seal(requireNotNull(password))
                resolver.takePersistableUriPermission(folder, flags)
                check(prefs.edit().putString("folder", folder.toString()).putString("password", sealed)
                    .remove("error").remove("last").commit())
                work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                    PeriodicWorkRequestBuilder<DailyBackupWorker>(1, TimeUnit.DAYS).build())
            }
            if (old != null && old != folder && resolver.persistedUriPermissions.any { it.uri == old }) {
                resolver.releasePersistableUriPermission(old, flags)
            }
        }
    }

    suspend fun run(retry: Boolean): Boolean = lock.withLock {
        val state = status()
        val folder = state.folder ?: return true
        val error = try {
            if (!retry || System.currentTimeMillis() - state.last !in 0 until TimeUnit.HOURS.toMillis(12)) {
                val password = BackupKey.open(requireNotNull(prefs.getString("password", null)))
                val file = try {
                    val appearance = app.appearance()
                    HabitRepository.get(app).db.encryptedBackup(
                        BackupAppearance(
                            appearance.palette.key,
                            appearance.hearts,
                            app.gardenStyle(),
                            Reminder.config(app),
                            app.rpgProfile(),
                            app.financeSettings().currency.code,
                        ),
                        password,
                    )
                } finally {
                    password.fill('\u0000')
                }
                write(folder, file)
            }
            rotate(folder)
            null
        } catch (_: GeneralSecurityException) {
            "No se pudo recuperar la contraseña. Vuelve a configurar la copia diaria."
        } catch (_: SecurityException) {
            "Sin permiso para la carpeta. Vuelve a seleccionarla."
        } catch (_: IOException) {
            "No se pudo completar la copia. Comprueba la carpeta y el espacio disponible."
        } catch (_: IllegalArgumentException) {
            "Comprueba la carpeta y el tamaño de los datos de la copia."
        } catch (_: android.database.SQLException) {
            "No se pudieron leer los datos para la copia."
        } catch (_: UnsupportedOperationException) {
            "La carpeta no permite gestionar copias. Elige otra ubicación."
        }
        prefs.edit().putString("error", error).apply()
        error == null
    }

    private fun write(folder: Uri, file: ByteArray) {
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val name = "Dia-a-Dia-auto-${LocalDate.now()}-${System.currentTimeMillis()}.diaadia"
        val uri = DocumentsContract.createDocument(resolver, parent, "application/octet-stream", name)
            ?: throw IOException("No se pudo crear el archivo")
        var verified = false
        try {
            resolver.openOutputStream(uri, "wt")?.use { it.write(file) } ?: throw IOException("Sin acceso")
            val digest = fingerprint(file.inputStream())
            if (fingerprint(uri) != digest) throw IOException("Copia incompleta")
            verified = true
            val key = "history:$folder"
            val history = prefs.getString(key, "").orEmpty().lines().filter { it.isNotEmpty() } + "$digest $uri"
            if (!prefs.edit().putLong("last", System.currentTimeMillis()).putString(key, history.joinToString("\n")).commit()) {
                throw IOException("No se pudo registrar la copia")
            }
        } finally {
            if (!verified) DocumentsContract.deleteDocument(resolver, uri)
        }
    }

    private fun fingerprint(uri: Uri) = resolver.openInputStream(uri)?.use { fingerprint(it) }
        ?: throw IOException("Sin lectura")

    private fun rotate(folder: Uri) {
        val key = "history:$folder"
        val history = prefs.getString(key, "").orEmpty().lines().filter { it.isNotEmpty() }
        val retained = rotateBackups(history) { digest, path ->
            val uri = Uri.parse(path)
            try {
                // A provider may reuse a deleted document's URI for a different file.
                if (fingerprint(uri) == digest && !DocumentsContract.deleteDocument(resolver, uri)) {
                    throw IOException("No se pudo rotar")
                }
            } catch (_: java.io.FileNotFoundException) {
                // The user already removed this copy.
            }
        }
        prefs.edit().putString(key, retained.joinToString("\n")).apply()
    }

    private companion object {
        const val WORK = "daily_encrypted_backup"
        val lock = Mutex()
    }
}

internal fun fingerprint(input: java.io.InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(8192)
    var size = 0
    while (true) {
        val count = input.read(buffer)
        if (count == -1) break
        if (count == 0 || size + count > BackupCipher.MAX_PAYLOAD + 128) throw IOException("Tamaño incorrecto")
        digest.update(buffer, 0, count)
        size += count
    }
    return java.util.Base64.getEncoder().encodeToString(digest.digest())
}

internal fun rotateBackups(history: List<String>, remove: (String, String) -> Unit): List<String> {
    val retained = history.takeLast(7)
    val current = retained.map { it.substringAfter(' ') }.toSet()
    for (old in history.dropLast(7)) {
        val path = old.substringAfter(' ')
        if (path !in current) remove(old.substringBefore(' '), path)
    }
    return retained
}

class DailyBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (DailyBackup(applicationContext).run(runAttemptCount > 0)) Result.success()
        else if (runAttemptCount < 2) Result.retry() else Result.failure()
    }
}
