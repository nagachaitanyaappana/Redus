package com.redus.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

@Composable
fun DatabasesScreen(
    contentPadding: PaddingValues,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val dbFiles = remember { mutableStateListOf<String>() }
    var selectedDb by remember { mutableStateOf<String?>(null) }
    val tables = remember { mutableStateListOf<TableSummary>() }
    var sqlText by remember { mutableStateOf("SELECT * FROM notes LIMIT 20;") }
    var queryResult by remember { mutableStateOf<QueryResult?>(null) }
    var showNewDbDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }

    fun refreshDatabases(selectName: String? = selectedDb) {
        val list = SqliteManager.listDatabases(context)
        dbFiles.clear()
        dbFiles.addAll(list)
        selectedDb = selectName?.takeIf { it in list } ?: list.firstOrNull()
        tables.clear()
        selectedDb?.let { db ->
            tables.addAll(runCatching { SqliteManager.listTables(context, db) }.getOrDefault(emptyList()))
        }
    }

    LaunchedEffect(Unit) {
        if (SqliteManager.listDatabases(context).isEmpty()) {
            val defaultDb = SqliteManager.createDatabase(context, "redus_app")
            SqliteManager.seedSampleTable(context, defaultDb)
            refreshDatabases(defaultDb)
        } else {
            refreshDatabases()
        }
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
                        Text("Databases", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            "Optional local SQLite studio & DB profiles.",
                            fontSize = 13.sp,
                            color = Muted
                        )
                    }
                    StatusPill(
                        label = "OPTIONAL",
                        containerColor = SubtleBg,
                        borderColor = BorderColor,
                        contentColor = SecondaryInk
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeading("Local SQLite databases", "${dbFiles.size} file(s)")
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    color = CardBg
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            dbFiles.forEach { fileName ->
                                val active = fileName == selectedDb
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedDb = fileName
                                            tables.clear()
                                            tables.addAll(runCatching { SqliteManager.listTables(context, fileName) }.getOrDefault(emptyList()))
                                            queryResult = null
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) AccentSoft else SubtleBg,
                                    border = BorderStroke(1.dp, if (active) Accent else BorderColor)
                                ) {
                                    Text(
                                        text = fileName,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) AccentDark else SecondaryInk
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showNewDbDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = CardBg,
                                border = BorderStroke(1.dp, BorderColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    PlusIcon(color = Accent, modifier = Modifier.size(12.dp))
                                    Text("New DB", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Accent)
                                }
                            }
                        }

                        if (selectedDb != null) {
                            HorizontalDivider(color = BorderColor.copy(alpha = 0.7f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (tables.isEmpty()) "No tables yet" else "${tables.size} table(s)",
                                    fontSize = 12.sp,
                                    color = SecondaryInk,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = {
                                        val db = selectedDb ?: return@TextButton
                                        SqliteManager.seedSampleTable(context, db)
                                        refreshDatabases(db)
                                        sqlText = "SELECT * FROM notes LIMIT 20;"
                                        queryResult = SqliteManager.runQuery(context, db, sqlText)
                                        HostSession.addLog("INFO", "Seeded sample table in $db")
                                    }) {
                                        Text("Seed sample", fontSize = 12.sp)
                                    }
                                    TextButton(onClick = {
                                        val db = selectedDb ?: return@TextButton
                                        SqliteManager.deleteDatabase(context, db)
                                        HostSession.addLog("INFO", "Deleted SQLite DB $db")
                                        onMessage("Deleted $db")
                                        queryResult = null
                                        refreshDatabases(null)
                                    }) {
                                        Text("Delete", fontSize = 12.sp, color = DangerText)
                                    }
                                }
                            }

                            tables.forEach { table ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SubtleBg)
                                        .clickable {
                                            val db = selectedDb ?: return@clickable
                                            sqlText = "SELECT * FROM \"${table.name}\" LIMIT 25;"
                                            queryResult = SqliteManager.runQuery(context, db, sqlText)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(table.name, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                                    Text("${table.rowCount} rows", fontSize = 11.sp, color = Muted)
                                }
                            }
                        }
                    }
                }
            }

            if (selectedDb != null) {
                item {
                    SectionHeading("SQL console", selectedDb)
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        color = CardBg
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Tables" to "SELECT name FROM sqlite_master WHERE type='table';",
                                    "Notes" to "SELECT * FROM notes LIMIT 20;",
                                    "Count" to "SELECT COUNT(*) AS total FROM notes;"
                                ).forEach { (label, query) ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { sqlText = query },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SubtleBg,
                                        border = BorderStroke(1.dp, BorderColor)
                                    ) {
                                        Text(
                                            text = label,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SecondaryInk
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = sqlText,
                                onValueChange = { sqlText = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                maxLines = 6,
                                label = { Text("SQL statement") }
                            )
                            Button(
                                onClick = {
                                    val db = selectedDb ?: return@Button
                                    val result = SqliteManager.runQuery(context, db, sqlText)
                                    queryResult = result
                                    refreshDatabases(db)
                                    if (result.error != null) {
                                        HostSession.addLog("ERROR", "SQL error in $db")
                                    } else {
                                        HostSession.addLog("INFO", "Ran SQL query on $db")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                PlayIcon(color = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run query", fontWeight = FontWeight.SemiBold)
                            }

                            queryResult?.let { result ->
                                QueryResultView(result)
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
                    Text("External DB profiles", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                    OutlinedButton(
                        onClick = { showProfileDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderColor)
                    ) {
                        Text("Add profile", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "PostgreSQL / MySQL / MariaDB servers are not embedded on Android yet. Save host profiles here (no passwords stored).",
                    fontSize = 12.sp,
                    color = Muted
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    color = CardBg
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (HostSession.dbProfiles.isEmpty()) {
                            Text("No external database profiles saved.", fontSize = 12.sp, color = Muted)
                        } else {
                            HostSession.dbProfiles.forEachIndexed { idx, profile ->
                                if (idx > 0) HorizontalDivider(color = BorderColor.copy(alpha = 0.7f))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(profile.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                                        Text(
                                            "${profile.engine} · ${profile.host}:${profile.port}/${profile.databaseName}",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = Muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(onClick = {
                                        HostSession.dbProfiles.removeAll { it.id == profile.id }
                                        HostSession.persistProfiles(context)
                                    }) {
                                        Text("Remove", fontSize = 11.sp, color = DangerText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDbDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDbDialog = false },
            containerColor = CardBg,
            title = { Text("Create SQLite database", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Database name") },
                    placeholder = { Text("my_app") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val fileName = SqliteManager.createDatabase(context, name)
                    refreshDatabases(fileName)
                    HostSession.addLog("INFO", "Created SQLite DB $fileName")
                    onMessage("Created $fileName")
                    showNewDbDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDbDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showProfileDialog) {
        var name by remember { mutableStateOf("") }
        var engine by remember { mutableStateOf("PostgreSQL") }
        var host by remember { mutableStateOf("127.0.0.1") }
        var port by remember { mutableStateOf("5432") }
        var dbName by remember { mutableStateOf("postgres") }

        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = CardBg,
            title = { Text("External DB profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = engine, onValueChange = { engine = it }, label = { Text("Engine (PostgreSQL/MySQL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter(Char::isDigit) },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = dbName, onValueChange = { dbName = it }, label = { Text("Database name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val profile = DbProfile(
                        id = UUID.randomUUID().toString().take(8),
                        name = name.trim().ifBlank { "$engine DB" },
                        engine = engine.trim().ifBlank { "PostgreSQL" },
                        host = host.trim().ifBlank { "127.0.0.1" },
                        port = port.toIntOrNull()?.coerceIn(1, 65535) ?: 5432,
                        databaseName = dbName.trim().ifBlank { "app" }
                    )
                    HostSession.dbProfiles.add(profile)
                    HostSession.persistProfiles(context)
                    onMessage("Saved profile ${profile.name}")
                    showProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QueryResultView(result: QueryResult) {
    when {
        result.error != null -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = DangerSoft,
                border = BorderStroke(1.dp, DangerBorder)
            ) {
                Text(result.error, modifier = Modifier.padding(10.dp), color = DangerText, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }
        result.affectedMessage != null -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = LiveSoft,
                border = BorderStroke(1.dp, LiveBorder)
            ) {
                Text(result.affectedMessage, modifier = Modifier.padding(10.dp), color = LiveGreen, fontSize = 12.sp)
            }
        }
        result.columns.isNotEmpty() -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SubtleBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    result.columns.forEach { col ->
                        Text(
                            text = col,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = Ink,
                            modifier = Modifier.widthIn(min = 60.dp)
                        )
                    }
                }
                HorizontalDivider(color = BorderColor)
                if (result.rows.isEmpty()) {
                    Text("(0 rows)", fontSize = 11.sp, color = Muted, fontFamily = FontFamily.Monospace)
                } else {
                    result.rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { cell ->
                                Text(
                                    text = cell,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = SecondaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(min = 60.dp, max = 200.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
