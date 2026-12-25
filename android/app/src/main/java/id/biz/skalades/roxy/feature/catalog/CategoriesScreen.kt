package id.biz.skalades.roxy.feature.catalog

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.CategoryDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var list by remember { mutableStateOf<List<CategoryDto>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryDto?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CategoryDto?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(debounced: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.categories(search.ifBlank { null }, typeFilter.ifBlank { null })) {
                is ApiResult.Success -> list = res.data.categories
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
                title = "Kategori",
                subtitle = "Grup layanan & produk",
                trailing = {
                    RoxyPrimaryButton("Tambah", icon = Icons.Rounded.Add, onClick = { editing = null; showForm = true })
                }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        item { RoxySearchField(search, { search = it; load(debounced = true) }, "Cari kategori...", onSearch = { load() }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to "Semua", "service" to "Layanan", "product" to "Produk").forEach { (k, label) ->
                    FilterChip(selected = typeFilter == k, onClick = { typeFilter = k; load() }, label = { Text(label) })
                }
            }
        }
        if (loading && list.isEmpty()) {
            item { RoxyLoadingBox() }
        } else if (list.isEmpty()) {
            item { RoxyEmptyState(Icons.AutoMirrored.Rounded.Label, "Belum ada kategori") }
        } else {
            items(list, key = { it.id }) { cat ->
                RoxyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RoxyStatusBadge(if (cat.type == "service") "Layanan" else "Produk", if (cat.type == "service") "indigo" else "blue")
                                RoxyStatusBadge(if (cat.isActive) "Aktif" else "Nonaktif", if (cat.isActive) "emerald" else "slate")
                            }
                        }
                        IconButton(onClick = { editing = cat; showForm = true }) { Icon(Icons.Rounded.Edit, null, tint = RoxyColors.Primary) }
                        IconButton(onClick = { deleteTarget = cat }) { Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText) }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var type by remember(editing) { mutableStateOf(editing?.type ?: "service") }
        var desc by remember(editing) { mutableStateOf(editing?.description ?: "") }
        var active by remember(editing) { mutableStateOf(editing?.isActive ?: true) }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember(editing) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog(if (editing == null) "Tambah Kategori" else "Edit Kategori", { showForm = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyTextField(name, { name = it }, "Nama Kategori")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(type == "service", { type = "service" }, { Text("Layanan") })
                    FilterChip(type == "product", { type = "product" }, { Text("Produk") })
                }
                Spacer(Modifier.height(10.dp))
                RoxyTextField(desc, { desc = it }, "Deskripsi (opsional)", singleLine = false)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif", Modifier.weight(1f))
                    Switch(active, { active = it })
                }
                Spacer(Modifier.height(14.dp))
                RoxyPrimaryButton("Simpan", loading = saving, enabled = name.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                    modalError = null
                    saving = true
                    scope.launch {
                        val body = mapOf("name" to name.trim(), "type" to type, "description" to desc.ifBlank { null }, "is_active" to active)
                        when (val res = repo.saveCategory(editing?.id, body)) {
                            is ApiResult.Success -> { isError = false; message = res.message; showForm = false; load() }
                            is ApiResult.Error -> { modalError = res.message }
                        }
                        saving = false
                    }
                })
            }
        }
    }

    deleteTarget?.let { t ->
        RoxyConfirmDialog("Hapus Kategori", "Yakin menghapus '${t.name}'?", "Hapus", true, {
            scope.launch {
                when (val res = repo.deleteCategory(t.id)) {
                    is ApiResult.Success -> { isError = false; message = res.message; load() }
                    is ApiResult.Error -> { isError = true; message = res.message }
                }
                deleteTarget = null
            }
        }, { deleteTarget = null })
    }
}
