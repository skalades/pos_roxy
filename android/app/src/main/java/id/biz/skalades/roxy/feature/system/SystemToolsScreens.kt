package id.biz.skalades.roxy.feature.system

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.hardware.FileDownloader
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.BackupItemDto
import id.biz.skalades.roxy.data.model.BackupResponseDto
import id.biz.skalades.roxy.data.model.DataCleanupResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun DataCleanupScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var previewing by remember { mutableStateOf(false) }
    var executing by remember { mutableStateOf(false) }
    var previewSummary by remember { mutableStateOf<Map<String, Any?>?>(null) }
    var data by remember { mutableStateOf<DataCleanupResponseDto?>(null) }
    var selectedModules by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmation by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.dataCleanup()) {
                is ApiResult.Success -> {
                    data = res.data
                    selectedModules = res.data.modules.map { it.id }.filter { it.isNotBlank() }.toSet()
                }
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { RoxyPageHeader("Pembersihan Data", "Kurangi beban database & storage") }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        if (loading && data == null) item { RoxyLoadingBox() }
        else data?.let { d ->
            item {
                RoxyCard {
                    Text("Pilih Modul (${d.defaultStartMonth}/${d.defaultStartYear} - ${d.defaultEndMonth}/${d.defaultEndYear})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    d.modules.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = m.id in selectedModules,
                                onCheckedChange = { checked ->
                                    selectedModules = if (checked) selectedModules + m.id else selectedModules - m.id
                                    previewSummary = null
                                }
                            )
                            Column {
                                Text(m.name, style = MaterialTheme.typography.bodyLarge)
                                Text(m.description, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    RoxySecondaryButton(
                        text = if (previewing) "Menghitung..." else "Preview Dampak",
                        icon = Icons.Rounded.Visibility,
                        enabled = selectedModules.isNotEmpty() && !previewing,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            previewing = true
                            scope.launch {
                                val body = mapOf(
                                    "start_year" to d.defaultStartYear, "start_month" to d.defaultStartMonth,
                                    "end_year" to d.defaultEndYear, "end_month" to d.defaultEndMonth,
                                    "modules" to selectedModules.toList()
                                )
                                when (val res = repo.previewCleanup(body)) {
                                    is ApiResult.Success -> previewSummary = res.data.preview
                                    is ApiResult.Error -> { isError = true; message = res.message }
                                }
                                previewing = false
                            }
                        }
                    )
                    previewSummary?.let { p ->
                        Spacer(Modifier.height(8.dp))
                        val records = (p["total_records"] as? Number)?.toLong() ?: 0L
                        val files = (p["total_files"] as? Number)?.toLong() ?: 0L
                        val freed = (p["formatted_total_size"] ?: p["formatted_size"])?.toString() ?: "-"
                        RoxyKeyValueRow("Estimasi Data Dihapus", "$records rekor")
                        RoxyKeyValueRow("Estimasi File Dihapus", "$files file ($freed)")
                    }
                    Spacer(Modifier.height(10.dp))
                    RoxyTextField(confirmation, { confirmation = it }, "Ketik HAPUS untuk konfirmasi")
                    Spacer(Modifier.height(10.dp))
                    RoxyPrimaryButton(
                        text = "Jalankan Pembersihan",
                        containerColor = RoxyColors.DangerSolid,
                        loading = executing,
                        enabled = selectedModules.isNotEmpty() && confirmation.trim().equals("HAPUS", ignoreCase = true),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            executing = true
                            scope.launch {
                                val body = mapOf(
                                    "start_year" to d.defaultStartYear, "start_month" to d.defaultStartMonth,
                                    "end_year" to d.defaultEndYear, "end_month" to d.defaultEndMonth,
                                    "modules" to selectedModules.toList(), "confirmation" to confirmation.trim()
                                )
                                when (val res = repo.executeCleanup(body)) {
                                    is ApiResult.Success -> {
                                        isError = false
                                        message = res.message
                                        confirmation = ""
                                        previewSummary = null
                                        load()
                                    }
                                    is ApiResult.Error -> { isError = true; message = res.message }
                                }
                                executing = false
                            }
                        }
                    )
                }
            }
            if (d.recentLogs.isNotEmpty()) {
                item { Text("RIWAYAT PEMBERSIHAN", style = MaterialTheme.typography.labelMedium) }
                items(d.recentLogs, key = { it.id }) { log ->
                    RoxyCard {
                        Text(log.formattedPeriod ?: "-", style = MaterialTheme.typography.titleMedium)
                        Text("${log.totalRecordsDeleted} data · ${log.totalFilesDeleted} file · ${log.formattedFreedSize ?: "-"}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun BackupScreen(repo: RoxyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var creating by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<BackupResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var restoreTarget by remember { mutableStateOf<BackupItemDto?>(null) }
    var deleteTarget by remember { mutableStateOf<BackupItemDto?>(null) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.backups()) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "Backup & Restore",
                subtitle = "Cadangkan & pulihkan database",
                trailing = {
                    RoxyPrimaryButton("Backup", icon = Icons.Rounded.CloudUpload, loading = creating, onClick = {
                        creating = true
                        scope.launch {
                            when (val res = repo.createBackup(mapOf("include_files" to false, "period_mode" to "all"))) {
                                is ApiResult.Success -> { isError = false; message = res.message; load() }
                                is ApiResult.Error -> { isError = true; message = res.message }
                            }
                            creating = false
                        }
                    })
                }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        val list = data?.backups.orEmpty()
        if (loading && list.isEmpty()) item { RoxyLoadingBox() }
        else if (list.isEmpty()) item { RoxyEmptyState(Icons.Rounded.Storage, "Belum ada file backup") }
        else {
            items(list, key = { it.filename }) { b ->
                RoxyCard {
                    Text(b.filename, style = MaterialTheme.typography.titleMedium)
                    Text("${b.formattedSize ?: "-"} · ${b.periodFilter ?: "Semua Data"}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoxySecondaryButton("Download", icon = Icons.Rounded.Download, modifier = Modifier.weight(1f), onClick = {
                            FileDownloader.download(context, repo.backupDownloadUrl(b.filename), b.filename, repo.sessionStore.token)
                        })
                        RoxySecondaryButton("Restore", icon = Icons.Rounded.Restore, modifier = Modifier.weight(1f), onClick = { restoreTarget = b })
                        IconButton(onClick = { deleteTarget = b }) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText)
                        }
                    }
                }
            }
        }
    }

    restoreTarget?.let { target ->
        var confirm by remember(target.filename) { mutableStateOf("") }
        var mode by remember(target.filename) { mutableStateOf("merge") }
        var restoring by remember(target.filename) { mutableStateOf(false) }
        var modalError by remember(target.filename) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog("Restore Backup", { restoreTarget = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                Text(target.filename, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(mode == "merge", { mode = "merge" }, { Text("Merge Safe") })
                    FilterChip(mode == "overwrite", { mode = "overwrite" }, { Text("Overwrite") })
                }
                Spacer(Modifier.height(8.dp))
                RoxyTextField(confirm, { confirm = it }, "Ketik RESTORE untuk konfirmasi")
                Spacer(Modifier.height(12.dp))
                RoxyPrimaryButton(
                    text = "Pulihkan Sekarang",
                    containerColor = RoxyColors.DangerSolid,
                    loading = restoring,
                    enabled = confirm.trim().equals("RESTORE", ignoreCase = true),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        restoring = true
                        scope.launch {
                            when (val res = repo.restoreBackup(mapOf("server_file" to target.filename, "restore_mode" to mode, "confirmation" to confirm.trim()))) {
                                is ApiResult.Success -> { isError = false; message = res.message; restoreTarget = null }
                                is ApiResult.Error -> { modalError = res.message }
                            }
                            restoring = false
                        }
                    }
                )
            }
        }
    }

    deleteTarget?.let { b ->
        RoxyConfirmDialog(
            title = "Hapus Backup",
            message = "Yakin ingin menghapus file backup '${b.filename}'?",
            confirmText = "Hapus",
            isDanger = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                scope.launch {
                    when (val res = repo.deleteBackup(b.filename)) {
                        is ApiResult.Success -> { isError = false; message = res.message; load() }
                        is ApiResult.Error -> { isError = true; message = res.message }
                    }
                    deleteTarget = null
                }
            }
        )
    }
}
