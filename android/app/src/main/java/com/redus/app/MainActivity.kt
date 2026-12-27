package com.redus.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import java.net.Inet4Address
import java.net.NetworkInterface
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF101828)
private val Muted = Color(0xFF667085)
private val Accent = Color(0xFF315EFB)
private val Canvas = Color(0xFFF5F7FB)
private val Border = Color(0xFFE5EAF2)

object NativeBridge {
    init { System.loadLibrary("redus_core") }
    external fun engineVersion(): String
    external fun startStaticHost(root: String, port: Int, allowLan: Boolean): String
    external fun stopStaticHost()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val demoRoot = File(filesDir, "redus-demo")
        copyAssetFolder("demo", demoRoot)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Accent,
                onPrimary = Color.White,
                background = Canvas,
                surface = Color.White,
                onSurface = Ink,
                onSurfaceVariant = Muted
            )) {
                RedusDashboard(demoRoot.absolutePath)
            }
        }
    }

    private fun copyAssetFolder(assetPath: String, destination: File) {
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
            children.forEach { child -> copyAssetFolder("$assetPath/$child", File(destination, child)) }
        }
    }
}

@Composable
private fun RedusDashboard(demoRoot: String) {
    val context = LocalContext.current
    val engineVersion = runCatching { NativeBridge.engineVersion() }.getOrNull()
    var hostedUrl by remember { mutableStateOf<String?>(null) }
    var hostError by remember { mutableStateOf<String?>(null) }
    var lanAccess by remember { mutableStateOf(false) }
    val lanAddresses = remember(hostedUrl, lanAccess) {
        if (hostedUrl != null && lanAccess) localIpv4Addresses() else emptyList()
    }

    Surface(Modifier.fillMaxSize(), color = Canvas) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Accent, modifier = Modifier.width(46.dp).height(46.dp)) {
                        BoxMark()
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("REDUS", fontSize = 13.sp, letterSpacing = 2.5.sp, fontWeight = FontWeight.ExtraBold, color = Accent)
                        Text("Developer workspace", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(shape = CircleShape, color = if (hostedUrl == null) Color(0xFFECEFF4) else Color(0xFFE5F7EF)) {
                        Text(if (hostedUrl == null) "IDLE" else "LIVE", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = if (hostedUrl == null) Muted else Color(0xFF168653))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Build, run and share projects from your phone.", color = Muted, fontSize = 14.sp)
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF17243B))
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("HOSTING OVERVIEW", color = Color(0xFF9EB7E8), fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.Bold)
                        Text(if (hostedUrl == null) "Your workspace is ready" else "Your website is running",
                            color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(engineVersion ?: "Rust native engine not loaded", color = Color(0xFFBCC9DD), fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricPill("01", "DEMO PROJECT")
                            MetricPill(if (hostedUrl == null) "00" else "01", "ACTIVE HOST")
                        }
                    }
                }
            }

            item {
                SectionHeading("Your projects", "1 project")
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Color(0xFFEAF0FF), shape = RoundedCornerShape(12.dp)) {
                                Text("</>", modifier = Modifier.padding(12.dp), color = Accent, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Demo website", fontWeight = FontWeight.Bold, color = Ink, fontSize = 16.sp)
                                Text("Static site · HTML, CSS, JavaScript", color = Muted, fontSize = 12.sp)
                            }
                            Surface(color = Color(0xFFEAF7F0), shape = RoundedCornerShape(20.dp)) {
                                Text("READY", modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    color = Color(0xFF168653), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Bundled sample project used to verify the Rust HTTP server.", color = Muted, fontSize = 13.sp)
                        if (hostedUrl == null) {
                            Button(
                                onClick = {
                                    val result = runCatching { NativeBridge.startStaticHost(demoRoot, 0, lanAccess) }
                                        .getOrElse { "ERROR: " + (it.message ?: "native engine unavailable") }
                                    if (result.startsWith("ERROR:")) hostError = result.removePrefix("ERROR:").trim()
                                    else { hostedUrl = result; hostError = null }
                                },
                                enabled = engineVersion != null,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Start website") }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hostedUrl))) },
                                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)
                                ) { Text("Open preview") }
                                OutlinedButton(
                                    onClick = {
                                        runCatching { NativeBridge.stopStaticHost() }
                                        hostedUrl = null
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) { Text("Stop") }
                            }
                        }
                        hostError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Network access", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text("Choose who can open this website.", color = Muted, fontSize = 13.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Share on local network", fontWeight = FontWeight.SemiBold, color = Ink)
                                Text("Allow devices on the same Wi-Fi to connect", color = Muted, fontSize = 11.sp)
                            }
                            Switch(checked = lanAccess, onCheckedChange = { if (hostedUrl == null) lanAccess = it }, enabled = hostedUrl == null)
                        }
                        if (hostedUrl == null) {
                            Text(if (lanAccess) "LAN mode will be used the next time you start the website." else "Private mode: only this phone can connect.",
                                color = Muted, fontSize = 12.sp)
                        } else if (lanAccess) {
                            Text("Open from another device on the same network:", color = Muted, fontSize = 12.sp)
                            if (lanAddresses.isEmpty()) {
                                Text("No Wi-Fi/LAN IPv4 address found. Check that both devices are on the same network.", color = Color(0xFFB54708), fontSize = 12.sp)
                            } else {
                                lanAddresses.forEach { address ->
                                    AddressLine("http://$address:${hostedUrl.substringAfterLast(':')}")
                                }
                            }
                            Text("Anyone on this local network can view this site while sharing is enabled. Stop the host to revoke access.",
                                color = Color(0xFFB54708), fontSize = 11.sp)
                        } else {
                            AddressLine(hostedUrl ?: "")
                            Text("This host is private to the phone.", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                SectionHeading("Runtime support", "Roadmap")
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        RuntimeRow("Static websites", "IMPLEMENTED", true)
                        RuntimeRow("Rust services", "PLANNED", false)
                        RuntimeRow("Node.js and Python", "PLANNED", false)
                        RuntimeRow("SQL databases", "PLANNED", false)
                    }
                }
            }
            item {
                Text("REDUS 0.1.0  ·  Android + Rust", modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun BoxMark() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("R", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp)
    }
}

@Composable
private fun MetricPill(value: String, label: String) {
    Surface(color = Color(0xFF263650), shape = RoundedCornerShape(10.dp)) {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.width(7.dp))
            Text(label, color = Color(0xFFB9C8DD), fontSize = 9.sp, letterSpacing = 0.7.sp)
        }
    }
}

@Composable
private fun SectionHeading(title: String, trailing: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(trailing, fontSize = 11.sp, color = Muted)
    }
}

@Composable
private fun AddressLine(address: String) {
    Surface(color = Color(0xFFF1F4FA), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text(address, modifier = Modifier.padding(12.dp), color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RuntimeRow(name: String, state: String, ready: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = Ink, fontWeight = FontWeight.Medium, fontSize = 13.sp)
        Text(state, color = if (ready) Color(0xFF168653) else Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

private fun localIpv4Addresses(): List<String> {
    return try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { network -> network.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            .map { it.hostAddress ?: "" }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    } catch (_: Exception) {
        emptyList()
    }
}
