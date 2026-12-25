package id.biz.skalades.roxy.feature.reports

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
import id.biz.skalades.roxy.data.model.ShiftDetailResponseDto
import id.biz.skalades.roxy.data.model.ShiftReportsResponseDto
import id.biz.skalades.roxy.data.model.UserDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun ShiftReportsScreen(repo: RoxyRepository, user: UserDto) {
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<ShiftReportsResponseDto?>(null) }
    var detail by remember { mutableStateOf<ShiftDetailResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun load(p: Int = page) {
        page = p
        loading = true
        scope.launch {
            when (val res = repo.shiftReports(page = p)) {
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
                title = "Laporan Shift",
                subtitle = "Monitoring aktivitas laci kasir",
                trailing = { IconButton(onClick = { load(page) }) { Icon(Icons.Rounded.Refresh, null, tint = RoxyColors.Primary) } }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        val list = data?.items.orEmpty()
        if (loading && list.isEmpty()) item { RoxyLoadingBox() }
        else if (list.isEmpty()) item { RoxyEmptyState(Icons.Rounded.Store, "Belum ada laporan shift") }
        else {
            items(list, key = { it.id }) { s ->
                RoxyCard(onClick = {
                    scope.launch {
                        when (val res = repo.shiftReportDetail(s.id)) {
                            is ApiResult.Success -> detail = res.data
                            is ApiResult.Error -> { isError = true; message = res.message }
                        }
                    }
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${s.user?.name ?: "-"} · ${s.branch?.name ?: "-"}", style = MaterialTheme.typography.titleMedium)
                            Text("Buka: ${Formatters.shortDateTime(s.openedAt)}", style = MaterialTheme.typography.bodyMedium)
                        }
                        RoxyStatusBadge(s.status.uppercase(), if (s.status == "open") "emerald" else "slate")
                    }
                    Spacer(Modifier.height(6.dp))
                    RoxyKeyValueRow("Saldo Aktual", Formatters.rupiah(s.closingBalance ?: s.openingBalance))
                    if (s.difference != null) {
                        RoxyKeyValueRow(
                            "Selisih",
                            Formatters.rupiah(s.difference),
                            if (s.difference < 0) RoxyColors.DangerText else RoxyColors.SuccessText,
                            bold = true
                        )
                    }
                }
            }
            data?.meta?.let { m -> item { RoxyPaginationBar(m.currentPage, m.lastPage, m.total) { load(it) } } }
        }
    }

    detail?.let { d ->
        var newClosing by remember(d.shift.id) { mutableStateOf((d.shift.closingBalance ?: d.expectedBalance).coerceAtLeast(0.0).toLong().toString()) }
        var note by remember(d.shift.id) { mutableStateOf("") }
        var saving by remember(d.shift.id) { mutableStateOf(false) }
        var modalError by remember(d.shift.id) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog("Detail Shift #${d.shift.id}", { detail = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyKeyValueRow("Kasir", d.shift.user?.name ?: "-")
                RoxyKeyValueRow("Cabang", d.shift.branch?.name ?: "-")
                RoxyKeyValueRow("Modal Awal", Formatters.rupiah(d.shift.openingBalance))
                RoxyKeyValueRow("Penjualan Tunai", Formatters.rupiah(d.cashSales))
                RoxyKeyValueRow("Pengeluaran", Formatters.rupiah(d.cashExpenses), RoxyColors.DangerText)
                RoxyKeyValueRow("Seharusnya", Formatters.rupiah(d.expectedBalance), bold = true)
                RoxyKeyValueRow("Saldo Aktual", Formatters.rupiah(d.shift.closingBalance), bold = true)
                if (user.role == "super_admin" && d.shift.status == "closed") {
                    HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 8.dp))
                    Text("KOREKSI SALDO (SUPER ADMIN)", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    RoxyCurrencyField(newClosing, { newClosing = it }, "Saldo Laci Koreksi")
                    Spacer(Modifier.height(6.dp))
                    RoxyTextField(note, { note = it }, "Alasan Koreksi")
                    Spacer(Modifier.height(8.dp))
                    RoxyPrimaryButton("Simpan Koreksi", loading = saving, modifier = Modifier.fillMaxWidth(), onClick = {
                        modalError = null
                        saving = true
                        scope.launch {
                            when (val res = repo.correctShift(d.shift.id, newClosing.toDoubleOrNull() ?: 0.0, note.ifBlank { null })) {
                                is ApiResult.Success -> { isError = false; message = res.message; detail = null; load(page) }
                                is ApiResult.Error -> { modalError = res.message }
                            }
                            saving = false
                        }
                    })
                }
            }
        }
    }
}
