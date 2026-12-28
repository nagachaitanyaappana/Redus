package com.redus.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    var search by remember { mutableStateOf("") }
    var createType by remember { mutableStateOf<String?>(null) }
    var selectedProject by remember { mutableStateOf<ProjectItem?>(null) }
    var action by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8080") }
    var repoUrl by remember { mutableStateOf("") }
    var repoBranch by remember { mutableStateOf("main") }
    val projects = HostSession.projects.filter { it.name.contains(search, ignoreCase = true) }
    val active = HostSession.activeHosts

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Projects", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("Create, organize and control everything hosted on this device.", color = Muted, fontSize = 13.sp)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ProjectAction("New website", "HTML · CSS · JS", Modifier.weight(1f)) { createType = "static"; name = ""; port = "8080" }
                    ProjectAction("New Rust API", "Rust · SQLite", Modifier.weight(1f)) { createType = "rust"; name = ""; port = "8081" }
                }
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedButton(onClick = onImportFolder, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)) { Text("Import folder") }
                    OutlinedButton(onClick = { createType = "clone"; repoUrl = ""; repoBranch = "main"; port = "8082" }, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)) { Text("Clone Git repo") }
                }
            }
            item {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Local network access", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Allow other devices on your Wi-Fi to connect when servers start.", color = Muted, fontSize = 11.sp)
                        }
                        Switch(checked = HostSession.lanAccess, onCheckedChange = onToggleLan)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("All projects", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(projects.size.toString() + " total", color = Muted, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    singleLine = true,
                    placeholder = { Text("Search projects") },
                    shape = RoundedCornerShape(14.dp)
                )
            }
            if (projects.isEmpty()) {
                item {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(52.dp).background(AccentSoft, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                                FolderIcon(Accent, Modifier.size(24.dp))
                            }
                            Text(if (search.isBlank()) "No projects yet" else "No matching projects", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(if (search.isBlank()) "Create a starter website, import a folder or set up a Rust API." else "Try another project name.", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                items(projects, key = { it.id }) { project ->
                    val host = active[project.id]
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = CardBg, border = BorderStroke(1.dp, if (host != null) LiveBorder else BorderColor)) {
                        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                                Box(Modifier.size(42.dp).background(if (project.runtimeKind == "rust_api") Color(0xFFF3E8FF) else AccentSoft, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                                    if (project.runtimeKind == "rust_api") DatabaseIcon(Color(0xFF7C3AED), Modifier.size(20.dp)) else CodeIcon(Accent, Modifier.size(20.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(project.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text((if (project.runtimeKind == "rust_api") "Rust API" else "Static website") + "  ·  Port " + project.port, color = Muted, fontSize = 11.sp)
                                }
                                StatusPill(if (host != null) "LIVE" else "STOPPED", if (host != null) LiveSoft else SubtleBg, if (host != null) LiveBorder else BorderColor, if (host != null) AccentDark else Muted, if (host != null) LiveDot else null)
                            }
                            if (project.runtimeKind == "rust_api") {
                                Text("Database: " + (project.databaseName ?: "Not attached"), color = SecondaryInk, fontSize = 11.sp)
                            } else {
                                Text(project.rootPath, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (host != null) {
                                UrlActionRow(if (project.runtimeKind == "rust_api") "API BASE URL" else "LOCAL URL", host.url, copiedUrl == host.url, { onCopyUrl(host.url) }, { onOpenUrl(host.url) })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (host == null) {
                                    Button(onClick = { onStartProject(project) }, enabled = HostSession.engineVersion != null && !HostSession.isBusy, modifier = Modifier.weight(1f).height(43.dp), shape = RoundedCornerShape(12.dp)) {
                                        PlayIcon(Color.White, Modifier.size(12.dp)); Spacer(Modifier.width(7.dp)); Text("Start")
                                    }
                                } else {
                                    Button(onClick = { onOpenUrl(host.url) }, modifier = Modifier.weight(1f).height(43.dp), shape = RoundedCornerShape(12.dp)) { Text(if (project.runtimeKind == "rust_api") "Open API" else "Open site") }
                                    OutlinedButton(onClick = { onStopProject(project) }, enabled = !HostSession.isBusy, modifier = Modifier.weight(1f).height(43.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerText)) { Text("Stop server") }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { selectedProject = project; action = "rename"; name = project.name }) { Text("Rename") }
                                TextButton(onClick = { selectedProject = project; action = "port"; port = project.port.toString() }) { Text("Port") }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { selectedProject = project; action = "delete" }) { Text("Delete", color = DangerText) }
                            }
                        }
                    }
                }
            }
            if (HostSession.hostError != null) {
                item { Surface(Modifier.fillMaxWidth(), color = DangerSoft, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, DangerBorder)) { Text(HostSession.hostError!!, Modifier.padding(12.dp), color = DangerText, fontSize = 12.sp) } }
            }
        }
    }

    if (createType != null) {
        val type = createType!!
        AlertDialog(
            onDismissRequest = { createType = null },
            title = { Text(when (type) { "rust" -> "Create Rust API"; "clone" -> "Clone repository"; else -> "Create website" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (type == "clone") {
                        OutlinedTextField(repoUrl, { repoUrl = it }, label = { Text("Git repository URL") }, singleLine = true)
                        OutlinedTextField(repoBranch, { repoBranch = it }, label = { Text("Branch") }, singleLine = true)
                    } else {
                        OutlinedTextField(name, { name = it }, label = { Text("Project name") }, singleLine = true)
                    }
                    OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port (1024–65535)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = port.toIntOrNull()
                    if (parsed != null && parsed in 1024..65535) {
                        when (type) {
                            "rust" -> onCreateRustProject(name.ifBlank { "Rust API" }, parsed)
                            "clone" -> onCloneRepo(repoUrl, repoBranch.ifBlank { "main" }, parsed)
                            else -> onCreateProject(name.ifBlank { "Website" }, parsed)
                        }
                        createType = null
                    }
                }) { Text(if (type == "clone") "Clone" else "Create") }
            },
            dismissButton = { TextButton(onClick = { createType = null }) { Text("Cancel") } }
        )
    }

    val target = selectedProject
    if (target != null && action != null) {
        when (action) {
            "rename" -> AlertDialog(
                onDismissRequest = { selectedProject = null; action = null },
                title = { Text("Rename project") },
                text = { OutlinedTextField(name, { name = it }, label = { Text("Project name") }, singleLine = true) },
                confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onRenameProject(target, name.trim()); selectedProject = null; action = null }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { selectedProject = null; action = null }) { Text("Cancel") } }
            )
            "port" -> AlertDialog(
                onDismissRequest = { selectedProject = null; action = null },
                title = { Text("Change project port") },
                text = { OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) }, label = { Text("Port") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true) },
                confirmButton = { TextButton(onClick = { port.toIntOrNull()?.takeIf { it in 1024..65535 }?.let { onUpdatePort(target, it) }; selectedProject = null; action = null }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { selectedProject = null; action = null }) { Text("Cancel") } }
            )
            "delete" -> AlertDialog(
                onDismissRequest = { selectedProject = null; action = null },
                title = { Text("Delete " + target.name + "?") },
                text = { Text("The project entry will be removed. Its associated database is retained.") },
                confirmButton = { TextButton(onClick = { onDeleteProject(target); selectedProject = null; action = null }) { Text("Delete", color = DangerText) } },
                dismissButton = { TextButton(onClick = { selectedProject = null; action = null }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
private fun ProjectAction(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(16.dp), color = AccentSoft, border = BorderStroke(1.dp, AccentBorder)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = AccentDark, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = SecondaryInk, fontSize = 11.sp)
        }
    }
}
