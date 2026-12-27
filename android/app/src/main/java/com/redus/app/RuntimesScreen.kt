package com.redus.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun RuntimesScreen(
    contentPadding: PaddingValues,
    copiedUrl: String?,
    onStartRustService: (Int) -> Unit,
    onStopRustService: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val device = remember { DeviceProbe.inspect(context) }
    var portInput by remember { mutableStateOf(HostSession.rustServicePort.toString()) }
    val port = portInput.toIntOrNull()
    val validPort = port != null && port in 1024..65535
    val serviceUrl = HostSession.rustServiceUrl
    val engineReady = HostSession.engineVersion != null

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Engine", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("Native hosting engine and device diagnostics.", color = Muted, fontSize = 13.sp)
                }
            }
            item {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(44.dp).background(AccentSoft, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                                CpuIcon(Accent, Modifier.size(22.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("Redus native engine", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(HostSession.engineVersion ?: "Native library unavailable", color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                            StatusPill(if (engineReady) "READY" else "OFFLINE", if (engineReady) LiveSoft else WarnSoft, if (engineReady) LiveBorder else WarnBorder, if (engineReady) AccentDark else WarnText)
                        }
                        Text("Powers static website hosting and the embedded Rust API service.", color = SecondaryInk, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
            item {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("Rust API sandbox", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text("Start a test API backed by a local SQLite database.", color = Muted, fontSize = 12.sp)
                            }
                            StatusPill(if (serviceUrl != null) "LIVE" else "STOPPED", if (serviceUrl != null) LiveSoft else SubtleBg, if (serviceUrl != null) LiveBorder else BorderColor, if (serviceUrl != null) AccentDark else Muted)
                        }
                        if (serviceUrl == null) {
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Port") },
                                supportingText = { Text("Choose an unused port from 1024 to 65535.") },
                                singleLine = true,
                                isError = !validPort,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            Button(
                                onClick = { port?.let(onStartRustService) },
                                enabled = validPort && engineReady && !HostSession.isBusy,
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(13.dp)
                            ) {
                                Text(if (HostSession.isBusy) "Starting…" else "Start sandbox API")
                            }
                        } else {
                            UrlActionRow("API BASE URL", serviceUrl, copiedUrl == serviceUrl, { onCopyUrl(serviceUrl) }, { onOpenUrl(serviceUrl) })
                            UrlActionRow("HEALTH CHECK", serviceUrl + "/api/health", copiedUrl == serviceUrl + "/api/health", { onCopyUrl(serviceUrl + "/api/health") }, { onOpenUrl(serviceUrl + "/api/health") })
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onOpenUrl(serviceUrl + "/api/health") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Test API") }
                                Button(onClick = onStopRustService, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = DangerSoft, contentColor = DangerText)) { Text("Stop service") }
                            }
                        }
                        Text("Routes: /api/health · /api/info · /api/routes · /api/items", color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        Text("This is Redus's embedded Rust API template, not a runner for arbitrary Rust executables.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            }
            item {
                Text("Device diagnostics", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DiagnosticRow("Android", "Android " + device.androidVersion + " · API " + device.sdkInt)
                        DiagnosticRow("CPU architecture", device.abi)
                        DiagnosticRow("Processor cores", device.cores.toString())
                        DiagnosticRow("Memory", String.format(Locale.US, "%.1f GB", device.totalRamMb / 1024.0))
                        DiagnosticRow("Free storage", String.format(Locale.US, "%.1f GB", device.freeStorageGb))
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Activity log", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { HostSession.clearLogs() }) { Text("Clear") }
                }
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = CardBg, border = BorderStroke(1.dp, BorderColor)) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                        val logs = HostSession.logs.take(30)
                        if (logs.isEmpty()) Text("No activity recorded yet.", Modifier.padding(vertical = 12.dp), color = Muted, fontSize = 12.sp)
                        else logs.forEach { LogRow(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
