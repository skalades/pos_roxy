package id.biz.skalades.roxy.feature.payroll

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.hardware.FileDownloader
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.PayrollDetailResponseDto
import id.biz.skalades.roxy.data.model.PayrollIndexResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun PayrollScreen(repo: RoxyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf(Formatters.currentYearMonth()) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<PayrollIndexResponseDto?>(null) }
    var detail by remember { mutableStateOf<PayrollDetailResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun load() {
        if (!Formatters.isValidYearMonth(period.trim())) {
            isError = true
            message = "Format periode harus YYYY-MM (contoh: 2026-12)."
            return
        }
        val cleanPeriod = period.trim()
        period = cleanPeriod
        loading = true
        scope.launch {
            when (val res = repo.payroll(period = cleanPeriod)) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val rows = data?.payrollData.orEmpty()
    val totalNet = rows.sumOf { it.netSalary }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "HR & Payroll",
                subtitle = "Periode $period",
                trailing = {
                    IconButton(onClick = {
                        if (!Formatters.isValidYearMonth(period.trim())) {
                            isError = true
                            message = "Format periode harus YYYY-MM."
                            return@IconButton
                        }
                        val startDate = Formatters.startOfMonthIso(period.trim())
                        val endDate = Formatters.endOfMonthIso(period.trim())
                        val url = repo.payrollPdfUrl(startDate, endDate, null)
                        FileDownloader.download(context, url, "Payroll_${period.trim()}.pdf", repo.sessionStore.token)
                    }) { Icon(Icons.Rounded.Download, "Download PDF", tint = RoxyColors.Primary) }
                }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoxyTextField(period, { period = it }, "Periode (YYYY-MM)", Modifier.weight(1f), placeholder = "2026-12")
                RoxyPrimaryButton("Muat", onClick = { load() })
            }
        }
        item {
            RoxyKpiCard("Total Gaji Bersih", Formatters.rupiah(totalNet), Icons.Rounded.Wallet, "teal", subtitle = "${rows.size} staff")
        }
        if (loading && rows.isEmpty()) item { RoxyLoadingBox() }
        else if (rows.isEmpty()) item { RoxyEmptyState(Icons.Rounded.Wallet, "Belum ada data payroll") }
        else {
            items(rows, key = { it.userId }) { row ->
                RoxyCard(onClick = {
                    if (!Formatters.isValidYearMonth(period.trim())) {
                        isError = true
                        message = "Format periode harus YYYY-MM."
                        return@RoxyCard
                    }
                    val startDate = Formatters.startOfMonthIso(period.trim())
                    val endDate = Formatters.endOfMonthIso(period.trim())
                    scope.launch {
                        when (val res = repo.payrollDetail(row.userId, startDate, endDate)) {
                            is ApiResult.Success -> detail = res.data
                            is ApiResult.Error -> { isError = true; message = res.message }
                        }
                    }
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(row.name, style = MaterialTheme.typography.titleMedium)
                            Text("${Formatters.roleLabel(row.role)} · ${row.branchName ?: "-"}", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            Formatters.rupiah(row.netSalary),
                            style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoxyStatusBadge("Komisi: ${Formatters.rupiah(row.totalCommission.takeIf { it > 0 } ?: row.commissionAmount)}", "emerald")
                        if (row.lateCount > 0) RoxyStatusBadge("Telat ${row.lateCount}x", "rose")
                    }
                }
            }
        }
    }

    detail?.let { d ->
        val p = d.payroll
        var saving by remember(p?.userId) { mutableStateOf(false) }
        var modalError by remember(p?.userId) { mutableStateOf<String?>(null) }

        RoxyCenteredDialog("Slip Gaji · ${p?.name ?: "-"}", { detail = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyKeyValueRow("Gaji Pokok", Formatters.rupiah(p?.baseSalary))
                RoxyKeyValueRow("Total Komisi", Formatters.rupiah(p?.totalCommission?.takeIf { it > 0 } ?: p?.commissionAmount), RoxyColors.SuccessText)
                RoxyKeyValueRow("Potongan (${p?.lateCount ?: 0} telat / ${p?.absentCount ?: 0} alpha)", "-${Formatters.rupiah(p?.totalDeduction)}", RoxyColors.DangerText)
                HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 8.dp))
                RoxyKeyValueRow("Gaji Bersih", Formatters.rupiah(p?.netSalary), RoxyColors.Primary, bold = true)
                Spacer(Modifier.height(14.dp))
                RoxyPrimaryButton("Proses / Simpan Payroll", icon = Icons.Rounded.CheckCircle, loading = saving, modifier = Modifier.fillMaxWidth(), onClick = {
                    val uid = p?.userId ?: return@RoxyPrimaryButton
                    modalError = null
                    saving = true
                    scope.launch {
                        when (val res = repo.generatePayroll(uid, period.trim())) {
                            is ApiResult.Success -> { isError = false; message = res.message; detail = null; load() }
                            is ApiResult.Error -> { modalError = res.message }
                        }
                        saving = false
                    }
                })
            }
        }
    }
}
