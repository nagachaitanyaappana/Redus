package com.redus.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Owns the native HTTP servers independently of MainActivity.
 *
 * A foreground service raises the hosting process importance and displays an ongoing
 * notification while one or more projects are being served. Android can still stop a
 * foreground service (force-stop, user stop, OEM restrictions, reboot), so this is not
 * a promise of an always-on server.
 */
class RedusHostingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        HostSession.init(this, File(filesDir, "redus-demo").absolutePath)
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A null intent means Android recreated a sticky service after process death.
        if (intent == null || intent.action == ACTION_RESTORE) {
            scope.launch { restoreDesiredHosts() }
            return START_STICKY
        }

        when (intent.action) {
            ACTION_START_PROJECT -> scope.launch { startProject(intent) }
            ACTION_STOP_PROJECT -> scope.launch {
                stopProject(intent.getStringExtra(EXTRA_PROJECT_ID).orEmpty())
            }
            ACTION_STOP_ALL -> scope.launch { stopAll() }
            ACTION_START_SANDBOX -> scope.launch { startSandbox(intent) }
            ACTION_STOP_SANDBOX -> scope.launch { stopSandbox() }
        }
        return START_STICKY
    }

    private suspend fun startProject(intent: Intent) {
        val id = intent.getStringExtra(EXTRA_PROJECT_ID) ?: return
        val name = intent.getStringExtra(EXTRA_PROJECT_NAME) ?: "Project"
        val root = intent.getStringExtra(EXTRA_ROOT_PATH) ?: return
        val port = intent.getIntExtra(EXTRA_PORT, HostSession.DEFAULT_PORT)
        val runtime = intent.getStringExtra(EXTRA_RUNTIME) ?: "static"
        val databasePath = intent.getStringExtra(EXTRA_DATABASE_PATH)
        val allowLan = intent.getBooleanExtra(EXTRA_ALLOW_LAN, false)

        runCatching {
            check(NativeBridge.isLoaded) { "Rust native engine library is not loaded." }
            val url = if (runtime == "rust_api") {
                NativeBridge.startRustService(
                    databasePath ?: error("Rust API project has no attached SQLite database."),
                    port,
                    allowLan
                )
            } else {
                NativeBridge.startStaticHost(root, port, allowLan)
            }
            val boundPort = url.substringAfterLast(':').toIntOrNull() ?: port
            HostSession.activeHosts[id] = RunningHost(id, url, boundPort, allowLan)
            rememberActiveIds()
            HostSession.addLog("INFO", "Started $name on :$boundPort (${if (allowLan) "LAN" else "private"})")
            updateNotification()
        }.onFailure { error ->
            HostSession.hostError = error.message ?: "Could not start $name."
            HostSession.addLog("ERROR", "Failed starting $name: ${HostSession.hostError}")
            updateNotification()
            stopIfIdle()
        }
    }

    private suspend fun stopProject(id: String) {
        val running = HostSession.activeHosts[id] ?: return
        val project = HostSession.projects.firstOrNull { it.id == id }
        runCatching {
            if (project?.runtimeKind == "rust_api") NativeBridge.stopRustServiceOnPort(running.port)
            else NativeBridge.stopStaticHostOnPort(running.port)
        }.onFailure { HostSession.addLog("ERROR", "Stop failed: ${it.message}") }
        HostSession.activeHosts.remove(id)
        rememberActiveIds()
        HostSession.addLog("INFO", "Stopped ${project?.name ?: id} on :${running.port}")
        updateNotification()
        stopIfIdle()
    }

    private suspend fun stopAll() {
        runCatching {
            if (NativeBridge.isLoaded) {
                NativeBridge.stopStaticHost()
                NativeBridge.stopRustService()
            }
        }.onFailure { HostSession.addLog("ERROR", "Stop-all failed: ${it.message}") }
        val count = HostSession.activeHosts.size
        HostSession.activeHosts.clear()
        HostSession.rustServiceUrl = null
        rememberActiveIds()
        prefs.edit().putBoolean(KEY_SANDBOX, false).apply()
        HostSession.addLog("INFO", "Stopped all $count project server(s)")
        updateNotification()
        stopSelf()
    }

    private suspend fun startSandbox(intent: Intent) {
        val port = intent.getIntExtra(EXTRA_PORT, 9000)
        val databasePath = intent.getStringExtra(EXTRA_DATABASE_PATH) ?: return
        val allowLan = intent.getBooleanExtra(EXTRA_ALLOW_LAN, false)
        runCatching {
            val url = NativeBridge.startRustService(databasePath, port, allowLan)
            HostSession.rustServiceUrl = url
            HostSession.rustServicePort = url.substringAfterLast(':').toIntOrNull() ?: port
            prefs.edit().putBoolean(KEY_SANDBOX, true).putInt(KEY_SANDBOX_PORT, HostSession.rustServicePort)
                .putString(KEY_SANDBOX_DB, databasePath).putBoolean(KEY_SANDBOX_LAN, allowLan).apply()
            HostSession.addLog("INFO", "Started Rust API sandbox on :${HostSession.rustServicePort}")
            updateNotification()
        }.onFailure {
            HostSession.hostError = it.message ?: "Could not start Rust API sandbox."
            HostSession.addLog("ERROR", "Rust API sandbox failed: ${HostSession.hostError}")
            stopIfIdle()
        }
    }

    private suspend fun stopSandbox() {
        runCatching { NativeBridge.stopRustServiceOnPort(HostSession.rustServicePort) }
        HostSession.rustServiceUrl = null
        prefs.edit().putBoolean(KEY_SANDBOX, false).apply()
        HostSession.addLog("INFO", "Stopped Rust API sandbox")
        updateNotification()
        stopIfIdle()
    }

    private suspend fun restoreDesiredHosts() {
        if (!NativeBridge.isLoaded) {
            HostSession.addLog("ERROR", "Cannot restore hosted projects: native engine unavailable.")
            stopSelf()
            return
        }
        val ids = prefs.getStringSet(KEY_ACTIVE_IDS, emptySet()).orEmpty().toList()
        for (id in ids) {
            val project = HostSession.projects.firstOrNull { it.id == id } ?: continue
            if (!File(project.rootPath).exists()) {
                HostSession.addLog("WARN", "Cannot resume ${project.name}: project folder is missing.")
                continue
            }
            val result = runCatching {
                if (project.runtimeKind == "rust_api") {
                    NativeBridge.startRustService(
                        project.databaseName?.let { SqliteManager.databasePath(this, it) }
                            ?: error("No SQLite database attached."),
                        project.port,
                        prefs.getBoolean("lan_$id", HostSession.lanAccess)
                    )
                } else {
                    NativeBridge.startStaticHost(project.rootPath, project.port, prefs.getBoolean("lan_$id", HostSession.lanAccess))
                }
            }
            result.onSuccess { url ->
                val boundPort = url.substringAfterLast(':').toIntOrNull() ?: project.port
                val allowLan = prefs.getBoolean("lan_$id", HostSession.lanAccess)
                HostSession.activeHosts[id] = RunningHost(id, url, boundPort, allowLan)
                HostSession.addLog("INFO", "Resumed ${project.name} on :$boundPort")
            }.onFailure {
                HostSession.addLog("ERROR", "Could not resume ${project.name}: ${it.message}")
            }
        }
        if (prefs.getBoolean(KEY_SANDBOX, false)) {
            runCatching {
                NativeBridge.startRustService(
                    prefs.getString(KEY_SANDBOX_DB, null) ?: error("Sandbox database path missing."),
                    prefs.getInt(KEY_SANDBOX_PORT, 9000),
                    prefs.getBoolean(KEY_SANDBOX_LAN, false)
                )
            }.onSuccess { HostSession.rustServiceUrl = it }
                .onFailure { HostSession.addLog("ERROR", "Could not resume Rust sandbox: ${it.message}") }
        }
        rememberActiveIds()
        updateNotification()
        stopIfIdle()
    }

    private fun rememberActiveIds() {
        val editor = prefs.edit().putStringSet(KEY_ACTIVE_IDS, HostSession.activeHosts.keys.toSet())
        HostSession.activeHosts.forEach { (id, host) -> editor.putBoolean("lan_$id", host.allowLan) }
        editor.commit()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val count = HostSession.activeHosts.size + if (HostSession.rustServiceUrl != null) 1 else 0
        val stopIntent = Intent(this, RedusHostingService::class.java).setAction(ACTION_STOP_ALL)
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(if (count == 0) "Redus hosting engine" else "Redus is hosting")
            .setContentText(if (count == 0) "Preparing hosting service" else "$count service(s) running · Tap to manage")
            .setContentIntent(PendingIntent.getActivity(
                this, 2, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ))
            .setOngoing(count > 0)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "Stop all", stopPending)
            .build()
    }

    private fun stopIfIdle() {
        if (HostSession.activeHosts.isEmpty() && HostSession.rustServiceUrl == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Redus hosting", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shows when Redus web services are running." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "redus_hosting"
        private const val NOTIFICATION_ID = 8042
        private const val PREFS = "redus_hosting_state"
        private const val KEY_ACTIVE_IDS = "active_project_ids"
        private const val KEY_SANDBOX = "sandbox_active"
        private const val KEY_SANDBOX_PORT = "sandbox_port"
        private const val KEY_SANDBOX_DB = "sandbox_database"
        private const val KEY_SANDBOX_LAN = "sandbox_lan"

        private const val ACTION_RESTORE = "com.redus.app.action.RESTORE"
        private const val ACTION_START_PROJECT = "com.redus.app.action.START_PROJECT"
        private const val ACTION_STOP_PROJECT = "com.redus.app.action.STOP_PROJECT"
        private const val ACTION_STOP_ALL = "com.redus.app.action.STOP_ALL"
        private const val ACTION_START_SANDBOX = "com.redus.app.action.START_SANDBOX"
        private const val ACTION_STOP_SANDBOX = "com.redus.app.action.STOP_SANDBOX"

        private const val EXTRA_PROJECT_ID = "project_id"
        private const val EXTRA_PROJECT_NAME = "project_name"
        private const val EXTRA_ROOT_PATH = "root_path"
        private const val EXTRA_PORT = "port"
        private const val EXTRA_RUNTIME = "runtime"
        private const val EXTRA_DATABASE_PATH = "database_path"
        private const val EXTRA_ALLOW_LAN = "allow_lan"

        fun startProject(context: Context, project: ProjectItem, allowLan: Boolean) {
            val intent = Intent(context, RedusHostingService::class.java)
                .setAction(ACTION_START_PROJECT)
                .putExtra(EXTRA_PROJECT_ID, project.id)
                .putExtra(EXTRA_PROJECT_NAME, project.name)
                .putExtra(EXTRA_ROOT_PATH, project.rootPath)
                .putExtra(EXTRA_PORT, project.port)
                .putExtra(EXTRA_RUNTIME, project.runtimeKind)
                .putExtra(EXTRA_ALLOW_LAN, allowLan)
                .putExtra(EXTRA_DATABASE_PATH, project.databaseName?.let { SqliteManager.databasePath(context, it) })
            context.startForegroundService(intent)
        }

        fun stopProject(context: Context, projectId: String) {
            context.startService(Intent(context, RedusHostingService::class.java)
                .setAction(ACTION_STOP_PROJECT).putExtra(EXTRA_PROJECT_ID, projectId))
        }

        fun stopAll(context: Context) {
            context.startService(Intent(context, RedusHostingService::class.java).setAction(ACTION_STOP_ALL))
        }

        fun startSandbox(context: Context, databasePath: String, port: Int, allowLan: Boolean) {
            context.startForegroundService(Intent(context, RedusHostingService::class.java)
                .setAction(ACTION_START_SANDBOX)
                .putExtra(EXTRA_DATABASE_PATH, databasePath)
                .putExtra(EXTRA_PORT, port)
                .putExtra(EXTRA_ALLOW_LAN, allowLan))
        }

        fun stopSandbox(context: Context) {
            context.startService(Intent(context, RedusHostingService::class.java).setAction(ACTION_STOP_SANDBOX))
        }
    }
}
