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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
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
    val projects = HostSession.projects.toList()
    val running = HostSession.activeHosts.toMap()
    val engineReady = HostSession.engineVersion != null

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Accent), contentAlignment = Alignment.Center) {
                        Text("R", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("REDUS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                        Text("Hosting workspace", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        label = if (engineReady) "READY" else "OFFLINE",
                        containerColor = if (engineReady) AccentSoft else WarnSoft,
                        borderColor = if (engineReady) AccentBorder else WarnBorder,
                        contentColor = if (engineReady) AccentDark else WarnText,
                        dotColor = if (engineReady) Accent else WarnText
                    )
                }
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, HeroBorder)
                ) {
                    Column(
                        Modifier.background(Brush.linearGradient(listOf(HeroTop, HeroBottom))).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        Text("YOUR DEVICE. YOUR SERVERS.", color = Color(0xFFA5B4FC), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                        Text(
                            if (running.isEmpty()) "Everything starts here." else running.size.toString() + " projects running.",
                            color = Color.White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold
                        )
                        Text("Host static websites and Rust API projects directly from this device.", color = Color(0xFFCBD5E1), fontSize = 13.sp, lineHeight = 19.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricTile(projects.size.toString(), "PROJECTS", false, Modifier.weight(1f))
                            MetricTile(running.size.toString(), "RUNNING", running.isNotEmpty(), Modifier.weight(1f))
                        }
                        Button(
                            onClick = { onNavigate(RedusTab.PROJECTS) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = HeroTop)
                        ) {
                            PlusIcon(AccentDark, Modifier.size(15.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Manage projects", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Running projects", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (running.isNotEmpty()) TextButton(onClick = onStopAll) { Text("Stop all", color = DangerText) }
                }
                Spacer(Modifier.height(8.dp))
                if (running.isEmpty()) {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(SubtleBg), contentAlignment = Alignment.Center) {
                                PlayIcon(Muted, Modifier.size(15.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Nothing is running yet", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("Start a project to see its URL and controls here.", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        running.forEach { entry ->
                            val project = projects.firstOrNull { it.id == entry.key } ?: return@forEach
                            val host = entry.value
                            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = CardBg, border = BorderStroke(1.dp, LiveBorder)) {
                                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(AccentSoft), contentAlignment = Alignment.Center) {
                                            CodeIcon(Accent, Modifier.size(19.dp))
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text(project.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text((if (project.runtimeKind == "rust_api") "Rust API" else "Static site") + " · Port " + host.port, color = Muted, fontSize = 11.sp)
                                        }
                                        StatusPill("LIVE", LiveSoft, LiveBorder, AccentDark, LiveDot)
                                    }
                                    UrlActionRow(if (project.runtimeKind == "rust_api") "API BASE URL" else "LOCAL URL", host.url, copiedUrl == host.url, { onCopyUrl(host.url) }, { onOpenUrl(host.url) })
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onOpenUrl(host.url) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                                            Text(if (project.runtimeKind == "rust_api") "Open API" else "Open site")
                                        }
                                        Button(onClick = { onStopProject(project) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = DangerSoft, contentColor = DangerText)) {
                                            Text("Stop")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Your projects", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { onNavigate(RedusTab.PROJECTS) }) { Text("View all") }
                }
                Spacer(Modifier.height(8.dp))
                if (projects.isEmpty()) {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Start with a project", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Import a website folder or create a Rust API project.", color = Muted, fontSize = 13.sp)
                            Button(onClick = { onNavigate(RedusTab.PROJECTS) }, shape = RoundedCornerShape(12.dp)) { Text("Add your first project") }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.take(4).forEach { project ->
                            val isRunning = running.containsKey(project.id)
                            Surface(Modifier.fillMaxWidth().clickable { onNavigate(RedusTab.PROJECTS) }, shape = RoundedCornerShape(16.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(SubtleBg), contentAlignment = Alignment.Center) {
                                        if (project.runtimeKind == "rust_api") DatabaseIcon(Muted, Modifier.size(18.dp)) else CodeIcon(Muted, Modifier.size(18.dp))
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(project.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text((if (project.runtimeKind == "rust_api") "Rust API" else "Static website") + " · :" + project.port, color = Muted, fontSize = 11.sp)
                                    }
                                    Text(if (isRunning) "LIVE" else "READY", color = if (isRunning) AccentDark else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            HostSession.hostError?.let { error ->
                item {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = DangerSoft, border = BorderStroke(1.dp, DangerBorder)) {
                        Text(error, Modifier.padding(13.dp), color = DangerText, fontSize = 12.sp)
                    }
                }
            }
            item {
                Text("RECENT ACTIVITY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        val recent = HostSession.logs.take(5)
                        if (recent.isEmpty()) Text("No activity yet.", Modifier.padding(vertical = 12.dp), color = Muted, fontSize = 12.sp)
                        else recent.forEach { LogRow(it) }
                    }
                }
            }
        }
    }
}
