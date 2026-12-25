package id.biz.skalades.roxy.feature.management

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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.BranchDto
import id.biz.skalades.roxy.data.model.BranchesResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun sanitizeSignedDecimal(input: String): String {
    val sb = StringBuilder()
    var hasDot = false
    input.forEachIndexed { idx, c ->
        when {
            c == '-' && idx == 0 -> sb.append(c)
            c == '.' && !hasDot -> { sb.append(c); hasDot = true }
            c.isDigit() -> sb.append(c)
        }
    }
    return sb.toString()
}

@Composable
fun BranchesScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<BranchesResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BranchDto?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<BranchDto?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(p: Int = page, debounced: Boolean = false) {
        page = p
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.branches(search.ifBlank { null }, p)) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load(1) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "Manajemen Cabang",
                subtitle = "Kelola outlet & lokasi",
                trailing = { RoxyPrimaryButton("Tambah", icon = Icons.Rounded.Add, onClick = { editing = null; showForm = true }) }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        item { RoxySearchField(search, { search = it; load(1, debounced = true) }, "Cari cabang / kode...", onSearch = { load(1) }) }

        val list = data?.items.orEmpty()
        if (loading && list.isEmpty()) item { RoxyLoadingBox() }
        else if (list.isEmpty()) item { RoxyEmptyState(Icons.Rounded.LocationOn, "Belum ada cabang") }
        else {
            items(list, key = { it.id }) { b ->
                RoxyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.titleMedium)
                            Text("${b.code ?: "-"} · ${b.address ?: "-"}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RoxyStatusBadge(if (b.isActive) "Aktif" else "Nonaktif", if (b.isActive) "emerald" else "slate")
                                RoxyStatusBadge("Radius ${b.geofenceRadius ?: 100}m", "blue")
                            }
                        }
                        IconButton(onClick = { editing = b; showForm = true }) { Icon(Icons.Rounded.Edit, null, tint = RoxyColors.Primary) }
                        IconButton(onClick = { deleteTarget = b }) { Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText) }
                    }
                }
            }
            data?.meta?.let { m -> item { RoxyPaginationBar(m.currentPage, m.lastPage, m.total) { load(it) } } }
        }
    }

    if (showForm) {
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var code by remember(editing) { mutableStateOf(editing?.code ?: "") }
        var address by remember(editing) { mutableStateOf(editing?.address ?: "") }
        var phone by remember(editing) { mutableStateOf(editing?.phone ?: "") }
        var lat by remember(editing) { mutableStateOf(editing?.latitude?.toString() ?: "") }
        var lng by remember(editing) { mutableStateOf(editing?.longitude?.toString() ?: "") }
        var radius by remember(editing) { mutableStateOf((editing?.geofenceRadius ?: 100).toString()) }
        var active by remember(editing) { mutableStateOf(editing?.isActive ?: true) }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember(editing) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog(if (editing == null) "Tambah Cabang" else "Edit Cabang", { showForm = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyTextField(name, { name = it }, "Nama Cabang")
                RoxyTextField(code, { code = it }, "Kode Cabang")
                RoxyTextField(address, { address = it }, "Alamat", singleLine = false)
                RoxyTextField(phone, { phone = it }, "No. Telp", keyboardType = KeyboardType.Phone)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxyTextField(lat, { lat = sanitizeSignedDecimal(it) }, "Latitude", Modifier.weight(1f), placeholder = "-6.2088")
                    RoxyTextField(lng, { lng = sanitizeSignedDecimal(it) }, "Longitude", Modifier.weight(1f), placeholder = "106.8456")
                }
                RoxyTextField(radius, { radius = it.filter { c -> c.isDigit() } }, "Radius Geofence (meter)", keyboardType = KeyboardType.Number)
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Aktif", Modifier.weight(1f)); Switch(active, { active = it }) }
                RoxyPrimaryButton(
                    "Simpan",
                    loading = saving,
                    enabled = name.isNotBlank() && code.isNotBlank() && address.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val parsedLat = if (lat.isBlank()) null else lat.toDoubleOrNull()
                        val parsedLng = if (lng.isBlank()) null else lng.toDoubleOrNull()
                        if (parsedLat != null && parsedLat !in -90.0..90.0) {
                            modalError = "Latitude harus di antara -90 dan 90."
                            return@RoxyPrimaryButton
                        }
                        if (parsedLng != null && parsedLng !in -180.0..180.0) {
                            modalError = "Longitude harus di antara -180 dan 180."
                            return@RoxyPrimaryButton
                        }
                        modalError = null
                        saving = true
                        scope.launch {
                            val body = mapOf(
                                "name" to name.trim(), "code" to code.trim(), "address" to address.trim(),
                                "phone" to phone.ifBlank { null }, "latitude" to parsedLat,
                                "longitude" to parsedLng, "geofence_radius" to (radius.toIntOrNull()?.coerceAtLeast(1) ?: 100),
                                "is_active" to active
                            )
                            when (val res = repo.saveBranch(editing?.id, body)) {
                                is ApiResult.Success -> { isError = false; message = res.message; showForm = false; load(page) }
                                is ApiResult.Error -> { modalError = res.message }
                            }
                            saving = false
                        }
                    }
                )
            }
        }
    }

    deleteTarget?.let { t ->
        RoxyConfirmDialog("Hapus Cabang", "Yakin menghapus cabang '${t.name}'?", "Hapus", true, {
            scope.launch {
                when (val res = repo.deleteBranch(t.id)) {
                    is ApiResult.Success -> { isError = false; message = res.message; load(page) }
                    is ApiResult.Error -> { isError = true; message = res.message }
                }
                deleteTarget = null
            }
        }, { deleteTarget = null })
    }
}
