package com.redus.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        super.onCreate(savedInstanceState)

        val demoRootFile = File(filesDir, "redus-demo")
        HostSession.init(this, demoRootFile.absolutePath)

        setContent {
            RedusTheme {
                RedusApp(demoRootFile = demoRootFile)
            }
        }
    }

    internal fun copyAssetFolder(assetPath: String, destination: File) {
        val children = assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            if (destination.isDirectory) destination.deleteRecursively()
            destination.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        } else {
            if (destination.isFile) destination.delete()
            destination.mkdirs()
            children.forEach { child ->
                copyAssetFolder("$assetPath/$child", File(destination, child))
            }
        }
    }
}

@Composable
private fun RedusApp(demoRootFile: File) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var copiedUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedUrl) {
        if (copiedUrl != null) {
            delay(1800.milliseconds)
            copiedUrl = null
        }
    }

    LaunchedEffect(demoRootFile.absolutePath) {
        if (!HostSession.demoReady) {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    activity?.copyAssetFolder("demo", demoRootFile)
                }
            }
            if (result.isSuccess) {
                HostSession.demoReady = true
            } else {
                val msg = result.exceptionOrNull()?.message ?: "Could not prepare demo files."
                HostSession.hostError = msg
                HostSession.addLog("ERROR", msg)
            }
        }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun copyUrl(url: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Redus URL", url))
            copiedUrl = url
            showMessage("Copied $url")
        }
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        }.onFailure {
            val msg = "No browser app found to open $url"
            HostSession.hostError = msg
            HostSession.addLog("ERROR", msg)
            showMessage(msg)
        }
    }

    fun startProject(project: ProjectItem) {
        if (HostSession.isBusy) return
        HostSession.isBusy = true
        HostSession.hostError = null
        val allowLan = HostSession.lanAccess
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (project.isBundled && !HostSession.demoReady) {
                        activity?.copyAssetFolder("demo", demoRootFile)
                        HostSession.demoReady = true
                    }
                    if (!NativeBridge.isLoaded) {
                        error("Rust native engine library is not loaded.")
                    }
                    if (project.runtimeKind == "rust_api") {
                        val dbName = project.databaseName ?: error("Rust project has no attached SQLite database.")
                        NativeBridge.startRustService(
                            SqliteManager.databasePath(context, dbName),
                            project.port,
                            allowLan
                        )
                    } else {
                        NativeBridge.startStaticHost(project.rootPath, project.port, allowLan)
                    }
                }.getOrElse { err ->
                    "ERROR: ${err.message ?: "Native engine unavailable"}"
                }
            }
            if (result.startsWith("ERROR:")) {
                val errMsg = result.removePrefix("ERROR:").trim()
                val friendly = if (errMsg.contains("Address already in use", ignoreCase = true) ||
                    errMsg.contains("EADDRINUSE", ignoreCase = true)
                ) {
                    "Port ${project.port} is already in use. Change the project port in Projects."
                } else {
                    errMsg
                }
                HostSession.hostError = friendly
                HostSession.addLog("ERROR", "Failed starting ${project.name}: $friendly")
                showMessage(friendly)
            } else {
                val boundPort = result.substringAfterLast(':').toIntOrNull() ?: project.port
                HostSession.activeHosts[project.id] = RunningHost(
                    projectId = project.id,
                    url = result,
                    port = boundPort,
                    allowLan = allowLan
                )
                HostSession.hostError = null
                val modeLabel = if (allowLan) "LAN" else "private"
                HostSession.addLog("INFO", "Started ${project.name} on :$boundPort ($modeLabel)")
                showMessage("${project.name} live on :$boundPort")
            }
            HostSession.isBusy = false
        }
    }

    fun stopProject(project: ProjectItem) {
        val running = HostSession.activeHosts[project.id] ?: return
        if (HostSession.isBusy) return
        HostSession.isBusy = true
        HostSession.hostError = null
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (NativeBridge.isLoaded) {
                        if (project.runtimeKind == "rust_api") {
                            NativeBridge.stopRustServiceOnPort(running.port)
                        } else {
                            NativeBridge.stopStaticHostOnPort(running.port)
                        }
                    }
                }
            }
            HostSession.activeHosts.remove(project.id)
            HostSession.addLog("INFO", "Stopped ${project.name} on :${running.port}")
            HostSession.isBusy = false
        }
    }

    fun stopAllServers() {
        if (HostSession.isBusy || HostSession.activeHosts.isEmpty()) return
        HostSession.isBusy = true
        HostSession.hostError = null
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (NativeBridge.isLoaded) {
                        NativeBridge.stopStaticHost()
                        NativeBridge.stopRustService()
                    }
                }
            }
            val count = HostSession.activeHosts.size
            HostSession.activeHosts.clear()
            HostSession.addLog("INFO", "Stopped all $count running server(s)")
            HostSession.isBusy = false
        }
    }

    fun startRustService(port: Int) {
        if (HostSession.isBusy) return
        HostSession.isBusy = true
        val allowLan = HostSession.lanAccess
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (!NativeBridge.isLoaded) error("Rust native engine library is not loaded.")
                    val dbName = "redus_rust_sandbox.db"
                    if (dbName !in SqliteManager.listDatabases(context)) {
                        SqliteManager.createDatabase(context, dbName.removeSuffix(".db"))
                    }
                    NativeBridge.startRustService(
                        SqliteManager.databasePath(context, dbName),
                        port,
                        allowLan
                    )
                }.getOrElse { err ->
                    "ERROR: ${err.message ?: "Could not start Rust service"}"
                }
            }
            if (result.startsWith("ERROR:")) {
                val msg = result.removePrefix("ERROR:").trim()
                HostSession.addLog("ERROR", "Rust API failed: $msg")
                showMessage(msg)
            } else {
                HostSession.rustServiceUrl = result
                HostSession.rustServicePort = result.substringAfterLast(':').toIntOrNull() ?: port
                HostSession.addLog("INFO", "Started Rust API service on :${HostSession.rustServicePort}")
                showMessage("Rust API live on :${HostSession.rustServicePort}")
            }
            HostSession.isBusy = false
        }
    }

    fun stopRustService() {
        if (HostSession.isBusy) return
        HostSession.isBusy = true
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    if (NativeBridge.isLoaded) NativeBridge.stopRustServiceOnPort(HostSession.rustServicePort)
                }
            }
            HostSession.rustServiceUrl = null
            HostSession.addLog("INFO", "Stopped Rust API service")
            HostSession.isBusy = false
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    importDocumentTree(context, treeUri)
                }
            }
            imported.onSuccess { project ->
                HostSession.projects.add(project)
                HostSession.persistProjects(context)
                HostSession.addLog("INFO", "Imported \"${project.name}\" on port ${project.port}")
                showMessage("Imported ${project.name}")
            }.onFailure { err ->
                val msg = err.message ?: "Folder import failed."
                HostSession.hostError = msg
                HostSession.addLog("ERROR", msg)
                showMessage(msg)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = CanvasBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Box {
                HorizontalDivider(color = BorderColor)
                NavigationBar(
                    containerColor = CardBg,
                    tonalElevation = 0.dp
                ) {
                    RedusTab.entries.forEach { tab ->
                        val selected = HostSession.selectedTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { HostSession.selectedTab = tab },
                            icon = {
                                val tint = if (selected) AccentDark else Muted
                                when (tab) {
                                    RedusTab.OVERVIEW -> HomeIcon(tint, Modifier.size(21.dp))
                                    RedusTab.PROJECTS -> FolderIcon(tint, Modifier.size(21.dp))
                                    RedusTab.RUNTIMES -> CpuIcon(tint, Modifier.size(21.dp))
                                    RedusTab.DATABASES -> DatabaseIcon(tint, Modifier.size(21.dp))
                                }
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = AccentSoft,
                                selectedIconColor = AccentDark,
                                selectedTextColor = AccentDark,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val screenPadding = PaddingValues(
            start = 16.dp + innerPadding.calculateLeftPadding(layoutDirection),
            end = 16.dp + innerPadding.calculateRightPadding(layoutDirection),
            top = 12.dp + innerPadding.calculateTopPadding(),
            bottom = 20.dp + innerPadding.calculateBottomPadding()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding)
        ) {
            AnimatedContent(
                targetState = HostSession.selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
                },
                label = "tabTransition"
            ) { tab ->
                when (tab) {
                    RedusTab.OVERVIEW -> DashboardScreen(
                        contentPadding = screenPadding,
                        copiedUrl = copiedUrl,
                        onStartProject = ::startProject,
                        onStopProject = ::stopProject,
                        onStopAll = ::stopAllServers,
                        onOpenUrl = ::openUrl,
                        onCopyUrl = ::copyUrl,
                        onNavigate = { HostSession.selectedTab = it }
                    )

                    RedusTab.PROJECTS -> ProjectsScreen(
                        contentPadding = screenPadding,
                        copiedUrl = copiedUrl,
                        onStartProject = ::startProject,
                        onStopProject = ::stopProject,
                        onStopAll = ::stopAllServers,
                        onOpenUrl = ::openUrl,
                        onCopyUrl = ::copyUrl,
                        onToggleLan = { enabled ->
                            if (!HostSession.isBusy) {
                                HostSession.lanAccess = enabled
                                HostSession.persistSettings(context)
                                HostSession.addLog(
                                    "INFO",
                                    if (enabled) "LAN sharing enabled for next start" else "Private mode enabled for next start"
                                )
                            }
                        },
                        onUpdatePort = { project, newPort ->
                            HostSession.updateProjectPort(context, project.id, newPort)
                            showMessage("${project.name} port set to $newPort")
                        },
                        onRenameProject = { project, newName ->
                            runCatching { HostSession.renameProject(context, project.id, newName) }
                                .onSuccess { showMessage("Renamed project to $newName") }
                                .onFailure { showMessage(it.message ?: "Could not rename project.") }
                        },
                        onCreateProject = { name, port ->
                            val created = HostSession.createStarterProject(context, name, port)
                            showMessage("Created ${created.name} (:$port)")
                        },
                        onCreateRustProject = { name, port ->
                            val created = HostSession.createRustProject(context, name, port)
                            showMessage("Created Rust API ${created.name} (:$port)")
                        },
                        onImportFolder = { folderPicker.launch(null) },
                        onCloneRepo = { url, branch, port ->
                            if (HostSession.isBusy) return@ProjectsScreen
                            HostSession.isBusy = true
                            HostSession.hostError = null
                            showMessage("Cloning repository…")
                            scope.launch {
                                val cloned = withContext(Dispatchers.IO) {
                                    runCatching {
                                        GitCloner.cloneRepository(context, url, branch, port)
                                    }
                                }
                                cloned.onSuccess { project ->
                                    HostSession.projects.add(project)
                                    HostSession.persistProjects(context)
                                    HostSession.addLog("INFO", "Cloned & stripped \"${project.name}\" -> auto-hosting on :${project.port}")
                                    HostSession.isBusy = false
                                    startProject(project)
                                }.onFailure { err ->
                                    val msg = err.message ?: "Repository clone failed."
                                    HostSession.hostError = msg
                                    HostSession.addLog("ERROR", "Clone failed: $msg")
                                    showMessage(msg)
                                    HostSession.isBusy = false
                                }
                            }
                        },
                        onDeleteProject = { project ->
                            HostSession.deleteProject(context, project)
                            showMessage("Deleted ${project.name}")
                        }
                    )

                    RedusTab.RUNTIMES -> RuntimesScreen(
                        contentPadding = screenPadding,
                        copiedUrl = copiedUrl,
                        onStartRustService = ::startRustService,
                        onStopRustService = ::stopRustService,
                        onOpenUrl = ::openUrl,
                        onCopyUrl = ::copyUrl
                    )

                    RedusTab.DATABASES -> DatabasesScreen(
                        contentPadding = screenPadding,
                        onMessage = ::showMessage
                    )
                }
            }

            StatusBarScrim(color = CanvasBg)
        }
    }
}

private fun importDocumentTree(context: Context, treeUri: Uri): ProjectItem {
    val resolver = context.contentResolver
    val docId = DocumentsContract.getTreeDocumentId(treeUri)
    val folderName = docId.substringAfterLast('/').substringAfterLast(':').ifBlank { "Imported site" }
    val id = UUID.randomUUID().toString().take(8)
    val targetDir = File(context.filesDir, "projects/$id").apply { mkdirs() }

    fun copyRecursive(parentDocId: String, destDir: File) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val childId = cursor.getString(0)
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2)
                if (name.contains("..")) continue
                val out = File(destDir, name)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    out.mkdirs()
                    copyRecursive(childId, out)
                } else {
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    resolver.openInputStream(fileUri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    copyRecursive(docId, targetDir)
    val staticRoot = listOf("", "dist", "build", "out", "_site", "public")
        .map { suffix -> if (suffix.isBlank()) targetDir else File(targetDir, suffix) }
        .firstOrNull { File(it, "index.html").isFile }
    if (staticRoot == null) {
        targetDir.deleteRecursively()
        error("No index.html found. Import a built static website folder (or a dist/build folder).")
    }
    val nextPort = ((HostSession.projects.maxOfOrNull { it.port } ?: HostSession.defaultPort) + 1)
        .coerceIn(1024, 65535)
    return ProjectItem(
        id = id,
        name = folderName,
        subtitle = if (staticRoot == targetDir) "Imported static website" else "Imported static build · ${staticRoot.name}",
        rootPath = staticRoot.absolutePath,
        port = nextPort,
        isBundled = false
    )
}
