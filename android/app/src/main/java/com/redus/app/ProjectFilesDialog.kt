package com.redus.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import java.util.Locale

private val TextExtensions = setOf(
    "html", "htm", "css", "js", "mjs", "cjs", "ts", "tsx", "jsx",
    "json", "map", "svg", "xml", "txt", "md", "webmanifest", "toml",
    "yaml", "yml", "rs", "ini", "env", "csv"
)

private const val MAX_PREVIEW_BYTES = 128 * 1024L

@Composable
fun ProjectFilesDialog(
    project: ProjectItem,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val rootDir = remember(project.rootPath) { File(project.rootPath) }
    var currentDir by remember(project.rootPath) { mutableStateOf(rootDir) }
    var selectedFile by remember { mutableStateOf<File?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    val stats = remember(project.rootPath) { computeFolderStats(rootDir) }
    val entries = remember(currentDir) {
        currentDir.listFiles()
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase(Locale.US) }))
            .orEmpty()
    }

    val relativePath = remember(currentDir, rootDir) {
        val rel = currentDir.absolutePath.removePrefix(rootDir.absolutePath).trimStart(File.separatorChar)
        if (rel.isEmpty()) "/" else "/$rel"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f),
            shape = RoundedCornerShape(22.dp),
            color = CardBg,
            border = BorderStroke(1.dp, BorderColor),
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(AccentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        FolderIcon(color = Accent, modifier = Modifier.size(19.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedFile?.name ?: project.name,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedFile != null) {
                                formatBytes(selectedFile!!.length())
                            } else {
                                "${stats.first} file(s) · ${formatBytes(stats.second)}"
                            },
                            fontSize = 11.sp,
                            color = Muted
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Breadcrumb / Back bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SubtleBg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val canGoBack = selectedFile != null || currentDir.canonicalPath != rootDir.canonicalPath
                    if (canGoBack) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    copiedNotice = false
                                    if (selectedFile != null) {
                                        selectedFile = null
                                    } else {
                                        currentDir.parentFile?.let { parent ->
                                            if (parent.canonicalPath.startsWith(rootDir.canonicalPath)) {
                                                currentDir = parent
                                            } else {
                                                currentDir = rootDir
                                            }
                                        }
                                    }
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = CardBg,
                            border = BorderStroke(1.dp, BorderColor)
                        ) {
                            Text(
                                text = "← Back",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentDark
                            )
                        }
                    }
                    Text(
                        text = selectedFile?.let {
                            it.absolutePath.removePrefix(rootDir.absolutePath).ifEmpty { "/${it.name}" }
                        } ?: relativePath,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = SecondaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val viewingFile = selectedFile
                    if (viewingFile != null && viewingFile.extension.lowercase(Locale.US) in TextExtensions) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    runCatching {
                                        val content = readFilePreview(viewingFile)
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText(viewingFile.name, content))
                                        copiedNotice = true
                                    }
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (copiedNotice) LiveSoft else CardBg,
                            border = BorderStroke(1.dp, if (copiedNotice) LiveBorder else AccentBorder)
                        ) {
                            Text(
                                text = if (copiedNotice) "Copied" else "Copy",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (copiedNotice) LiveGreen else AccentDark
                            )
                        }
                    }
                }

                HorizontalDivider(color = BorderColor)

                val file = selectedFile
                if (file != null) {
                    FileContentView(file = file)
                } else if (!rootDir.exists() || entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (!rootDir.exists()) "Project folder does not exist." else "This folder is empty.",
                            color = Muted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(entries, key = { it.absolutePath }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        copiedNotice = false
                                        if (item.isDirectory) {
                                            currentDir = item
                                        } else {
                                            selectedFile = item
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (item.isDirectory) AccentSoft else SubtleBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (item.isDirectory) {
                                        FolderIcon(color = Accent, modifier = Modifier.size(16.dp))
                                    } else {
                                        CodeIcon(color = SecondaryInk, modifier = Modifier.size(15.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (item.isDirectory) FontWeight.SemiBold else FontWeight.Medium,
                                        color = Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (item.isDirectory) {
                                            "${item.listFiles()?.size ?: 0} item(s)"
                                        } else {
                                            formatBytes(item.length())
                                        },
                                        fontSize = 11.sp,
                                        color = Muted
                                    )
                                }
                                Text(
                                    text = if (item.isDirectory) "›" else item.extension.uppercase(Locale.US).ifEmpty { "FILE" },
                                    fontSize = if (item.isDirectory) 18.sp else 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Muted
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = BorderColor.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileContentView(file: File) {
    val ext = file.extension.lowercase(Locale.US)
    val isText = ext in TextExtensions
    if (!isText) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    label = ext.uppercase(Locale.US).ifEmpty { "BINARY" },
                    containerColor = SubtleBg,
                    borderColor = BorderColor,
                    contentColor = SecondaryInk
                )
                Text("Binary file preview not available", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 14.sp)
                Text(formatBytes(file.length()), color = Muted, fontSize = 12.sp)
            }
        }
        return
    }

    val previewText = remember(file.absolutePath) {
        runCatching { readFilePreview(file) }.getOrElse { "Error reading file: ${it.message}" }
    }
    val truncated = file.length() > MAX_PREVIEW_BYTES

    Column(modifier = Modifier.fillMaxSize()) {
        if (truncated) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = WarnSoft
            ) {
                Text(
                    text = "Showing first 128 KB of ${formatBytes(file.length())}",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    color = WarnText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F172A))
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = previewText,
                color = Color(0xFFE2E8F0),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

private fun readFilePreview(file: File): String {
    val limit = MAX_PREVIEW_BYTES.toInt()
    val bytes = ByteArray(minOf(file.length().toInt().coerceAtLeast(0), limit))
    file.inputStream().use { input ->
        var offset = 0
        while (offset < bytes.size) {
            val read = input.read(bytes, offset, bytes.size - offset)
            if (read <= 0) break
            offset += read
        }
        return String(bytes, 0, offset, Charsets.UTF_8)
    }
}

private fun computeFolderStats(dir: File): Pair<Int, Long> {
    if (!dir.exists()) return 0 to 0L
    var count = 0
    var total = 0L
    dir.walkTopDown().maxDepth(6).forEach { f ->
        if (f.isFile) {
            count++
            total += f.length()
        }
    }
    return count to total
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
