package id.biz.skalades.roxy.feature.shifts

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.printer.ThermalPrinterManager
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.ShiftIndexResponseDto
import id.biz.skalades.roxy.data.model.ShiftReportDataDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun ShiftsScreen(
    repo: RoxyRepository,
    onOpenPos: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }

    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<ShiftIndexResponseDto?>(null) }

    var openingAmount by remember { mutableStateOf("") }
    var openingNotes by remember { mutableStateOf("") }
    var showCloseDialog by remember { mutableStateOf(false) }
    var closingAmount by remember { mutableStateOf("") }
    var closingNotes by remember { mutableStateOf("") }
    var lastReport by remember { mutableStateOf<ShiftReportDataDto?>(null) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.shifts()) {
                is ApiResult.Success -> {
                    data = res.data
                    lastReport = res.data.lastClosedData
                }
                is ApiResult.Error -> {
                    isError = true
                    message = res.message
                }
            }
            loading = false
        }
    }

    fun printShift(report: ShiftReportDataDto) {
        val addr = repo.sessionStore.printerAddress
        if (addr.isNullOrBlank()) {
            isError = true
            message = "Belum ada printer Bluetooth dipilih. Atur di menu Profil Saya."
            return
        }
        scope.launch {
            val appName = repo.sessionStore.getAppSettings()?.appName ?: "Roxy POS"
            val bytes = ThermalPrinterManager.buildShiftReport(report, appName)
            ThermalPrinterManager.printRaw(context, addr, bytes)
                .onSuccess {
                    isError = false
                    message = "Laporan shift berhasil dikirim ke printer."
                }
                .onFailure {
                    isError = true
                    message = "Gagal mencetak: ${it.message}"
                }
        }
    }

    LaunchedEffect(Unit) { load() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "Shift Kasir",
                subtitle = "Buka/tutup laci kas & rekap harian",
                trailing = {
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Rounded.Refresh, null, tint = RoxyColors.Primary)
                    }
                }
            )
        }

        if (message != null) {
            item { RoxyBanner(message!!, isError = isError, onDismiss = { message = null }) }
        }

        if (loading && data == null) {
            item { RoxyLoadingBox() }
        } else {
            val active = data?.currentShift
            if (active == null) {
                item {
                    RoxyCard {
                        Text("Buka Shift Baru", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(4.dp))
                        Text("Masukkan modal awal uang tunai di laci kasir.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        RoxyCurrencyField(
                            value = openingAmount,
                            onValueChange = { openingAmount = it },
                            label = "Modal Awal"
                        )
                        Spacer(Modifier.height(10.dp))
                        RoxyTextField(
                            value = openingNotes,
                            onValueChange = { openingNotes = it },
                            label = "Catatan (opsional)",
                            singleLine = false
                        )
                        Spacer(Modifier.height(14.dp))
                        RoxyPrimaryButton(
                            text = "Buka Shift Sekarang",
                            icon = Icons.Rounded.LockOpen,
                            loading = submitting,
                            enabled = openingAmount.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                submitting = true
                                scope.launch {
                                    when (val res = repo.openShift(openingAmount.toDoubleOrNull() ?: 0.0, openingNotes.ifBlank { null })) {
                                        is ApiResult.Success -> {
                                            isError = false
                                            message = res.message ?: "Shift berhasil dibuka."
                                            openingAmount = ""
                                            openingNotes = ""
                                            load()
                                        }
                                        is ApiResult.Error -> {
                                            isError = true
                                            message = res.message
                                        }
                                    }
                                    submitting = false
                                }
                            }
                        )
                    }
                }

                lastReport?.let { rep ->
                    item {
                        RoxyCard {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Shift Terakhir Ditutup", style = MaterialTheme.typography.titleMedium)
                                RoxyStatusBadge("Closed", "slate")
                            }
                            Spacer(Modifier.height(8.dp))
                            RoxyKeyValueRow("Tutup", Formatters.shortDateTime(rep.closedAt))
                            RoxyKeyValueRow("Modal Awal", Formatters.rupiah(rep.openingBalance))
                            RoxyKeyValueRow("Penjualan Tunai", Formatters.rupiah(rep.cashSales))
                            RoxyKeyValueRow("Pengeluaran", Formatters.rupiah(rep.cashExpenses), RoxyColors.DangerText)
                            RoxyKeyValueRow("Seharusnya", Formatters.rupiah(rep.expectedBalance), bold = true)
                            RoxyKeyValueRow("Saldo Aktual", Formatters.rupiah(rep.closingBalance), bold = true)
                            RoxyKeyValueRow(
                                "Selisih",
                                Formatters.rupiah(rep.difference),
                                if (rep.difference < 0) RoxyColors.DangerText else RoxyColors.SuccessText,
                                bold = true
                            )
                            Spacer(Modifier.height(10.dp))
                            RoxySecondaryButton(
                                text = "Cetak Ulang Laporan",
                                icon = Icons.Rounded.Print,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { printShift(rep) }
                            )
                        }
                    }
                }
            } else {
                val d = data!!
                item {
                    RoxyCard(containerColor = RoxyColors.Ink, borderColor = RoxyColors.Ink) {
                        RoxyStatusBadge("Shift Aktif", "emerald")
                        Spacer(Modifier.height(8.dp))
                        Text("Dibuka ${Formatters.shortDateTime(active.openedAt)}", color = androidx.compose.ui.graphics.Color(0xFFCBD5E1), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoxyPrimaryButton(
                                text = "Buka POS",
                                icon = Icons.Rounded.ShoppingBag,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenPos
                            )
                            RoxyPrimaryButton(
                                text = "Tutup Shift",
                                icon = Icons.Rounded.Lock,
                                containerColor = RoxyColors.DangerSolid,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    closingAmount = d.expectedBalance.coerceAtLeast(0.0).toLong().toString()
                                    showCloseDialog = true
                                }
                            )
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RoxyKpiCard("Modal Awal", Formatters.rupiah(active.openingBalance), Icons.Rounded.AccountBalanceWallet, "blue", Modifier.weight(1f))
                        RoxyKpiCard("Seharusnya", Formatters.rupiah(d.expectedBalance), Icons.Rounded.Savings, "teal", Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RoxyKpiCard("Tunai Masuk", Formatters.rupiah(d.cashSales), Icons.Rounded.Payments, "emerald", Modifier.weight(1f))
                        RoxyKpiCard("Pengeluaran", Formatters.rupiah(d.cashExpenses), Icons.Rounded.MoneyOff, "rose", Modifier.weight(1f))
                    }
                }

                if (d.paymentSummary.isNotEmpty()) {
                    item {
                        RoxyCard {
                            Text("Metode Pembayaran", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            d.paymentSummary.forEach { (method, total) ->
                                RoxyKeyValueRow(Formatters.paymentLabel(method), Formatters.rupiah(total))
                            }
                        }
                    }
                }

                item {
                    RoxyCard {
                        Text("Ringkasan Penjualan", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        RoxyKeyValueRow("Total Layanan", Formatters.rupiah(d.servicesTotal))
                        RoxyKeyValueRow("Total Produk", Formatters.rupiah(d.productsTotal))
                        RoxyKeyValueRow("Total Diskon", Formatters.rupiah(d.totalDiscount), RoxyColors.WarningText)
                    }
                }

                if (d.barberCommissions.isNotEmpty()) {
                    item {
                        RoxyCard {
                            Text("Komisi Staff Shift Ini", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            d.barberCommissions.forEach { c ->
                                RoxyKeyValueRow(c.name ?: "-", Formatters.rupiah(c.total), RoxyColors.Primary)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCloseDialog) {
        var modalError by remember { mutableStateOf<String?>(null) }
        RoxyCenteredDialog(title = "Tutup Shift Kasir", onDismiss = { showCloseDialog = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyKeyValueRow("Saldo Seharusnya", Formatters.rupiah(data?.expectedBalance), bold = true)
                Spacer(Modifier.height(10.dp))
                RoxyCurrencyField(
                    value = closingAmount,
                    onValueChange = { closingAmount = it },
                    label = "Uang Aktual di Laci"
                )
                val diff = (closingAmount.toDoubleOrNull() ?: 0.0) - (data?.expectedBalance ?: 0.0)
                Spacer(Modifier.height(6.dp))
                RoxyKeyValueRow(
                    "Selisih",
                    Formatters.rupiah(diff),
                    if (diff < 0) RoxyColors.DangerText else RoxyColors.SuccessText,
                    bold = true
                )
                Spacer(Modifier.height(10.dp))
                RoxyTextField(
                    value = closingNotes,
                    onValueChange = { closingNotes = it },
                    label = "Catatan Penutupan (opsional)",
                    singleLine = false
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxySecondaryButton("Batal", modifier = Modifier.weight(1f), onClick = { showCloseDialog = false })
                    RoxyPrimaryButton(
                        text = "Konfirmasi Tutup",
                        containerColor = RoxyColors.DangerSolid,
                        loading = submitting,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            modalError = null
                            submitting = true
                            scope.launch {
                                when (val res = repo.closeShift(closingAmount.toDoubleOrNull() ?: 0.0, closingNotes.ifBlank { null })) {
                                    is ApiResult.Success -> {
                                        isError = false
                                        message = res.message ?: "Shift berhasil ditutup."
                                        showCloseDialog = false
                                        closingNotes = ""
                                        val reportMap = res.data["report"]
                                        if (reportMap != null) {
                                            lastReport = runCatching {
                                                gson.fromJson(gson.toJson(reportMap), ShiftReportDataDto::class.java)
                                            }.getOrNull()
                                        }
                                        load()
                                    }
                                    is ApiResult.Error -> {
                                        modalError = res.message
                                    }
                                }
                                submitting = false
                            }
                        }
                    )
                }
            }
        }
    }
}
