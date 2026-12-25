package id.biz.skalades.roxy.feature.transactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.printer.ThermalPrinterManager
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.PaginationMeta
import id.biz.skalades.roxy.data.model.TransactionDto
import id.biz.skalades.roxy.data.model.UserDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TransactionsScreen(
    repo: RoxyRepository,
    user: UserDto
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf("today") }
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<TransactionDto>>(emptyList()) }
    var meta by remember { mutableStateOf(PaginationMeta()) }
    var detailTrx by remember { mutableStateOf<TransactionDto?>(null) }
    var deleteTarget by remember { mutableStateOf<TransactionDto?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(targetPage: Int = page, debounced: Boolean = false) {
        page = targetPage
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.transactions(search.ifBlank { null }, dateFilter, targetPage)) {
                is ApiResult.Success -> {
                    items = res.data.items
                    meta = res.data.meta
                }
                is ApiResult.Error -> {
                    isError = true
                    message = res.message
                }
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
                title = "Riwayat Transaksi",
                subtitle = "${meta.total} transaksi ditemukan",
                trailing = {
                    IconButton(onClick = { load(page) }) {
                        Icon(Icons.Rounded.Refresh, null, tint = RoxyColors.Primary)
                    }
                }
            )
        }
        if (message != null) {
            item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        }
        item {
            RoxySearchField(
                value = search,
                onValueChange = { search = it; load(1, debounced = true) },
                onSearch = { load(1) },
                placeholder = "Cari no transaksi / pelanggan..."
            )
        }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("today" to "Hari Ini", "this_week" to "Minggu Ini", "this_month" to "Bulan Ini", "" to "Semua").forEach { (k, label) ->
                    FilterChip(selected = dateFilter == k, onClick = { dateFilter = k; load(1) }, label = { Text(label) })
                }
            }
        }

        if (loading && items.isEmpty()) {
            item { RoxyLoadingBox() }
        } else if (items.isEmpty()) {
            item { RoxyEmptyState(Icons.AutoMirrored.Rounded.ReceiptLong, "Belum ada transaksi", "Coba ubah filter tanggal atau pencarian.") }
        } else {
            items(items, key = { it.id }) { trx ->
                RoxyCard(onClick = {
                    scope.launch {
                        when (val res = repo.transactionDetail(trx.id)) {
                            is ApiResult.Success -> detailTrx = res.data["transaction"]
                            is ApiResult.Error -> { isError = true; message = res.message }
                        }
                    }
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(trx.transactionNumber ?: "-", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${trx.customer?.name ?: "Umum"} · ${Formatters.shortDateTime(trx.createdAt)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            Formatters.rupiah(trx.totalAmount),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = RoxyColors.Primary,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoxyStatusBadge(Formatters.paymentLabel(trx.paymentMethod), "blue")
                        RoxyStatusBadge(trx.status ?: "completed", if (trx.status == "completed") "emerald" else "amber")
                        Spacer(Modifier.weight(1f))
                        if (user.role in listOf("super_admin", "admin", "manager")) {
                            IconButton(onClick = { deleteTarget = trx }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = RoxyColors.DangerText, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            item { RoxyPaginationBar(meta.currentPage, meta.lastPage, meta.total) { load(it) } }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    detailTrx?.let { trx ->
        var printMsg by remember(trx.id) { mutableStateOf<String?>(null) }
        var printErr by remember(trx.id) { mutableStateOf(false) }

        RoxyCenteredDialog(title = trx.transactionNumber ?: "Detail Transaksi", onDismiss = { detailTrx = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (printMsg != null) RoxyBanner(printMsg!!, isError = printErr, onDismiss = { printMsg = null })
                RoxyKeyValueRow("Tanggal", Formatters.shortDateTime(trx.createdAt))
                RoxyKeyValueRow("Kasir", trx.cashier?.name ?: "-")
                RoxyKeyValueRow("Pelanggan", trx.customer?.name ?: "Umum")
                RoxyKeyValueRow("Pembayaran", Formatters.paymentLabel(trx.paymentMethod))
                HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 6.dp))
                trx.items.orEmpty().forEach { item ->
                    RoxyKeyValueRow("${item.itemName} x${item.quantity}", Formatters.rupiah(item.totalPrice))
                    val staff = listOfNotNull(item.barber?.name, item.nailTechnician?.name).joinToString(", ")
                    if (staff.isNotBlank()) Text("  Staff: $staff", style = MaterialTheme.typography.bodyMedium)
                }
                HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 6.dp))
                RoxyKeyValueRow("Subtotal", Formatters.rupiah(trx.subtotal))
                if ((trx.discountAmount ?: 0.0) > 0) RoxyKeyValueRow("Diskon", "-${Formatters.rupiah(trx.discountAmount)}", RoxyColors.SuccessText)
                if ((trx.taxAmount ?: 0.0) > 0) RoxyKeyValueRow("Pajak", Formatters.rupiah(trx.taxAmount))
                RoxyKeyValueRow("Total", Formatters.rupiah(trx.totalAmount), RoxyColors.Primary, bold = true)
                Spacer(Modifier.height(12.dp))
                RoxyPrimaryButton(
                    text = "Cetak Ulang Struk",
                    icon = Icons.Rounded.Print,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val addr = repo.sessionStore.printerAddress
                        if (addr.isNullOrBlank()) {
                            printErr = true
                            printMsg = "Pilih printer Bluetooth di menu Profil Saya."
                        } else {
                            scope.launch {
                                val bytes = ThermalPrinterManager.buildTransactionReceipt(trx, repo.sessionStore.getAppSettings()?.appName ?: "Roxy POS")
                                ThermalPrinterManager.printRaw(context, addr, bytes)
                                    .onSuccess { printErr = false; printMsg = "Struk dicetak ulang." }
                                    .onFailure { printErr = true; printMsg = "Gagal cetak: ${it.message}" }
                            }
                        }
                    }
                )
            }
        }
    }

    deleteTarget?.let { target ->
        RoxyConfirmDialog(
            title = "Hapus Transaksi",
            message = "Yakin ingin menghapus ${target.transactionNumber}?",
            confirmText = "Hapus",
            isDanger = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                scope.launch {
                    when (val res = repo.deleteTransaction(target.id)) {
                        is ApiResult.Success -> { isError = false; message = res.message ?: "Transaksi dihapus."; load(page) }
                        is ApiResult.Error -> { isError = true; message = res.message }
                    }
                    deleteTarget = null
                }
            }
        )
    }
}
