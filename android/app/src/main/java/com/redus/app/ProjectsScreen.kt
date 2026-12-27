package com.redus.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ProjectsScreen(
    contentPadding: PaddingValues,
    copiedUrl: String?,
    onStartProject: (ProjectItem) -> Unit,
    onStopProject: (ProjectItem) -> Unit,
    onStopAll: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onToggleLan: (Boolean) -> Unit,
    onUpdatePort: (ProjectItem, Int) -> Unit,
    onRenameProject: (ProjectItem, String) -> Unit,
    onCreateProject: (String, Int) -> Unit,
    onCreateRustProject: (String, Int) -> Unit,
    onImportFolder: () -> Unit,
    onCloneRepo: (url: String, branch: String, port: Int) -> Unit,
    onDeleteProject: (ProjectItem) -> Unit
) {
    var editingPortProject by remember { mutableStateOf<ProjectItem?>(null) }
    var renamingProject by remember { mutableStateOf<ProjectItem?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var viewingFilesProject by remember { mutableStateOf<ProjectItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCreateRustDialog by remember { mutableStateOf(false) }
    var showCloneDialog by remember { mutableStateOf(false) }

    val activeHosts = HostSession.activeHosts
    val anyLanLive = activeHosts.values.any { it.allowLan }
    val lanAddresses = remember(activeHosts.size, HostSession.lanAccess) {
        if (anyLanLive) localIpv4Addresses() else emptyList()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Projects", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            "Fixed-port static & SPA web apps.",
                            fontSize = 13.sp,
                            color = Muted
                        )
                    }
                    StatusPill(
                        label = "${activeHosts.size} LIVE",
                        containerColor = if (activeHosts.isNotEmpty()) LiveSoft else SubtleBg,
                        borderColor = if (activeHosts.isNotEmpty()) LiveBorder else BorderColor,
                        contentColor = if (activeHosts.isNotEmpty()) LiveGreen else Muted,
                        dotColor = if (activeHosts.isNotEmpty()) LiveDot else Color(0xFF94A3B8)
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showCloneDialog = true },
                            enabled = !HostSession.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            CodeIcon(color = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clone Git", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CardBg,
                                contentColor = Ink
                            )
                        ) {
                            PlusIcon(color = Ink, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { showCreateRustDialog = true },
                        enabled = !HostSession.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Accent.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = AccentSoft,
                            contentColor = AccentDark
                        )
                    ) {
                        CodeIcon(color = AccentDark, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Rust API project", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = onImportFolder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = CardBg,
                            contentColor = SecondaryInk
                        )
                    ) {
                        FolderIcon(color = SecondaryInk, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import local folder", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }

            item {
                NetworkAccessPanel(
                    lanAccess = HostSession.lanAccess,
                    anyLanLive = anyLanLive,
                    lanAddresses = lanAddresses,
                    isBusy = HostSession.isBusy,
                    copiedUrl = copiedUrl,
                    onToggleLan = onToggleLan,
                    onCopyUrl = onCopyUrl,
                    onOpenUrl = onOpenUrl
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search projects") },
                    placeholder = { Text("Name, type, or database") }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val visibleCount = HostSession.projects.count { project ->
                        searchQuery.isBlank() ||
                            project.name.contains(searchQuery, ignoreCase = true) ||
                            project.subtitle.contains(searchQuery, ignoreCase = true) ||
                            project.databaseName.orEmpty().contains(searchQuery, ignoreCase = true)
                    }
                    Text(
                        text = "All projects ($visibleCount)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )
                    if (activeHosts.size > 1) {
                        TextButton(onClick = onStopAll, enabled = !HostSession.isBusy) {
                            Text("Stop all", color = DangerText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            items(
                HostSession.projects.filter { project ->
                    searchQuery.isBlank() ||
                        project.name.contains(searchQuery, ignoreCase = true) ||
                        project.subtitle.contains(searchQuery, ignoreCase = true) ||
                        project.databaseName.orEmpty().contains(searchQuery, ignoreCase = true)
                },
                key = { it.id }
            ) { project ->
                val runningHost = activeHosts[project.id]
                ProjectCard(
                    project = project,
                    runningHost = runningHost,
                    copiedUrl = copiedUrl,
                    onStart = { onStartProject(project) },
                    onStop = { onStopProject(project) },
                    onOpenUrl = onOpenUrl,
                    onCopyUrl = onCopyUrl,
                    onViewFiles = { viewingFilesProject = project },
                    onEditPort = { editingPortProject = project },
                    onRename = { renamingProject = project },
                    onDelete = { onDeleteProject(project) }
                )
            }

            HostSession.hostError?.let { error ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = DangerSoft,
                        border = BorderStroke(1.dp, DangerBorder)
                    ) {
                        Text(
                            text = error,
                            modifier = Modifier.padding(12.dp),
                            color = DangerText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    editingPortProject?.let { project ->
        EditPortDialog(
            project = project,
            onDismiss = { editingPortProject = null },
            onSave = { newPort ->
                onUpdatePort(project, newPort)
                editingPortProject = null
            }
        )
    }

    renamingProject?.let { project ->
        RenameProjectDialog(
            project = project,
            onDismiss = { renamingProject = null },
            onSave = { name ->
                onRenameProject(project, name)
                renamingProject = null
            }
        )
    }

    if (showCreateDialog) {
        CreateProjectDialog(
            defaultPort = (HostSession.projects.maxOfOrNull { it.port } ?: HostSession.defaultPort) + 1,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, port ->
                onCreateProject(name, port)
                showCreateDialog = false
            }
        )
    }

    if (showCreateRustDialog) {
        CreateProjectDialog(
            defaultPort = (HostSession.projects.maxOfOrNull { it.port } ?: HostSession.defaultPort) + 1,
            title = "New Rust API project",
            onDismiss = { showCreateRustDialog = false },
            onCreate = { name, port ->
                onCreateRustProject(name, port)
                showCreateRustDialog = false
            }
        )
    }

    if (showCloneDialog) {
        CloneRepoDialog(
            defaultPort = (HostSession.projects.maxOfOrNull { it.port } ?: HostSession.defaultPort) + 1,
            onDismiss = { showCloneDialog = false },
            onClone = { url, branch, port ->
                onCloneRepo(url, branch, port)
                showCloneDialog = false
            }
        )
    }

    viewingFilesProject?.let { project ->
        ProjectFilesDialog(
            project = project,
            onDismiss = { viewingFilesProject = null }
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectItem,
    runningHost: RunningHost?,
    copiedUrl: String?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onViewFiles: () -> Unit,
    onEditPort: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val isLive = runningHost != null
    val hostedUrl = runningHost?.url

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isLive) LiveBorder else BorderColor),
        color = CardBg
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isLive) LiveSoft else AccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    CodeIcon(
                        color = if (isLive) LiveGreen else Accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = project.subtitle,
                        fontSize = 12.sp,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    project.databaseName?.let { dbName ->
                        Text("DB · $dbName", fontSize = 10.sp, color = AccentDark, fontWeight = FontWeight.SemiBold)
                    }
                }
                StatusPill(
                    label = if (isLive) "PORT ${runningHost.port}" else "PORT ${project.port}",
                    containerColor = if (isLive) LiveSoft else SubtleBg,
                    borderColor = if (isLive) LiveBorder else BorderColor,
                    contentColor = if (isLive) LiveGreen else SecondaryInk,
                    dotColor = if (isLive) LiveDot else null
                )
            }

            AnimatedVisibility(visible = hostedUrl != null) {
                if (hostedUrl != null) {
                    UrlActionRow(
                        label = when {
                            project.runtimeKind == "rust_api" && runningHost.allowLan -> "RUST API · LAN ENABLED"
                            project.runtimeKind == "rust_api" -> "RUST API BASE URL"
                            runningHost.allowLan -> "LOCAL · LAN ENABLED"
                            else -> "LOCAL ADDRESS"
                        },
                        url = hostedUrl,
                        isCopied = copiedUrl == hostedUrl,
                        onCopy = { onCopyUrl(hostedUrl) },
                        onOpen = { onOpenUrl(hostedUrl) }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLive) {
                        Button(
                            onClick = { onOpenUrl(runningHost.url) },
                            enabled = !HostSession.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            OpenIcon(color = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onStop,
                            enabled = !HostSession.isBusy,
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, DangerBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = DangerSoft,
                                contentColor = DangerText
                            )
                        ) {
                            StopIcon(color = DangerText, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stop", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = onStart,
                            enabled = HostSession.engineVersion != null && !HostSession.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            if (HostSession.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                PlayIcon(color = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onEditPort,
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, BorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Ink)
                        ) {
                            Text("Port", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onViewFiles,
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SubtleBg,
                            contentColor = SecondaryInk
                        )
                    ) {
                        FolderIcon(color = SecondaryInk, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View files", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                    }
                    if (!isLive && !project.isBundled) {
                        OutlinedButton(
                            onClick = onRename,
                            modifier = Modifier.height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBg, contentColor = SecondaryInk)
                        ) { Text("Rename", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = onDelete,
                            modifier = Modifier.height(38.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DangerBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = CardBg,
                                contentColor = DangerText
                            )
                        ) {
                            Text("Delete", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkAccessPanel(
    lanAccess: Boolean,
    anyLanLive: Boolean,
    lanAddresses: List<String>,
    isBusy: Boolean,
    copiedUrl: String?,
    onToggleLan: (Boolean) -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val canToggle = !isBusy

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (anyLanLive) WarnBorder else BorderColor),
        color = CardBg
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Network access", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Ink)
                StatusPill(
                    label = if (lanAccess) "LAN" else "PRIVATE",
                    containerColor = if (lanAccess) WarnSoft else SubtleBg,
                    borderColor = if (lanAccess) WarnBorder else BorderColor,
                    contentColor = if (lanAccess) WarnText else SecondaryInk
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Switch,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (canToggle) onToggleLan(!lanAccess)
                    },
                shape = RoundedCornerShape(12.dp),
                color = SubtleBg,
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Share on local network",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Ink
                        )
                        Text(
                            text = "Applied to each newly started project",
                            fontSize = 11.sp,
                            color = Muted
                        )
                    }
                    Switch(
                        checked = lanAccess,
                        onCheckedChange = { if (canToggle) onToggleLan(it) },
                        enabled = canToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Accent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFCBD5E1),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }

            if (lanAccess) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = WarnSoft,
                    border = BorderStroke(1.dp, WarnBorder)
                ) {
                    Text(
                        "LAN sharing exposes your site and writable Rust API routes to devices on this network. There is no visitor login or HTTPS yet. Use a trusted network only.",
                        modifier = Modifier.padding(11.dp),
                        color = WarnText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            if (anyLanLive && lanAddresses.isNotEmpty()) {
                HostSession.activeHosts.values.filter { it.allowLan }.forEach { host ->
                    val url = "http://${lanAddresses.first()}:${host.port}"
                    UrlActionRow(
                        label = "LAN · PORT ${host.port}",
                        url = url,
                        isCopied = copiedUrl == url,
                        onCopy = { onCopyUrl(url) },
                        onOpen = { onOpenUrl(url) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditPortDialog(
    project: ProjectItem,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var text by remember { mutableStateOf(project.port.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in 1024..65535 &&
        HostSession.projects.none { it.id != project.id && it.port == parsed }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Fixed port", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Set the persistent port for ${project.name}. Range: 1024–65535.",
                    fontSize = 13.sp,
                    color = SecondaryInk
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 5) text = it.filter(Char::isDigit) },
                    label = { Text("Port number") },
                    singleLine = true,
                    isError = !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsed?.let(onSave) },
                enabled = valid
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RenameProjectDialog(
    project: ProjectItem,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember(project.id) { mutableStateOf(project.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Rename project", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Project name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name.trim()) }, enabled = name.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CreateProjectDialog(
    defaultPort: Int,
    title: String = "New static website",
    onDismiss: () -> Unit,
    onCreate: (String, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(defaultPort.coerceIn(1024, 65535).toString()) }
    val parsedPort = portText.toIntOrNull()
    val valid = parsedPort != null && parsedPort in 1024..65535 &&
        HostSession.projects.none { it.port == parsedPort }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project name") },
                    placeholder = { Text("Portfolio site") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { if (it.length <= 5) portText = it.filter(Char::isDigit) },
                    label = { Text("Fixed port (1024–65535)") },
                    singleLine = true,
                    isError = !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedPort?.let { onCreate(name, it) } },
                enabled = valid
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CloneRepoDialog(
    defaultPort: Int,
    onDismiss: () -> Unit,
    onClone: (url: String, branch: String, port: Int) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf(defaultPort.coerceIn(1024, 65535).toString()) }
    val parsedPort = portText.toIntOrNull()
    val validUrl = url.trim().startsWith("https://") || url.trim().startsWith("http://")
    val validPort = parsedPort != null && parsedPort in 1024..65535 &&
        HostSession.projects.none { it.port == parsedPort }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        title = { Text("Clone Git repository", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Downloads a public GitHub/GitLab repo (or direct .zip) into Redus storage.",
                    fontSize = 12.sp,
                    color = SecondaryInk
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Repository URL") },
                    placeholder = { Text("https://github.com/owner/repo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = { Text("Branch (optional)") },
                    placeholder = { Text("main (auto-tries master)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { if (it.length <= 5) portText = it.filter(Char::isDigit) },
                    label = { Text("Fixed port (1024–65535)") },
                    singleLine = true,
                    isError = !validPort,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedPort?.let { onClone(url.trim(), branch.trim(), it) } },
                enabled = validUrl && validPort
            ) { Text("Clone") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
