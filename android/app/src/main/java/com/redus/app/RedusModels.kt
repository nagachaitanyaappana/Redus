package com.redus.app

import android.app.ActivityManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.util.AtomicFile
import android.os.Build
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

enum class RedusTab(val label: String) {
    OVERVIEW("Home"),
    PROJECTS("Projects"),
    RUNTIMES("Engine"),
    DATABASES("Data")
}

data class ProjectItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val rootPath: String,
    val port: Int,
    val isBundled: Boolean = false,
    val runtimeKind: String = "static",
    val databaseName: String? = null
)

data class RunningHost(
    val projectId: String,
    val url: String,
    val port: Int,
    val allowLan: Boolean
)

data class LogEntry(
    val timestamp: String,
    val level: String,
    val message: String
)

data class TableSummary(
    val name: String,
    val rowCount: Long
)

data class DbFileInfo(
    val fileName: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val tableCount: Int
)

data class QueryResult(
    val columns: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList(),
    val affectedMessage: String? = null,
    val error: String? = null
)

data class DbProfile(
    val id: String,
    val name: String,
    val engine: String,
    val host: String,
    val port: Int,
    val databaseName: String
)

data class DeviceInfo(
    val abi: String,
    val cores: Int,
    val totalRamMb: Long,
    val freeStorageGb: Double,
    val androidVersion: String,
    val sdkInt: Int
)

object NativeBridge {
    private val loaded: Boolean = runCatching {
        System.loadLibrary("redus_core")
        true
    }.getOrDefault(false)

    val isLoaded: Boolean get() = loaded

    external fun engineVersion(): String
    external fun startStaticHost(root: String, port: Int, allowLan: Boolean): String
    external fun stopStaticHostOnPort(port: Int)
    external fun stopStaticHost()
    external fun startRustService(databasePath: String, port: Int, allowLan: Boolean): String
    external fun stopRustServiceOnPort(port: Int)
    external fun stopRustService()
}

/**
 * Process-scoped state holder backed by SharedPreferences for persistence across restarts.
 * Keeps the active host state in sync with Rust's ACTIVE_STATIC_HOST singleton.
 */
object HostSession {
    private const val PREFS = "redus_prefs"
    private const val KEY_PROJECTS = "projects_json"
    private const val KEY_PROFILES = "db_profiles_json"
    private const val KEY_LAN = "lan_access"
    private const val KEY_DEFAULT_PORT = "default_port"
    private const val PROJECT_MANIFEST = "redus-projects.json"
    const val DEFAULT_PORT = 8080

    private fun projectManifest(context: Context): AtomicFile =
        AtomicFile(File(context.filesDir, PROJECT_MANIFEST))

    var initialized = false
        private set
    var projectStorageAvailable by mutableStateOf(true)

    var engineVersion by mutableStateOf<String?>(null)
    var lanAccess by mutableStateOf(false)
    var defaultPort by mutableStateOf(DEFAULT_PORT)
    var hostError by mutableStateOf<String?>(null)
    var isBusy by mutableStateOf(false)
    var demoReady by mutableStateOf(false)
    var selectedTab by mutableStateOf(RedusTab.OVERVIEW)

    var rustServiceUrl by mutableStateOf<String?>(null)
    var rustServicePort by mutableStateOf(9000)

    val activeHosts = mutableStateMapOf<String, RunningHost>()
    val projects = mutableStateListOf<ProjectItem>()
    val logs = mutableStateListOf<LogEntry>()
    val dbProfiles = mutableStateListOf<DbProfile>()

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun init(context: Context, demoRootPath: String) {
        if (initialized) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        defaultPort = prefs.getInt(KEY_DEFAULT_PORT, DEFAULT_PORT).coerceIn(1024, 65535)
        lanAccess = prefs.getBoolean(KEY_LAN, false)

        if (NativeBridge.isLoaded) {
            engineVersion = runCatching { NativeBridge.engineVersion() }.getOrNull()
        }

        // The atomic manifest is the canonical project store. Read legacy SharedPreferences
        // only when migrating an installation that does not have the manifest yet.
        val projectJson = runCatching {
            val manifest = projectManifest(context)
            if (manifest.baseFile.isFile) {
                manifest.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                prefs.getString(KEY_PROJECTS, null)
            }
        }.onFailure { error ->
            projectStorageAvailable = false
            hostError = "Could not read the saved project manifest: ${error.message ?: "unknown storage error"}"
            addLog("ERROR", hostError!!)
        }.getOrNull()

        val loadedProjects = try {
            parseProjects(projectJson)
        } catch (error: Exception) {
            projectStorageAvailable = false
            // Keep the original bytes available for recovery; never silently replace a bad
            // manifest with an empty project list.
            val backup = File(context.filesDir, "$PROJECT_MANIFEST.corrupt")
            if (!backup.exists() && !projectJson.isNullOrBlank()) {
                runCatching { backup.writeText(projectJson, Charsets.UTF_8) }
            }
            hostError = "Saved projects could not be decoded. The original manifest was preserved for recovery."
            addLog("ERROR", hostError!!)
            emptyList()
        }

        projects.clear()
        val demo = loadedProjects.firstOrNull { it.isBundled }
            ?: ProjectItem(
                id = "demo-site",
                name = "Demo website",
                subtitle = "Static HTML, CSS & JS",
                rootPath = demoRootPath,
                port = defaultPort,
                isBundled = true
            )
        projects.add(demo.copy(rootPath = demoRootPath))
        // Do not discard project records just because their files are temporarily missing.
        // Keeping the metadata visible is safer than making the user's project look deleted.
        loadedProjects.filterNot { it.isBundled }.forEach { project ->
            projects.add(project)
            if (!File(project.rootPath).exists()) {
                addLog("WARN", "Project folder missing for ${project.name}; project entry was retained.")
            }
        }

        dbProfiles.clear()
        dbProfiles.addAll(parseProfiles(prefs.getString(KEY_PROFILES, null)))

        addLog("INFO", engineVersion?.let { "Loaded $it" } ?: "Rust native engine unavailable")
        initialized = true
    }

    fun persistProjects(context: Context) {
        check(projectStorageAvailable) {
            "Saved project data could not be loaded. Changes are disabled to protect the existing data."
        }
        val arr = JSONArray()
        projects.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("subtitle", p.subtitle)
                    .put("rootPath", p.rootPath)
                    .put("port", p.port)
                    .put("isBundled", p.isBundled)
                    .put("runtimeKind", p.runtimeKind)
                    .put("databaseName", p.databaseName)
            )
        }
        val json = arr.toString()
        val manifest = projectManifest(context)
        var stream: java.io.FileOutputStream? = null
        try {
            stream = manifest.startWrite()
            stream.write(json.toByteArray(Charsets.UTF_8))
            manifest.finishWrite(stream)
            stream = null

            // Keep the previous preference value as a migration/compatibility backup.
            check(
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_PROJECTS, json)
                    .commit()
            ) { "Project manifest was saved, but the compatibility backup could not be updated." }
        } catch (error: Exception) {
            if (stream != null) manifest.failWrite(stream)
            throw error
        }
    }

    fun persistSettings(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LAN, lanAccess)
            .putInt(KEY_DEFAULT_PORT, defaultPort)
            .apply()
    }

    fun persistProfiles(context: Context) {
        val arr = JSONArray()
        dbProfiles.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("engine", p.engine)
                    .put("host", p.host)
                    .put("port", p.port)
                    .put("databaseName", p.databaseName)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES, arr.toString())
            .apply()
    }

    fun updateProjectPort(context: Context, projectId: String, newPort: Int) {
        val idx = projects.indexOfFirst { it.id == projectId }
        if (idx >= 0) {
            projects[idx] = projects[idx].copy(port = newPort)
            if (projects[idx].isBundled) defaultPort = newPort
            persistProjects(context)
            persistSettings(context)
            addLog("INFO", "Updated ${projects[idx].name} port to $newPort")
        }
    }

    fun addLog(level: String, message: String) {
        logs.add(0, LogEntry(timeFmt.format(Date()), level, message))
        while (logs.size > 60) logs.removeAt(logs.lastIndex)
    }

    fun clearLogs() {
        logs.clear()
    }

    fun createStarterProject(context: Context, rawName: String, port: Int): ProjectItem {
        val cleanName = rawName.trim().ifBlank { "My static site" }
        val id = UUID.randomUUID().toString().take(8)
        val dir = File(context.filesDir, "projects/$id").apply { mkdirs() }
        val safeTitle = cleanName.replace("<", "&lt;").replace(">", "&gt;")
        File(dir, "index.html").writeText(
            """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>$safeTitle</title>
              <style>
                body{margin:0;min-height:100vh;display:grid;place-items:center;font-family:system-ui,sans-serif;background:#0f172a;color:#f8fafc;padding:24px;box-sizing:border-box}
                main{max-width:540px;background:#1e293b;border:1px solid #334155;border-radius:20px;padding:28px}
                small{color:#60a5fa;letter-spacing:.14em;font-weight:700}
                h1{margin:12px 0 8px;font-size:32px}
                p{color:#cbd5e1;line-height:1.6}
                code{color:#93c5fd}
              </style>
            </head>
            <body>
              <main>
                <small>HOSTED BY REDUS</small>
                <h1>$safeTitle</h1>
                <p>This static website is running locally on Android on fixed port <code>$port</code>.</p>
              </main>
            </body>
            </html>
            """.trimIndent()
        )
        val item = ProjectItem(
            id = id,
            name = cleanName,
            subtitle = "Starter HTML project",
            rootPath = dir.absolutePath,
            port = port,
            isBundled = false
        )
        projects.add(item)
        persistProjects(context)
        addLog("INFO", "Created project \"$cleanName\" on port $port")
        return item
    }

    fun createRustProject(context: Context, rawName: String, port: Int): ProjectItem {
        val cleanName = rawName.trim().ifBlank { "Rust API" }
        val id = UUID.randomUUID().toString().take(8)
        val dir = File(context.filesDir, "projects/$id").apply { mkdirs() }
        val databaseName = SqliteManager.createDatabase(context, "rust_api_$id")
        File(dir, "redus-project.json").writeText(
            JSONObject()
                .put("name", cleanName)
                .put("runtime", "redus_embedded_rust_api")
                .put("version", 1)
                .toString(2)
        )
        val item = ProjectItem(
            id = id,
            name = cleanName,
            subtitle = "Rust API · embedded native service",
            rootPath = dir.absolutePath,
            port = port,
            runtimeKind = "rust_api",
            databaseName = databaseName
        )
        projects.add(item)
        persistProjects(context)
        addLog("INFO", "Created Rust API project \"$cleanName\" on port $port")
        return item
    }

    fun renameProject(context: Context, projectId: String, rawName: String) {
        val cleanName = rawName.trim()
        require(cleanName.isNotBlank()) { "Project name cannot be empty." }
        val index = projects.indexOfFirst { it.id == projectId }
        require(index >= 0) { "Project not found." }
        projects[index] = projects[index].copy(name = cleanName)
        if (projects[index].runtimeKind == "rust_api") {
            File(projects[index].rootPath, "redus-project.json").writeText(
                JSONObject()
                    .put("name", cleanName)
                    .put("runtime", "redus_embedded_rust_api")
                    .put("version", 1)
                    .toString(2)
            )
        }
        persistProjects(context)
        addLog("INFO", "Renamed project to \"$cleanName\"")
    }

    fun attachDatabase(context: Context, projectId: String, databaseName: String?) {
        val index = projects.indexOfFirst { it.id == projectId }
        require(index >= 0) { "Project not found." }
        require(projects[index].runtimeKind == "rust_api") { "Only Rust API projects can use managed databases right now." }
        require(!activeHosts.containsKey(projectId)) { "Stop this project before changing its database." }
        require(databaseName == null || SqliteManager.listDatabases(context).contains(databaseName)) {
            "Database does not exist."
        }
        projects[index] = projects[index].copy(databaseName = databaseName)
        persistProjects(context)
        addLog("INFO", "Updated database association for ${projects[index].name}")
    }
    fun deleteProject(context: Context, project: ProjectItem) {
        if (project.isBundled) return
        if (activeHosts.containsKey(project.id)) return
        projects.removeAll { it.id == project.id }
        runCatching { File(project.rootPath).deleteRecursively() }
        persistProjects(context)
        if (project.databaseName != null) {
            addLog("INFO", "Deleted project \"${project.name}\"; kept database ${project.databaseName}")
        } else {
            addLog("INFO", "Deleted project \"${project.name}\"")
        }
    }

    private fun parseProjects(json: String?): List<ProjectItem> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = JSONArray(json)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    ProjectItem(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        subtitle = obj.optString("subtitle", "Static site"),
                        rootPath = obj.getString("rootPath"),
                        port = obj.optInt("port", DEFAULT_PORT).coerceIn(1024, 65535),
                        isBundled = obj.optBoolean("isBundled", false),
                        runtimeKind = obj.optString("runtimeKind", "static"),
                        databaseName = obj.optString("databaseName").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    private fun parseProfiles(json: String?): List<DbProfile> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        DbProfile(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            engine = obj.getString("engine"),
                            host = obj.getString("host"),
                            port = obj.optInt("port", 5432),
                            databaseName = obj.optString("databaseName", "postgres")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

object SqliteManager {
    private fun dbDir(context: Context): File = File(context.filesDir, "redus_dbs").apply { mkdirs() }

    fun databasePath(context: Context, fileName: String): String =
        safeDbFile(context, fileName).absolutePath

    private fun safeDbFile(context: Context, fileName: String): File {
        require(fileName.matches(Regex("[A-Za-z0-9_-]+\\.db"))) { "Invalid database file name." }
        val directory = dbDir(context).canonicalFile
        val file = File(directory, fileName).canonicalFile
        require(file.parentFile == directory) { "Database path is outside Redus storage." }
        return file
    }

    fun listDatabases(context: Context): List<String> =
        dbDir(context).listFiles()
            ?.filter { it.isFile && it.name.matches(Regex("[A-Za-z0-9_-]+\\.db")) }
            ?.map { it.name }
            ?.sorted()
            .orEmpty()

    fun databaseInfo(context: Context, fileName: String): DbFileInfo {
        val file = safeDbFile(context, fileName)
        require(file.isFile) { "Database does not exist." }
        return DbFileInfo(file.name, file.length(), file.lastModified(), listTables(context, fileName).size)
    }

    fun createDatabase(context: Context, rawName: String): String {
        val safe = rawName.trim().removeSuffix(".db")
            .replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_').ifBlank { "app" }
        val fileName = "$safe.db"
        val file = safeDbFile(context, fileName)
        require(!file.exists()) { "A database named $fileName already exists." }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.enableWriteAheadLogging()
            db.execSQL("PRAGMA user_version = 1")
        }
        return fileName
    }

    fun renameDatabase(context: Context, oldName: String, rawNewName: String): String {
        require(HostSession.projects.none { it.databaseName == oldName && HostSession.activeHosts.containsKey(it.id) }) {
            "Stop every project using this database before renaming it."
        }
        val oldFile = safeDbFile(context, oldName)
        require(oldFile.isFile) { "Database does not exist." }
        val safe = rawNewName.trim().removeSuffix(".db")
            .replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_')
        require(safe.isNotBlank()) { "Enter a valid database name." }
        val newName = "$safe.db"
        val newFile = safeDbFile(context, newName)
        require(!newFile.exists()) { "A database named $newName already exists." }
        SQLiteDatabase.openDatabase(oldFile.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() }
        }
        check(oldFile.renameTo(newFile)) { "Could not rename database file." }
        return newName
    }

    fun deleteDatabase(context: Context, fileName: String) {
        require(HostSession.projects.none { it.databaseName == fileName && HostSession.activeHosts.containsKey(it.id) }) {
            "Stop every project using this database before deleting it."
        }
        val file = safeDbFile(context, fileName)
        if (!file.exists()) return
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        }
        check(file.delete()) { "Could not delete database file." }
        File(file.parentFile, "$fileName-journal").delete()
        File(file.parentFile, "$fileName-wal").delete()
        File(file.parentFile, "$fileName-shm").delete()
    }

    fun listTables(context: Context, fileName: String): List<TableSummary> {
        val file = safeDbFile(context, fileName)
        if (!file.exists()) return emptyList()
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val tables = mutableListOf<TableSummary>()
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' ORDER BY name",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0)
                    val quoted = "\"" + name.replace("\"", "\"\"") + "\""
                    val count = runCatching {
                        db.rawQuery("SELECT COUNT(*) FROM $quoted", null).use { c ->
                            if (c.moveToFirst()) c.getLong(0) else 0L
                        }
                    }.getOrDefault(0L)
                    tables.add(TableSummary(name, count))
                }
            }
            tables
        }
    }

    fun tableDefinition(context: Context, fileName: String, tableName: String): String? {
        val file = safeDbFile(context, fileName)
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name=?", arrayOf(tableName))
                .use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }
    }

    fun seedSampleTable(context: Context, fileName: String) {
        val file = safeDbFile(context, fileName)
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.beginTransaction()
            try {
                db.execSQL("CREATE TABLE IF NOT EXISTS notes (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, status TEXT NOT NULL)")
                db.execSQL("INSERT INTO notes (title, status) SELECT 'Redus static server', 'live' WHERE NOT EXISTS (SELECT 1 FROM notes)")
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    fun runQuery(context: Context, fileName: String, sql: String): QueryResult {
        val trimmed = sql.trim()
        if (trimmed.isEmpty()) return QueryResult(error = "Enter a SQL statement.")
        val file = safeDbFile(context, fileName)
        if (!file.isFile) return QueryResult(error = "Database does not exist.")
        if (Regex("(?i)\\b(ATTACH|DETACH|LOAD_EXTENSION)\\b").containsMatchIn(trimmed)) {
            return QueryResult(error = "ATTACH, DETACH and extension loading are disabled in the Redus SQL console.")
        }
        return runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val isSelect = trimmed.startsWith("SELECT", ignoreCase = true) ||
                    trimmed.startsWith("PRAGMA", ignoreCase = true) ||
                    trimmed.startsWith("EXPLAIN", ignoreCase = true) ||
                    trimmed.startsWith("WITH", ignoreCase = true)
                if (isSelect) {
                    db.rawQuery(trimmed, null).use { cursor ->
                        val cols = cursor.columnNames.toList()
                        val rows = mutableListOf<List<String>>()
                        while (cursor.moveToNext() && rows.size < 200) {
                            rows.add(cols.indices.map { i -> if (cursor.isNull(i)) "NULL" else cursor.getString(i) ?: "" })
                        }
                        QueryResult(columns = cols, rows = rows)
                    }
                } else {
                    db.execSQL(trimmed)
                    QueryResult(affectedMessage = "Statement executed successfully.")
                }
            }
        }.getOrElse { error -> QueryResult(error = error.message ?: "SQL execution failed.") }
    }

    fun vacuum(context: Context, fileName: String) {
        val file = safeDbFile(context, fileName)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db -> db.execSQL("VACUUM") }
    }

    fun integrityCheck(context: Context, fileName: String): String {
        val file = safeDbFile(context, fileName)
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else "No result"
            }
        }
    }

    fun exportDatabase(context: Context, fileName: String, destination: Uri) {
        val file = safeDbFile(context, fileName)
        require(file.isFile) { "Database does not exist." }
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() }
        }
        context.contentResolver.openOutputStream(destination, "w")?.use { output ->
            file.inputStream().buffered().use { input -> input.copyTo(output) }
        } ?: error("Could not open destination for export.")
    }

    fun importDatabase(context: Context, source: Uri, rawName: String): String {
        val safe = rawName.trim().removeSuffix(".db")
            .replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_')
        require(safe.isNotBlank()) { "Enter a valid database name." }
        val fileName = "$safe.db"
        val destination = safeDbFile(context, fileName)
        require(!destination.exists()) { "A database named $fileName already exists." }
        val temp = File(dbDir(context), ".$safe.importing")
        try {
            context.contentResolver.openInputStream(source)?.use { input ->
                temp.outputStream().buffered().use { output -> input.copyTo(output) }
            } ?: error("Could not open selected database file.")
            val header = temp.inputStream().use { input -> ByteArray(16).also { input.read(it) } }
            require(String(header, Charsets.US_ASCII).startsWith("SQLite format 3")) {
                "Selected file is not a valid SQLite database."
            }
            SQLiteDatabase.openDatabase(temp.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val result = db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else "No result"
                }
                require(result == "ok") { "Database integrity check failed: $result" }
            }
            check(temp.renameTo(destination)) { "Could not move imported database into Redus storage." }
            return fileName
        } finally {
            temp.delete()
        }
    }
}

object DeviceProbe {
    fun inspect(context: Context): DeviceInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val stat = StatFs(context.filesDir.absolutePath)
        val freeGb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        return DeviceInfo(
            abi = abi,
            cores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = totalRamMb,
            freeStorageGb = freeGb,
            androidVersion = Build.VERSION.RELEASE ?: "?",
            sdkInt = Build.VERSION.SDK_INT
        )
    }
}

fun localIpv4Addresses(): List<String> {
    return try {
        val all = NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { network -> network.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            .filter { address ->
                val host = address.hostAddress.orEmpty()
                host.isNotBlank() && !host.startsWith("192.0.0.")
            }
        val siteLocal = all.filter { it.isSiteLocalAddress }.mapNotNull { it.hostAddress }
        (siteLocal.ifEmpty { all.mapNotNull { it.hostAddress } })
            .distinct()
            .sorted()
    } catch (_: Exception) {
        emptyList()
    }
}

object GitCloner {
    /**
     * Downloads and safely extracts a public GitHub/GitLab repository branch archive
     * (or direct .zip URL) into app-private project storage.
     * Supports automatic main -> master fallback when no branch is explicitly required.
     */
    fun cloneRepository(
        context: Context,
        rawUrl: String,
        requestedBranch: String,
        port: Int
    ): ProjectItem {
        val cleanedUrl = rawUrl.trim().removeSuffix("/").removeSuffix(".git")
        require(cleanedUrl.startsWith("https://") || cleanedUrl.startsWith("http://")) {
            "Enter a valid http(s) Git repository URL."
        }
        val branchInput = requestedBranch.trim()
        val candidateUrls = buildArchiveCandidates(cleanedUrl, branchInput)
        val repoName = deriveRepoName(cleanedUrl)

        val id = UUID.randomUUID().toString().take(8)
        val targetDir = File(context.filesDir, "projects/$id").apply { mkdirs() }

        var lastError: String? = null
        var extracted = false
        var usedBranch = branchInput.ifBlank { "main" }

        for ((archiveUrl, branchLabel) in candidateUrls) {
            val conn = runCatching {
                (URL(archiveUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Redus-Android/0.1.0")
                }
            }.getOrElse { err ->
                lastError = err.message ?: "Network error"
                continue
            }

            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    lastError = "HTTP $code from $archiveUrl"
                    continue
                }
                extractZipSafely(conn.inputStream, targetDir)
                usedBranch = branchLabel
                extracted = true
                break
            } catch (err: Exception) {
                lastError = err.message ?: "Failed to extract archive"
                targetDir.deleteRecursively()
                targetDir.mkdirs()
            } finally {
                conn.disconnect()
            }
        }

        if (!extracted) {
            targetDir.deleteRecursively()
            error(lastError ?: "Could not clone repository.")
        }

        // Flatten single top-level wrapper folder produced by GitHub/GitLab archives
        val entries = targetDir.listFiles().orEmpty()
        val repoRoot = if (entries.size == 1 && entries[0].isDirectory) entries[0] else targetDir

        // Detect build output directory following React / Vite / Next / GitHub Pages / Cloudflare Pages conventions
        val buildCandidates = listOf("dist", "build", "out", "_site", "public", "docs")
        val detectedBuildDir = buildCandidates
            .map { File(repoRoot, it) }
            .firstOrNull { it.isDirectory && File(it, "index.html").isFile }
        val sourceWebRoot = detectedBuildDir ?: repoRoot

        // Keep ONLY the build output on disk and delete all source code/metadata
        val siteDir = File(context.filesDir, "projects/$id-site").apply {
            deleteRecursively()
            mkdirs()
        }
        if (detectedBuildDir != null) {
            sourceWebRoot.copyRecursively(siteDir, overwrite = true)
        } else {
            // Strip obvious non-runtime source/config files if serving from root
            val skipNames = setOf(
                ".git", ".github", ".gitignore", ".gitattributes",
                "node_modules", "src", "package.json", "package-lock.json",
                "pnpm-lock.yaml", "yarn.lock", "tsconfig.json", "README.md",
                "LICENSE", "Cargo.toml", "Cargo.lock"
            )
            sourceWebRoot.listFiles().orEmpty().forEach { child ->
                if (child.name !in skipNames) {
                    child.copyRecursively(File(siteDir, child.name), overwrite = true)
                }
            }
        }
        // Delete original extracted source directory completely
        targetDir.deleteRecursively()

        // Rename clean build folder to projects/<id>
        val finalDir = File(context.filesDir, "projects/$id")
        if (!siteDir.renameTo(finalDir)) {
            siteDir.copyRecursively(finalDir, overwrite = true)
            siteDir.deleteRecursively()
        }

        val platformLabel = when (detectedBuildDir?.name) {
            "dist" -> "dist/ (Vite/Vue/Astro)"
            "build" -> "build/ (React CRA)"
            "out" -> "out/ (Next export)"
            "_site" -> "_site/ (Pages)"
            "public" -> "public/ (Static)"
            "docs" -> "docs/ (GitHub Pages)"
            else -> "root static"
        }

        return ProjectItem(
            id = id,
            name = repoName,
            subtitle = "$platformLabel · source stripped ($usedBranch)",
            rootPath = finalDir.absolutePath,
            port = port.coerceIn(1024, 65535),
            isBundled = false
        )
    }

    private fun buildArchiveCandidates(cleanedUrl: String, branchInput: String): List<Pair<String, String>> {
        if (cleanedUrl.endsWith(".zip", ignoreCase = true)) {
            return listOf(cleanedUrl to "zip")
        }
        val branches = if (branchInput.isNotBlank()) listOf(branchInput) else listOf("main", "master")
        return when {
            cleanedUrl.contains("github.com/", ignoreCase = true) -> {
                val repoPath = cleanedUrl.substringAfter("github.com/").trim('/')
                require(repoPath.count { it == '/' } >= 1) {
                    "Use a full GitHub URL like https://github.com/owner/repo"
                }
                branches.map { branch ->
                    "https://codeload.github.com/$repoPath/zip/refs/heads/$branch" to branch
                }
            }
            cleanedUrl.contains("gitlab.com/", ignoreCase = true) -> {
                val repoPath = cleanedUrl.substringAfter("gitlab.com/").trim('/')
                val repoSlug = repoPath.substringAfterLast('/')
                branches.map { branch ->
                    "https://gitlab.com/$repoPath/-/archive/$branch/$repoSlug-$branch.zip" to branch
                }
            }
            else -> listOf(cleanedUrl to (branchInput.ifBlank { "archive" }))
        }
    }

    private fun deriveRepoName(cleanedUrl: String): String {
        val last = cleanedUrl.substringBefore('?').substringAfterLast('/')
            .removeSuffix(".zip")
            .ifBlank { "git-project" }
        return last
    }

    private fun extractZipSafely(input: java.io.InputStream, destDir: File) {
        val canonicalDest = destDir.canonicalPath + File.separator
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            var filesExtracted = 0
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                val canonicalOut = outFile.canonicalPath
                // Zip Slip protection: reject paths escaping destDir
                if (!canonicalOut.startsWith(canonicalDest) && canonicalOut != destDir.canonicalPath) {
                    error("Unsafe archive path rejected: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.outputStream().use { out -> zip.copyTo(out) }
                    filesExtracted++
                    if (filesExtracted > 4000) {
                        error("Repository archive exceeds 4,000 file limit.")
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
            if (filesExtracted == 0) {
                error("Repository archive was empty.")
            }
        }
    }
}
