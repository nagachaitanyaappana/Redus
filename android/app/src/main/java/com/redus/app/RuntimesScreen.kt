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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private data class RuntimeEntry(
    val name: String,
    val detail: String,
    val statusLabel: String,
    val available: Boolean,
    val note: String
)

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
    val deviceInfo = remember { DeviceProbe.inspect(context) }
    var portInput by remember { mutableStateOf(HostSession.rustServicePort.toString()) }
    val parsedPort = portInput.toIntOrNull()
    val validPort = parsedPort != null && parsedPort in 1024..65535
    val serviceUrl = HostSession.rustServiceUrl
    val serviceLive = serviceUrl != null

    val runtimes = remember(HostSession.engineVersion, serviceLive) {
        listOf(
            RuntimeEntry(
                name = "Static + SPA websites",
                detail = "Embedded Rust HTTP server (HTML/JS/WASM/SPA fallback)",
                statusLabel = if (HostSession.engineVersion != null) "ACTIVE" else "OFFLINE",
                available = HostSession.engineVersion != null,
                note = HostSession.engineVersion ?: "libredus_core.so not loaded."
            ),
            RuntimeEntry(
                name = "Rust backend service",
                detail = "Native Rust HTTP API with persistent SQLite CRUD endpoints",
                statusLabel = if (serviceLive) "LIVE" else "READY",
                available = HostSession.engineVersion != null,
                note = "Per-project API template: GET/POST/PUT/DELETE /api/items plus health and route metadata. Custom user-compiled Rust executables are not yet supported on Android."
            ),
            RuntimeEntry(
                name = "SQLite engine",
                detail = "Android OS embedded SQLite database studio",
                statusLabel = "ACTIVE",
                available = true,
                note = "Optional — available inside the Databases tab."
            ),
            RuntimeEntry(
                name = "Node.js",
                detail = "JavaScript backend runtime",
                statusLabel = "DEFERRED",
                available = false,
                note = "Requires packaging an Android ${deviceInfo.abi} Node.js runtime."
            ),
            RuntimeEntry(
                name = "Python",
                detail = "CPython interpreter runtime",
                statusLabel = "DEFERRED",
                available = false,
                note = "Requires packaging an Android ${deviceInfo.abi} Python runtime."
            )
        )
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
                        Text("Runtimes", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            "Rust API backend, device probe & logs.",
                            fontSize = 13.sp,
                            color = Muted
                        )
                    }
                    StatusPill(
                        label = if (serviceLive) "API LIVE" else "READY",
                        containerColor = if (serviceLive) LiveSoft else AccentSoft,
                        borderColor = if (serviceLive) LiveBorder else AccentBorder,
                        contentColor = if (serviceLive) LiveGreen else AccentDark,
                        dotColor = if (serviceLive) LiveDot else null
                    )
                }
            }

            item {
                SectionHeading("Rust backend service", if (serviceLive) "Port ${HostSession.rustServicePort}" else "API server")
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, if (serviceLive) LiveBorder else BorderColor),
                    color = CardBg
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Embedded Rust API", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink)
                                Text("CORS enabled · JSON endpoints", fontSize = 12.sp, color = Muted)
                            }
                            StatusPill(
                                label = if (serviceLive) "LIVE" else "STOPPED",
                                containerColor = if (serviceLive) LiveSoft else SubtleBg,
                                borderColor = if (serviceLive) LiveBorder else BorderColor,
                                contentColor = if (serviceLive) LiveGreen else Muted,
                                dotColor = if (serviceLive) LiveDot else Color(0xFF94A3B8)
                            )
                        }

                        if (!serviceLive) {
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { if (it.length <= 5) portInput = it.filter(Char::isDigit) },
                                label = { Text("Service port (1024–65535)") },
                                singleLine = true,
                                isError = !validPort,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { parsedPort?.let(onStartRustService) },
                                enabled = validPort && HostSession.engineVersion != null && !HostSession.isBusy,
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                if (HostSession.isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    PlayIcon(color = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Start Rust backend", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else if (serviceUrl != null) {
                            val healthUrl = "$serviceUrl/api/health"
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                UrlActionRow(
                                    label = "SERVICE ROOT",
                                    url = serviceUrl,
                                    isCopied = copiedUrl == serviceUrl,
                                    onCopy = { onCopyUrl(serviceUrl) },
                                    onOpen = { onOpenUrl(serviceUrl) }
                                )
                                UrlActionRow(
                                    label = "HEALTH CHECK",
                                    url = healthUrl,
                                    isCopied = copiedUrl == healthUrl,
                                    onCopy = { onCopyUrl(healthUrl) },
                                    onOpen = { onOpenUrl(healthUrl) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenUrl("$serviceUrl/api/health") },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    shape = RoundedCornerShape(11.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                                ) {
                                    OpenIcon(color = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test /api/health", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                                OutlinedButton(
                                    onClick = onStopRustService,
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
                                    Text("Stop", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                        }

                        Text(
                            text = "Endpoints: /  ·  /api/health  ·  /api/info  ·  /api/routes  ·  /api/echo?msg=hi",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SecondaryInk
                        )
                    }
                }
            }

            item {
                SectionHeading("Device capability probe", "Live")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    color = CardBg
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProbeChip("ABI", deviceInfo.abi, Modifier.weight(1f))
                            ProbeChip("CPU CORES", "${deviceInfo.cores}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProbeChip("RAM", "${deviceInfo.totalRamMb} MB", Modifier.weight(1f))
                            ProbeChip("STORAGE FREE", String.format(Locale.US, "%.1f GB", deviceInfo.freeStorageGb), Modifier.weight(1f))
                        }
                        ProbeChip("ANDROID", "Android ${deviceInfo.androidVersion} (API ${deviceInfo.sdkInt})", Modifier.fillMaxWidth())
                    }
                }
            }

            item {
                SectionHeading("Runtime adapters", "${runtimes.count { it.available }}/${runtimes.size} ready")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    color = CardBg
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        runtimes.forEachIndexed { index, runtime ->
                            if (index > 0) HorizontalDivider(color = BorderColor.copy(alpha = 0.7f))
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (runtime.available) LiveDot else Color(0xFFCBD5E1))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(runtime.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                                        Text(runtime.detail, fontSize = 11.sp, color = Muted)
                                    }
                                    StatusPill(
                                        label = runtime.statusLabel,
                                        containerColor = if (runtime.available) LiveSoft else SubtleBg,
                                        borderColor = if (runtime.available) LiveBorder else BorderColor,
                                        contentColor = if (runtime.available) LiveGreen else Muted
                                    )
                                }
                                Text(
                                    text = runtime.note,
                                    modifier = Modifier.padding(start = 18.dp),
                                    fontSize = 11.sp,
                                    color = SecondaryInk,
                                    lineHeight = 15.sp
                                )
                            }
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
                    Text("Event log", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                    if (HostSession.logs.isNotEmpty()) {
                        TextButton(onClick = { HostSession.clearLogs() }) {
                            Text("Clear", fontSize = 12.sp)
                        }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    color = CardBg
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        if (HostSession.logs.isEmpty()) {
                            Text("No events recorded.", fontSize = 12.sp, color = Muted, modifier = Modifier.padding(vertical = 6.dp))
                        } else {
                            HostSession.logs.take(20).forEachIndexed { index, entry ->
                                if (index > 0) HorizontalDivider(color = BorderColor.copy(alpha = 0.6f))
                                LogRow(entry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProbeChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(11.dp),
        color = SubtleBg,
        border = BorderStroke(1.dp, BorderColor)
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = Muted)
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace, color = Ink, maxLines = 1)
        }
    }
}
