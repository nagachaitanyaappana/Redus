package com.redus.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

object NativeBridge {
    init { System.loadLibrary("redus_core") }
    external fun engineVersion(): String
    external fun startStaticHost(root: String, port: Int): String
    external fun stopStaticHost()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val demoRoot = File(filesDir, "redus-demo")
        copyAssetFolder("demo", demoRoot)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                RedusDashboard(demoRoot.absolutePath)
            }
        }
    }

    private fun copyAssetFolder(assetPath: String, destination: File) {
        val children = assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            if (destination.isDirectory) {
                destination.deleteRecursively()
            }
            destination.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        } else {
            if (destination.isFile) {
                destination.delete()
            }
            destination.mkdirs()
            children.forEach { child ->
                copyAssetFolder("$assetPath/$child", File(destination, child))
            }
        }
    }
}

@Composable
private fun RedusDashboard(demoRoot: String) {
    val context = LocalContext.current
    val engineVersion = runCatching { NativeBridge.engineVersion() }.getOrNull()
    var hostedUrl by remember { mutableStateOf<String?>(null) }
    var hostError by remember { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("REDUS", fontSize = 13.sp, letterSpacing = 3.sp,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text("Your local app host", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Manage websites and services running on this device.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("RUST ENGINE", fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                        Text(engineVersion ?: "Native engine unavailable", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (hostedUrl == null) "Static host stopped" else "Static host running",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (hostedUrl == null) {
                            Button(
                                onClick = {
                                    val result = runCatching {
                                        NativeBridge.startStaticHost(demoRoot, 0)
                                    }.getOrElse { "ERROR: " + (it.message ?: "native engine unavailable") }
                                    if (result.startsWith("ERROR:")) {
                                        hostError = result.removePrefix("ERROR:").trim()
                                    } else {
                                        hostedUrl = result
                                        hostError = null
                                    }
                                },
                                enabled = engineVersion != null
                            ) { Text("Start demo website") }
                        } else {
                            Text(hostedUrl!!, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hostedUrl)))
                                }) { Text("Open website") }
                                OutlinedButton(onClick = {
                                    runCatching { NativeBridge.stopStaticHost() }
                                    hostedUrl = null
                                }) { Text("Stop") }
                            }
                        }
                        hostError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Projects", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("1 demo project", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Demo website", fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Text("Static HTML · Bundled sample", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text("Project import and custom start commands are coming next.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text("RUNTIME ROADMAP", fontSize = 11.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RuntimeRow("Static websites", "First implementation")
                    RuntimeRow("Rust applications", "Planned")
                    RuntimeRow("Node.js / Python / Java", "Under evaluation")
                    RuntimeRow("SQLite / PostgreSQL / MySQL", "Planned")
                }
            }
            item {
                Text("Redus 0.1.0 · Local loopback hosting",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun RuntimeRow(name: String, state: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, fontWeight = FontWeight.Medium)
        Text(state, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
}
