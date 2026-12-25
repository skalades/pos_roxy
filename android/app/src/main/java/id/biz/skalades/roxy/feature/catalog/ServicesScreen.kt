package id.biz.skalades.roxy.feature.catalog

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.ServiceDto
import id.biz.skalades.roxy.data.model.ServicesResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ServicesScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<ServicesResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ServiceDto?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ServiceDto?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(debounced: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.services(search.ifBlank { null })) {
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
                title = "Manajemen Layanan",
                subtitle = "Kelola jasa & harga",
                trailing = { RoxyPrimaryButton("Tambah", icon = Icons.Rounded.Add, onClick = { editing = null; showForm = true }) }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        item { RoxySearchField(search, { search = it; load(debounced = true) }, "Cari layanan...", onSearch = { load() }) }

        val list = data?.services.orEmpty()
        if (loading && list.isEmpty()) {
            item { RoxyLoadingBox() }
        } else if (list.isEmpty()) {
            item { RoxyEmptyState(Icons.Rounded.ContentCut, "Belum ada layanan") }
        } else {
            items(list, key = { it.id }) { svc ->
                RoxyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(svc.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${svc.category?.name ?: "-"} · ${svc.durationMinutes} mnt · ${svc.branch?.name ?: "Global"}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    Formatters.rupiah(svc.price),
                                    style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                                )
                                RoxyStatusBadge(if (svc.isActive) "Aktif" else "Nonaktif", if (svc.isActive) "emerald" else "slate")
                            }
                        }
                        IconButton(onClick = { editing = svc; showForm = true }) { Icon(Icons.Rounded.Edit, null, tint = RoxyColors.Primary) }
                        IconButton(onClick = { deleteTarget = svc }) { Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText) }
                    }
                }
            }
        }
    }

    if (showForm) {
        val cats = data?.categories.orEmpty()
        val branches = data?.branches.orEmpty()
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var price by remember(editing) { mutableStateOf(editing?.price?.toLong()?.toString() ?: "") }
        var duration by remember(editing) { mutableStateOf(editing?.durationMinutes?.toString() ?: "30") }
        var catId by remember(editing) { mutableStateOf(editing?.categoryId ?: cats.firstOrNull()?.id) }
        var branchId by remember(editing) { mutableStateOf(editing?.branchId) }
        var reqBarber by remember(editing) { mutableStateOf(editing?.requiresBarber ?: true) }
        var reqNail by remember(editing) { mutableStateOf(editing?.requiresNailTechnician ?: false) }
        var active by remember(editing) { mutableStateOf(editing?.isActive ?: true) }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember(editing) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog(if (editing == null) "Tambah Layanan" else "Edit Layanan", { showForm = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyTextField(name, { name = it }, "Nama Layanan")
                RoxyCurrencyField(price, { price = it }, "Harga")
                RoxyTextField(duration, { duration = it.filter { c -> c.isDigit() } }, "Durasi (menit)", keyboardType = KeyboardType.Number)
                Text("KATEGORI", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c -> FilterChip(catId == c.id, { catId = c.id }, { Text(c.name) }) }
                }
                Text("CABANG (kosong = Global)", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(branchId == null, { branchId = null }, { Text("Global") })
                    branches.forEach { b -> FilterChip(branchId == b.id, { branchId = b.id }, { Text(b.name ?: "-") }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Butuh Barber", Modifier.weight(1f)); Switch(reqBarber, { reqBarber = it }) }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Butuh Nail Tech", Modifier.weight(1f)); Switch(reqNail, { reqNail = it }) }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Aktif", Modifier.weight(1f)); Switch(active, { active = it }) }
                RoxyPrimaryButton(
                    "Simpan",
                    loading = saving,
                    enabled = name.isNotBlank() && catId != null && (duration.toIntOrNull() ?: 0) >= 1,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        saving = true
                        scope.launch {
                            val body = mapOf(
                                "name" to name.trim(), "category_id" to catId, "branch_id" to branchId,
                                "price" to (price.toDoubleOrNull() ?: 0.0), "duration_minutes" to (duration.toIntOrNull() ?: 30),
                                "requires_barber" to reqBarber, "requires_nail_technician" to reqNail, "is_active" to active
                            )
                            when (val res = repo.saveService(editing?.id, body)) {
                                is ApiResult.Success -> { isError = false; message = res.message; showForm = false; load() }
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
        RoxyConfirmDialog("Hapus Layanan", "Yakin menghapus '${t.name}'?", "Hapus", true, {
            scope.launch {
                when (val res = repo.deleteService(t.id)) {
                    is ApiResult.Success -> { isError = false; message = res.message; load() }
                    is ApiResult.Error -> { isError = true; message = res.message }
                }
                deleteTarget = null
            }
        }, { deleteTarget = null })
    }
}
