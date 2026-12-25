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
import id.biz.skalades.roxy.data.model.ProductDto
import id.biz.skalades.roxy.data.model.ProductsResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProductsScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<ProductsResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ProductDto?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var stockTarget by remember { mutableStateOf<ProductDto?>(null) }
    var deleteTarget by remember { mutableStateOf<ProductDto?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(debounced: Boolean = false) {
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.products(search.ifBlank { null })) {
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
                title = "Manajemen Produk",
                subtitle = "Stok & inventaris",
                trailing = { RoxyPrimaryButton("Tambah", icon = Icons.Rounded.Add, onClick = { editing = null; showForm = true }) }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        item { RoxySearchField(search, { search = it; load(debounced = true) }, "Cari produk / barcode...", onSearch = { load() }) }

        val list = data?.products.orEmpty()
        if (loading && list.isEmpty()) {
            item { RoxyLoadingBox() }
        } else if (list.isEmpty()) {
            item { RoxyEmptyState(Icons.Rounded.Inventory2, "Belum ada produk") }
        } else {
            items(list, key = { it.id }) { prd ->
                RoxyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(prd.name, style = MaterialTheme.typography.titleMedium)
                            Text("${prd.category?.name ?: "-"} · ${prd.branch?.name ?: "-"}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    Formatters.rupiah(prd.price),
                                    style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                                )
                                RoxyStatusBadge(
                                    "Stok: ${prd.stockQuantity}",
                                    if (prd.stockQuantity <= 0) "rose" else if (prd.stockQuantity <= prd.minStockLevel) "amber" else "emerald"
                                )
                                if (!prd.isActive) RoxyStatusBadge("Nonaktif", "slate")
                            }
                        }
                        IconButton(onClick = { stockTarget = prd }) { Icon(Icons.Rounded.SwapVert, "Stok", tint = RoxyColors.InfoText) }
                        IconButton(onClick = { editing = prd; showForm = true }) { Icon(Icons.Rounded.Edit, "Edit", tint = RoxyColors.Primary) }
                        IconButton(onClick = { deleteTarget = prd }) { Icon(Icons.Rounded.DeleteOutline, "Hapus", tint = RoxyColors.DangerText) }
                    }
                }
            }
        }
    }

    stockTarget?.let { prd ->
        var isAddition by remember(prd.id) { mutableStateOf(true) }
        var qtyText by remember(prd.id) { mutableStateOf("") }
        var reason by remember(prd.id) { mutableStateOf("") }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember(prd.id) { mutableStateOf<String?>(null) }
        val delta = (qtyText.toIntOrNull() ?: 0) * (if (isAddition) 1 else -1)
        val previewStock = prd.stockQuantity + delta

        RoxyCenteredDialog("Atur Stok · ${prd.name}", { stockTarget = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyKeyValueRow("Stok Saat Ini", "${prd.stockQuantity}")
                RoxyKeyValueRow(
                    "Stok Baru",
                    "$previewStock",
                    if (previewStock < 0) RoxyColors.DangerText else RoxyColors.Primary,
                    bold = true
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isAddition,
                        onClick = { isAddition = true },
                        label = { Text("Tambah (+)") }
                    )
                    FilterChip(
                        selected = !isAddition,
                        onClick = { isAddition = false },
                        label = { Text("Kurangi (-)") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                RoxyTextField(qtyText, { qtyText = it.filter { c -> c.isDigit() } }, "Jumlah", keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(8.dp))
                RoxyTextField(reason, { reason = it }, "Alasan (opsional)")
                Spacer(Modifier.height(14.dp))
                RoxyPrimaryButton(
                    "Simpan Stok",
                    loading = saving,
                    enabled = (qtyText.toIntOrNull() ?: 0) > 0 && previewStock >= 0,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        saving = true
                        scope.launch {
                            when (val res = repo.adjustStock(prd.id, delta, reason.ifBlank { null })) {
                                is ApiResult.Success -> { isError = false; message = res.message; stockTarget = null; load() }
                                is ApiResult.Error -> { modalError = res.message }
                            }
                            saving = false
                        }
                    }
                )
            }
        }
    }

    if (showForm) {
        val cats = data?.categories.orEmpty()
        val branches = data?.branches.orEmpty()
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var price by remember(editing) { mutableStateOf(editing?.price?.toLong()?.toString() ?: "") }
        var cost by remember(editing) { mutableStateOf(editing?.costPrice?.toLong()?.toString() ?: "0") }
        var stock by remember(editing) { mutableStateOf(editing?.stockQuantity?.toString() ?: "0") }
        var minStock by remember(editing) { mutableStateOf(editing?.minStockLevel?.toString() ?: "5") }
        var barcode by remember(editing) { mutableStateOf(editing?.barcode ?: "") }
        var catId by remember(editing) { mutableStateOf(editing?.categoryId ?: cats.firstOrNull()?.id) }
        var branchId by remember(editing) { mutableStateOf(editing?.branchId ?: branches.firstOrNull()?.id) }
        var active by remember(editing) { mutableStateOf(editing?.isActive ?: true) }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember(editing) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog(if (editing == null) "Tambah Produk" else "Edit Produk", { showForm = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyTextField(name, { name = it }, "Nama Produk")
                RoxyCurrencyField(price, { price = it }, "Harga Jual")
                RoxyCurrencyField(cost, { cost = it }, "Harga Modal")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxyTextField(stock, { stock = it.filter { c -> c.isDigit() } }, "Stok", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                    RoxyTextField(minStock, { minStock = it.filter { c -> c.isDigit() } }, "Min Stok", Modifier.weight(1f), keyboardType = KeyboardType.Number)
                }
                RoxyTextField(barcode, { barcode = it }, "Barcode (opsional)")
                Text("KATEGORI", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.forEach { c -> FilterChip(catId == c.id, { catId = c.id }, { Text(c.name) }) }
                }
                Text("CABANG", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    branches.forEach { b -> FilterChip(branchId == b.id, { branchId = b.id }, { Text(b.name ?: "-") }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktif", Modifier.weight(1f))
                    Switch(active, { active = it })
                }
                RoxyPrimaryButton(
                    "Simpan",
                    loading = saving,
                    enabled = name.isNotBlank() && catId != null && branchId != null,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        saving = true
                        scope.launch {
                            val body = mapOf(
                                "name" to name.trim(), "category_id" to catId, "branch_id" to branchId,
                                "price" to (price.toDoubleOrNull() ?: 0.0), "cost_price" to (cost.toDoubleOrNull() ?: 0.0),
                                "stock_quantity" to (stock.toIntOrNull() ?: 0), "min_stock_level" to (minStock.toIntOrNull() ?: 5),
                                "barcode" to barcode.ifBlank { null }, "is_active" to active
                            )
                            when (val res = repo.saveProduct(editing?.id, body)) {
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
        RoxyConfirmDialog("Hapus Produk", "Yakin menghapus '${t.name}'?", "Hapus", true, {
            scope.launch {
                when (val res = repo.deleteProduct(t.id)) {
                    is ApiResult.Success -> { isError = false; message = res.message; load() }
                    is ApiResult.Error -> { isError = true; message = res.message }
                }
                deleteTarget = null
            }
        }, { deleteTarget = null })
    }
}
