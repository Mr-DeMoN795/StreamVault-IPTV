package com.demon.streamvault.data.backup

import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.core.DataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.demon.streamvault.data.database.StreamVaultDatabase
import com.demon.streamvault.data.database.Migrations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

import com.demon.streamvault.data.credentials.CredentialsManager

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class BackupZipManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: StreamVaultDatabase,
    private val credentialsManager: CredentialsManager
) {
    private val dataStore = context.dataStore

    private fun appVersionName(): String = try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        pInfo.versionName ?: "unknown"
    } catch (_: Throwable) {
        "unknown"
    }

    private fun appVersionCode(): Long = try {
        val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        // longVersionCode is available on API 28+, minSdk is 26, so safe.
        pInfo.longVersionCode
    } catch (_: Throwable) {
        -1L
    }

    suspend fun createBackup(customName: String? = null): File = withContext(Dispatchers.IO) {
        android.util.Log.d("BACKUP", "Starting backup creation...")
        
        // CRITICAL: Checkpoint WAL before copying to ensure all data is in main DB file
        try {
            database.openHelper.writableDatabase.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
            android.util.Log.d("BACKUP", "WAL checkpoint completed")
        } catch (e: Exception) {
            android.util.Log.w("BACKUP", "WAL checkpoint failed (non-fatal): ${e.message}")
        }
        
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
        val safeCustom = customName
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.replace(Regex("\\s+"), "_")
            ?.replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        val fileName = if (!safeCustom.isNullOrBlank()) {
            "${safeCustom}_$timestamp.zip"
        } else {
            "streamvault_backup_$timestamp.zip"
        }
        val backupFile = File(context.cacheDir, fileName)
        
        val fileSizes = mutableMapOf<String, Long>()
        
        FileOutputStream(backupFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                // 1. meta.json
                // NOTE: use real app/db versions so restores remain compatible across updates.
                val currentDbUserVersion = try {
                    database.openHelper.readableDatabase.version
                } catch (_: Exception) {
                    // Fall back to the Room schema version (keep in sync with StreamVaultDatabase.version).
                    13
                }

                val meta = JSONObject().apply {
                    // Backup format version
                    // v1: meta + settings(DataStore) + db
                    // v2: adds shared_prefs + credentials
                    put("version", 2)
                    put("timestamp", System.currentTimeMillis())
                    put("appVersion", appVersionName())
                    put("appVersionCode", appVersionCode())
                    put("dbVersion", currentDbUserVersion)
                }
                val metaBytes = meta.toString().toByteArray()
                zos.putNextEntry(ZipEntry("meta.json"))
                zos.write(metaBytes)
                zos.closeEntry()
                fileSizes["meta.json"] = metaBytes.size.toLong()
                android.util.Log.d("BACKUP", "meta.json: ${metaBytes.size} bytes")

                // 2. settings.json (DataStore export)
                val settings = exportDataStore()
                val settingsBytes = settings.toByteArray()
                zos.putNextEntry(ZipEntry("settings.json"))
                zos.write(settingsBytes)
                zos.closeEntry()
                fileSizes["settings.json"] = settingsBytes.size.toLong()
                android.util.Log.d("BACKUP", "settings.json: ${settingsBytes.size} bytes")

                // 2b. shared_prefs.json (SharedPreferences export)
                val sp = exportSharedPreferences()
                val spBytes = sp.toByteArray()
                zos.putNextEntry(ZipEntry("shared_prefs.json"))
                zos.write(spBytes)
                zos.closeEntry()
                fileSizes["shared_prefs.json"] = spBytes.size.toLong()
                android.util.Log.d("BACKUP", "shared_prefs.json: ${spBytes.size} bytes")

                // 2c. credentials.json (decrypted credentials export)
                val creds = exportCredentials()
                val credsBytes = creds.toByteArray()
                zos.putNextEntry(ZipEntry("credentials.json"))
                zos.write(credsBytes)
                zos.closeEntry()
                fileSizes["credentials.json"] = credsBytes.size.toLong()
                android.util.Log.d("BACKUP", "credentials.json: ${credsBytes.size} bytes")

                // 3. db.sqlite (Room database) - CRITICAL: must exist and be > 0
                val dbFile = File(context.getDatabasePath("streamvault_database").absolutePath)
                if (!dbFile.exists()) {
                    throw IllegalStateException("Database file does not exist: ${dbFile.absolutePath}")
                }
                val dbSize = dbFile.length()
                if (dbSize == 0L) {
                    throw IllegalStateException("Database file is 0 bytes - cannot backup empty database")
                }
                zos.putNextEntry(ZipEntry("db.sqlite"))
                FileInputStream(dbFile).use { fis ->
                    fis.copyTo(zos)
                }
                zos.closeEntry()
                fileSizes["db.sqlite"] = dbSize
                android.util.Log.d("BACKUP", "db.sqlite: $dbSize bytes")

                // 4. WAL/SHM (if present) -- important for favorites/history consistency
                val walFile = File(context.getDatabasePath("streamvault_database-wal").absolutePath)
                if (walFile.exists() && walFile.length() > 0) {
                    val walSize = walFile.length()
                    zos.putNextEntry(ZipEntry("db.sqlite-wal"))
                    FileInputStream(walFile).use { fis -> fis.copyTo(zos) }
                    zos.closeEntry()
                    fileSizes["db.sqlite-wal"] = walSize
                    android.util.Log.d("BACKUP", "db.sqlite-wal: $walSize bytes")
                }
                
                val shmFile = File(context.getDatabasePath("streamvault_database-shm").absolutePath)
                if (shmFile.exists() && shmFile.length() > 0) {
                    val shmSize = shmFile.length()
                    zos.putNextEntry(ZipEntry("db.sqlite-shm"))
                    FileInputStream(shmFile).use { fis -> fis.copyTo(zos) }
                    zos.closeEntry()
                    fileSizes["db.sqlite-shm"] = shmSize
                    android.util.Log.d("BACKUP", "db.sqlite-shm: $shmSize bytes")
                }
            }
        }
        
        // Verify backup file was created and is not 0KB
        val finalSize = backupFile.length()
        if (finalSize == 0L) {
            backupFile.delete()
            throw IllegalStateException("Backup ZIP file is 0 bytes - backup failed")
        }
        if (finalSize < 1024) {
            backupFile.delete()
            throw IllegalStateException("Backup ZIP file is suspiciously small (${finalSize} bytes) - backup failed")
        }
        
        android.util.Log.d("BACKUP", "Backup created successfully: ${backupFile.absolutePath}, size: $finalSize bytes")
        android.util.Log.d("BACKUP", "Files included: ${fileSizes.entries.joinToString { "${it.key}=${it.value}b" }}")
        
        return@withContext backupFile
    }

    suspend fun restoreFromZip(zipFile: File): RestoreResult = withContext(Dispatchers.IO) {
        try {
            // Validate ZIP structure
            val validation = validateBackupZip(zipFile)
            if (!validation.isValid) {
                return@withContext RestoreResult.Error(validation.errorMessage ?: "Invalid backup file")
            }

            var settingsJson: String? = null
            var sharedPrefsJson: String? = null
            var credentialsJson: String? = null

            // Create temp database
            val tempDbPath = File(context.cacheDir, "temp_restore.db")
            if (tempDbPath.exists()) {
                tempDbPath.delete()
            }
            val tempWalPath = File(context.cacheDir, "temp_restore.db-wal")
            if (tempWalPath.exists()) tempWalPath.delete()
            val tempShmPath = File(context.cacheDir, "temp_restore.db-shm")
            if (tempShmPath.exists()) tempShmPath.delete()

            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    when (entry.name) {
                        "meta.json" -> {
                            // Validate version
                            val content = zis.readBytes().toString(Charsets.UTF_8)
                            val meta = JSONObject(content)
                            val backupFormatVersion = meta.optInt("version", 0)
                            if (backupFormatVersion !in 1..2) {
                                return@withContext RestoreResult.Error("Unsupported backup format version: $backupFormatVersion")
                            }
                            
                            // Check database version compatibility (warn only; real validation happens below)
                            val backupDbVersion = meta.optInt("dbVersion", 0)
                            val currentDbVersion = try {
                                database.openHelper.readableDatabase.version
                            } catch (_: Exception) {
                                13
                            }
                            if (backupDbVersion != 0 && backupDbVersion != currentDbVersion) {
                                android.util.Log.w(
                                    "BACKUP",
                                    "Restoring backup with dbVersion=$backupDbVersion into current dbVersion=$currentDbVersion"
                                )
                            }
                        }
                        "settings.json" -> {
                            settingsJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        "shared_prefs.json" -> {
                            sharedPrefsJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        "credentials.json" -> {
                            credentialsJson = zis.readBytes().toString(Charsets.UTF_8)
                        }
                        "db.sqlite" -> {
                            FileOutputStream(tempDbPath).use { fos ->
                                zis.copyTo(fos)
                            }
                            // Mark that we found the database
                        }
                        "db.sqlite-wal" -> {
                            // Intentionally ignore WAL on restore to avoid mismatched/corrupt state.
                            // We'll force a clean open after swapping the DB.
                            FileOutputStream(tempWalPath).use { fos -> zis.copyTo(fos) }
                        }
                        "db.sqlite-shm" -> {
                            // Intentionally ignore SHM on restore to avoid mismatched/corrupt state.
                            FileOutputStream(tempShmPath).use { fos -> zis.copyTo(fos) }
                        }
                    }
                    entry = zis.nextEntry
                }
            }

            if (!tempDbPath.exists() || tempDbPath.length() == 0L) {
                return@withContext RestoreResult.Error("Invalid backup: missing or empty database file")
            }

            // Validate temp database - copy to proper database location first
            val tempDbFile = context.getDatabasePath("temp_restore")
            if (tempDbFile.exists()) {
                tempDbFile.delete()
            }
            FileInputStream(tempDbPath).use { fis ->
                FileOutputStream(tempDbFile).use { fos ->
                    fis.copyTo(fos)
                }
            }
            
                val tempDb = Room.databaseBuilder(
                    context,
                    StreamVaultDatabase::class.java,
                    "temp_restore"
                )
                    // Use the same migrations as production so older backups can be upgraded.
                    .addMigrations(
                        Migrations.MIGRATION_1_2,
                        Migrations.MIGRATION_2_3,
                        Migrations.MIGRATION_3_4,
                        Migrations.MIGRATION_4_5,
                        Migrations.MIGRATION_5_6,
                        Migrations.MIGRATION_6_7,
                        Migrations.MIGRATION_7_8,
                        Migrations.MIGRATION_8_9,
                        Migrations.MIGRATION_9_10,
                        Migrations.MIGRATION_10_11,
                        Migrations.MIGRATION_11_12,
                        Migrations.MIGRATION_12_13,
                        Migrations.MIGRATION_13_14,
                        Migrations.MIGRATION_14_15
                    )
                // NEVER destructively migrate during restore validation.
                .build()

            try {
                // Test query to validate database - check if core tables exist.
                tempDb.mediaItemDao().countAll(0)
            } catch (e: Exception) {
                tempDb.close()
                return@withContext RestoreResult.Error("Invalid database in backup: ${e.message}")
            }

            // Swap databases - Room uses specific database file paths
            val mainDbPath = context.getDatabasePath("streamvault_database")
            val mainDbWal = context.getDatabasePath("streamvault_database-wal")
            val mainDbShm = context.getDatabasePath("streamvault_database-shm")
            
            val backupPath = File(context.cacheDir, "db_backup_${System.currentTimeMillis()}.db")
            mainDbPath.parentFile?.mkdirs()
            
            // Backup current database files
            if (mainDbPath.exists()) {
                FileInputStream(mainDbPath).use { fis ->
                    FileOutputStream(backupPath).use { fos ->
                        fis.copyTo(fos)
                    }
                }
            }

            // Close current Room instance before swapping files (avoids "restore did nothing" issues)
            try {
                database.close()
            } catch (_: Exception) {
                // Best-effort
            }

            // Replace with restored database (+ WAL/SHM if present)
            FileInputStream(tempDbPath).use { fis ->
                FileOutputStream(mainDbPath).use { fos ->
                    fis.copyTo(fos)
                }
            }

            // Always delete WAL/SHM to force a clean open after restore.
            mainDbWal.delete()
            mainDbShm.delete()

            // Force-open the restored DB with migrations (no destructive fallback) to ensure it is usable
            // before we restart the app.
            try {
                val verifyDb = Room.databaseBuilder(
                    context,
                    StreamVaultDatabase::class.java,
                    "streamvault_database"
                )
                    .addMigrations(
                        Migrations.MIGRATION_1_2,
                        Migrations.MIGRATION_2_3,
                        Migrations.MIGRATION_3_4,
                        Migrations.MIGRATION_4_5,
                        Migrations.MIGRATION_5_6,
                        Migrations.MIGRATION_6_7,
                        Migrations.MIGRATION_7_8,
                        Migrations.MIGRATION_8_9,
                        Migrations.MIGRATION_9_10,
                        Migrations.MIGRATION_10_11,
                        Migrations.MIGRATION_11_12,
                        Migrations.MIGRATION_12_13,
                        Migrations.MIGRATION_13_14,
                        Migrations.MIGRATION_14_15
                    )
                    .build()

                // Trigger open + a small query.
                verifyDb.mediaItemDao().countAll(0)
                // Checkpoint WAL to avoid a slow/corrupt first launch.
                try {
                    verifyDb.openHelper.writableDatabase.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
                } catch (_: Exception) {
                }
                verifyDb.close()
            } catch (e: Exception) {
                runCatching { tempDb.close() }
                // Roll back to the previous DB if verification fails after swap.
                if (backupPath.exists() && backupPath.length() > 0L) {
                    runCatching {
                        FileInputStream(backupPath).use { fis ->
                            FileOutputStream(mainDbPath).use { fos -> fis.copyTo(fos) }
                        }
                        mainDbWal.delete()
                        mainDbShm.delete()
                    }
                }
                return@withContext RestoreResult.Error("Restore verified failed (migration/open): ${e.message}")
            }

            // Only apply settings/credentials after the DB is fully verified.
            settingsJson?.let { importDataStore(it) }
            sharedPrefsJson?.let {
                importSharedPreferences(it)
                // Repair numeric types that can break getLong/getInt after JSON round-trip.
                repairSharedPrefsNumericTypes()
            }
            credentialsJson?.let { importCredentials(it) }

            tempDb.close()
            tempDbPath.delete()
            tempWalPath.delete()
            tempShmPath.delete()
            backupPath.delete()

            // Clean up the temp_restore database file we copied into /databases.
            try {
                tempDbFile.delete()
                context.getDatabasePath("temp_restore-wal")?.delete()
                context.getDatabasePath("temp_restore-shm")?.delete()
            } catch (_: Exception) {
            }

            return@withContext RestoreResult.Success
        } catch (e: Exception) {
            return@withContext RestoreResult.Error("Restore failed: ${e.message}")
        }
    }

    /**
     * Export ALL app SharedPreferences (except encrypted creds) into a single JSON.
     * This captures theme, sync timestamps, diagnostics, and any other lightweight prefs.
     */
    private fun exportSharedPreferences(): String {
        val root = JSONObject()

        val sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        val names = sharedPrefsDir
            .listFiles()
            ?.mapNotNull { f ->
                val n = f.name.removeSuffix(".xml")
                // Skip encrypted creds -- exported separately as decrypted JSON
                if (n == "encrypted_credentials") null else n
            }
            ?.distinct()
            ?.sorted()
            ?: emptyList()

        for (name in names) {
            val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val obj = JSONObject()
            for ((k, v) in prefs.all) {
                when (v) {
                    is String -> obj.put(k, v)
                    is Boolean -> obj.put(k, v)
                    is Int -> obj.put(k, v)
                    is Long -> obj.put(k, v)
                    is Float -> obj.put(k, v.toDouble())
                    else -> {
                        // Ignore unsupported types (Sets etc.) -- keep backup stable.
                    }
                }
            }
            root.put(name, obj)
        }

        return root.toString()
    }

    private fun importSharedPreferences(jsonContent: String) {
        val root = JSONObject(jsonContent)
        val names = root.keys()
        while (names.hasNext()) {
            val name = names.next()
            // Avoid touching encrypted creds file
            if (name == "encrypted_credentials") continue

            val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val obj = root.optJSONObject(name) ?: continue

            // Replace values
            prefs.edit().clear().apply()
            val editor = prefs.edit()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.get(k)
                when (v) {
                    is String -> editor.putString(k, v)
                    is Boolean -> editor.putBoolean(k, v)
                    is Int -> editor.putInt(k, v)
                    is Long -> editor.putLong(k, v)
                    is Double -> editor.putFloat(k, v.toFloat())
                }
            }
            editor.apply()
        }
    }

    private fun repairSharedPrefsNumericTypes() {
        // JSON round-trip can coerce Long -> Int for small values, which causes
        // ClassCastException on getLong. Normalize known Long keys back to Long.
        fun coerceLong(prefsName: String, keys: Set<String>) {
            val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            val all = prefs.all
            if (all.isEmpty()) return
            val editor = prefs.edit()
            var changed = false
            for (k in keys) {
                val v = all[k]
                when (v) {
                    is Int -> {
                        editor.putLong(k, v.toLong())
                        changed = true
                    }
                    is String -> {
                        val parsed = v.toLongOrNull()
                        if (parsed != null) {
                            editor.putLong(k, parsed)
                            changed = true
                        }
                    }
                }
            }
            if (changed) editor.apply()
        }

        coerceLong("sync_prefs", setOf("last_sync_time"))
        coerceLong("service_selection", setOf("selected_service_id"))
        coerceLong("playback_diagnostics", setOf("last_playback_updated_at"))
        coerceLong("backup_diagnostics", setOf("last_backup_zip_size", "last_backup_updated_at"))
        coerceLong("sync_diagnostics", setOf("updated_at"))
    }

    private fun exportCredentials(): String {
        val json = JSONObject()
        val creds = credentialsManager.getCredentials()
        if (creds != null) {
            json.put("server_url", creds.serverUrl)
            json.put("username", creds.username)
            json.put("password", creds.password)
        }
        return json.toString()
    }

    private fun importCredentials(jsonContent: String) {
        val json = JSONObject(jsonContent)
        val url = json.optString("server_url", "")
        val user = json.optString("username", "")
        val pass = json.optString("password", "")
        if (url.isNotBlank() && user.isNotBlank() && pass.isNotBlank()) {
            credentialsManager.saveCredentials(url, user, pass)
        }
    }

    private suspend fun exportDataStore(): String {
        val prefs = dataStore.data.first()
        val json = JSONObject()
        prefs.asMap().forEach { (key, value) ->
            when (value) {
                is String -> json.put(key.name, value)
                is Boolean -> json.put(key.name, value)
                is Int -> json.put(key.name, value)
                is Long -> json.put(key.name, value)
                is Float -> json.put(key.name, value.toDouble())
            }
        }
        return json.toString()
    }

    private suspend fun importDataStore(jsonContent: String) {
        val json = JSONObject(jsonContent)
        dataStore.edit { prefs ->
            json.keys().forEach { key ->
                val value = json.get(key)
                when (value) {
                    is String -> prefs[stringPreferencesKey(key)] = value
                    is Boolean -> prefs[booleanPreferencesKey(key)] = value
                    is Int -> prefs[androidx.datastore.preferences.core.intPreferencesKey(key)] = value
                    is Long -> prefs[androidx.datastore.preferences.core.longPreferencesKey(key)] = value
                    is Double -> prefs[androidx.datastore.preferences.core.floatPreferencesKey(key)] = value.toFloat()
                }
            }
        }
    }

    suspend fun validateBackupZip(zipFile: File): ValidationResult = withContext(Dispatchers.IO) {
        if (!zipFile.exists()) {
            return@withContext ValidationResult(false, "File does not exist")
        }

        // Check file size - 0 KB backups are corrupted
        val fileSize = zipFile.length()
        if (fileSize == 0L) {
            return@withContext ValidationResult(false, "Corrupted backup: File is empty (0 KB)")
        }
        
        // Warn if file is suspiciously small (less than 1 KB)
        if (fileSize < 1024) {
            return@withContext ValidationResult(false, "Corrupted backup: File is too small (${fileSize} bytes)")
        }

        val requiredFiles = setOf("meta.json", "settings.json", "db.sqlite")
        val foundFiles = mutableSetOf<String>()

        try {
            ZipInputStream(FileInputStream(zipFile)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    if (entry.name in requiredFiles) {
                        foundFiles.add(entry.name)
                    }
                    entry = zis.nextEntry
                }
            }

            if (foundFiles.size != requiredFiles.size) {
                val missing = requiredFiles - foundFiles
                return@withContext ValidationResult(false, "Missing required files: ${missing.joinToString()}")
            }

            return@withContext ValidationResult(true, null)
        } catch (e: Exception) {
            return@withContext ValidationResult(false, "Error reading ZIP: ${e.message}")
        }
    }
}

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String?
)

sealed class RestoreResult {
    object Success : RestoreResult()
    data class Error(val message: String) : RestoreResult()
}
