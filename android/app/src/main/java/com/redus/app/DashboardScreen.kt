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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun DashboardScreen(
    contentPadding: PaddingValues,
    copiedUrl: String?,
    onStartProject: (ProjectItem) -> Unit,
    onStopProject: (ProjectItem) -> Unit,
    onStopAll: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onNavigate: (RedusTab) -> Unit
) {
    val activeHosts = HostSession.activeHosts
    val rustApiLive = HostSession.rustServiceUrl != null
    val totalLive = activeHosts.size + if (rustApiLive) 1 else 0
    val isLive = totalLive > 0
    val lanAddresses = if (activeHosts.values.any { it.allowLan }) localIpv4Addresses() else emptyList()
    var viewingFilesProject by remember { mutableStateOf<ProjectItem?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { DashboardHeader(isLive = isLive, activeCount = totalLive) }

            item {
                OverviewHeroCard(
                    activeCount = totalLive,
                    engineVersion = HostSession.engineVersion,
                    projectCount = HostSession.projects.size
                )
            }

            if (rustApiLive) {
                item {
                    val apiUrl = HostSession.rustServiceUrl!!
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, LiveBorder),
                        color = CardBg
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Rust backend API", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink)
                                    Text("Embedded service · Port ${HostSession.rustServicePort}", fontSize = 11.sp, color = Muted)
                                }
                                StatusPill("API LIVE", LiveSoft, LiveBorder, LiveGreen, dotColor = LiveDot)
                            }
                            UrlActionRow(
                                label = "HEALTH ENDPOINT",
                                url = "$apiUrl/api/health",
                                isCopied = copiedUrl == "$apiUrl/api/health",
                                onCopy = { onCopyUrl("$apiUrl/api/health") },
                                onOpen = { onOpenUrl("$apiUrl/api/health") }
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeHosts.isNotEmpty()) "Running projects (${activeHosts.size})" else "Quick start",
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
                Spacer(Modifier.height(8.dp))

                if (activeHosts.isEmpty()) {
                    val primary = HostSession.projects.firstOrNull()
                    if (primary != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, BorderColor),
                            color = CardBg
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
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
                                            .background(AccentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CodeIcon(color = Accent, modifier = Modifier.size(21.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(primary.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
                                        Text("${primary.subtitle} · Port ${primary.port}", color = Muted, fontSize = 12.sp)
                                    }
                                    StatusPill("READY", AccentSoft, AccentBorder, AccentDark)
                                }
                                Button(
                                    onClick = { onStartProject(primary) },
                                    enabled = HostSession.engineVersion != null && !HostSession.isBusy,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                                ) {
                                    if (HostSession.isBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Starting…", fontWeight = FontWeight.SemiBold)
                                    } else {
                                        PlayIcon(color = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Start on port ${primary.port}", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeHosts.entries.forEach { (projectId, host) ->
                            val project = HostSession.projects.firstOrNull { it.id == projectId } ?: return@forEach
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, LiveBorder),
                                color = CardBg
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(LiveSoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CodeIcon(color = LiveGreen, modifier = Modifier.size(18.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(project.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                if (host.allowLan) "LAN · Port ${host.port}" else "Private · Port ${host.port}",
                                                fontSize = 11.sp,
                                                color = Muted
                                            )
                                        }
                                        StatusPill("LIVE", LiveSoft, LiveBorder, LiveGreen, dotColor = LiveDot)
                                    }
                                    UrlActionRow(
                                        label = if (project.runtimeKind == "rust_api") "API BASE URL" else "LOCAL ADDRESS",
                                        url = host.url,
                                        isCopied = copiedUrl == host.url,
                                        onCopy = { onCopyUrl(host.url) },
                                        onOpen = { onOpenUrl(host.url) }
                                    )
                                    if (host.allowLan && lanAddresses.isNotEmpty()) {
                                        val lanUrl = "http://${lanAddresses.first()}:${host.port}"
                                        UrlActionRow(
                                            label = "LAN ADDRESS",
                                            url = lanUrl,
                                            isCopied = copiedUrl == lanUrl,
                                            onCopy = { onCopyUrl(lanUrl) },
                                            onOpen = { onOpenUrl(lanUrl) }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onOpenUrl(host.url) },
                                            modifier = Modifier.weight(1f).height(42.dp),
                                            shape = RoundedCornerShape(11.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                                        ) {
                                            OpenIcon(color = Color.White, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (project.runtimeKind == "rust_api") "Open API" else "Open site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { viewingFilesProject = project },
                                            modifier = Modifier.height(42.dp),
                                            shape = RoundedCornerShape(11.dp),
                                            border = BorderStroke(1.dp, BorderColor),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = SubtleBg,
                                                contentColor = SecondaryInk
                                            )
                                        ) {
                                            Text("Files", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onStopProject(project) },
                                            enabled = !HostSession.isBusy,
                                            modifier = Modifier.height(42.dp),
                                            shape = RoundedCornerShape(11.dp),
                                            border = BorderStroke(1.dp, DangerBorder),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = DangerSoft,
                                                contentColor = DangerText
                                            )
                                        ) {
                                            StopIcon(color = DangerText, modifier = Modifier.size(11.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("Stop", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HostSession.hostError?.let { error ->
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = DangerSoft,
                        border = BorderStroke(1.dp, DangerBorder)
                    ) {
                        Text(error, modifier = Modifier.padding(12.dp), color = DangerText, fontSize = 12.sp)
                    }
                }
            }

            item {
                SectionHeading(title = "Workspace tools")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShortcutTile(
                        title = "Projects",
                        subtitle = "${HostSession.projects.size} sites",
                        modifier = Modifier.weight(1f),
                        icon = { FolderIcon(color = Accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onNavigate(RedusTab.PROJECTS) }
                    )
                    ShortcutTile(
                        title = "Databases",
                        subtitle = "Optional SQLite",
                        modifier = Modifier.weight(1f),
                        icon = { DatabaseIcon(color = Accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onNavigate(RedusTab.DATABASES) }
                    )
                    ShortcutTile(
                        title = "Runtimes",
                        subtitle = "Device probe",
                        modifier = Modifier.weight(1f),
                        icon = { CpuIcon(color = Accent, modifier = Modifier.size(20.dp)) },
                        onClick = { onNavigate(RedusTab.RUNTIMES) }
                    )
                }
            }

            item {
                SectionHeading(title = "Recent activity", trailing = "${HostSession.logs.size} events")
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    color = CardBg
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        val previewLogs = HostSession.logs.take(4)
                        if (previewLogs.isEmpty()) {
                            Text("No activity yet.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                        } else {
                            previewLogs.forEachIndexed { index, entry ->
                                if (index > 0) HorizontalDivider(color = BorderColor.copy(alpha = 0.6f))
                                LogRow(entry)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "REDUS 0.1.0  ·  Multi-host Static, SPA & Rust API",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    color = Muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    viewingFilesProject?.let { project ->
        ProjectFilesDialog(
            project = project,
            onDismiss = { viewingFilesProject = null }
        )
    }
}

@Composable
private fun DashboardHeader(isLive: Boolean, activeCount: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(Accent, AccentDark))),
                contentAlignment = Alignment.Center
            ) {
                Text("R", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("REDUS", fontSize = 11.sp, letterSpacing = 2.2.sp, fontWeight = FontWeight.ExtraBold, color = Accent, maxLines = 1)
                Text("Developer workspace", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            StatusPill(
                label = if (isLive) "$activeCount LIVE" else "IDLE",
                containerColor = if (isLive) LiveSoft else SubtleBg,
                borderColor = if (isLive) LiveBorder else BorderColor,
                contentColor = if (isLive) LiveGreen else Muted,
                dotColor = if (isLive) LiveDot else Color(0xFF94A3B8)
            )
        }
        Text("Run multiple DB-less web apps concurrently on fixed ports.", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun OverviewHeroCard(activeCount: Int, engineVersion: String?, projectCount: Int) {
    val isLive = activeCount > 0
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, HeroBorder),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(HeroTop, HeroBottom)))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HOSTING OVERVIEW", color = Color(0xFF93C5FD), fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                StatusPill(
                    label = if (engineVersion != null) "ENGINE OK" else "OFFLINE",
                    containerColor = if (engineVersion != null) Color(0xFF0B2E26) else Color(0xFF3A280A),
                    borderColor = if (engineVersion != null) Color(0xFF145340) else Color(0xFF6B4712),
                    contentColor = if (engineVersion != null) Color(0xFF6EE7B7) else Color(0xFFFCD34D),
                    dotColor = if (engineVersion != null) LiveDot else Color(0xFFF59E0B)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (isLive) "$activeCount server(s) running" else "Workspace is ready",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = engineVersion ?: "Rust native engine not loaded",
                    color = Color(0xFF94A3B8),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(projectCount.toString().padStart(2, '0'), "PROJECTS", highlighted = false, modifier = Modifier.weight(1f))
                MetricTile(activeCount.toString().padStart(2, '0'), "ACTIVE HOSTS", highlighted = isLive, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = CardBg,
        border = BorderStroke(1.dp, BorderColor)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(AccentSoft),
                contentAlignment = Alignment.Center
            ) { icon() }
            Column {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Ink, maxLines = 1)
                Text(subtitle, fontSize = 11.sp, color = Muted, maxLines = 1)
            }
        }
    }
}

@Composable
fun LogRow(entry: LogEntry) {
    val dotColor = when (entry.level) {
        "ERROR" -> DangerText
        "WARN" -> WarnText
        else -> LiveDot
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        Text(entry.timestamp, color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
        Text(entry.message, color = SecondaryInk, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
