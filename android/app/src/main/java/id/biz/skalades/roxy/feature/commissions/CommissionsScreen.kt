package id.biz.skalades.roxy.feature.commissions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.CommissionSummaryDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun CommissionsScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("today") }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var summary by remember { mutableStateOf(CommissionSummaryDto()) }

    fun load(f: String = filter) {
        filter = f
        loading = true
        scope.launch {
            when (val res = repo.myCommissions(f)) {
                is ApiResult.Success -> summary = res.data.summary
                is ApiResult.Error -> errorMsg = res.message
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load("today") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { RoxyPageHeader("Riwayat Komisi", "Ringkasan jasa & pendapatan Anda") }
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("today" to "Hari Ini", "this_week" to "Minggu Ini", "this_month" to "Bulan Ini", "last_month" to "Bulan Lalu").forEach { (k, label) ->
                    FilterChip(selected = filter == k, onClick = { load(k) }, label = { Text(label) })
                }
            }
        }
        if (errorMsg != null) item { RoxyBanner(errorMsg!!, true, onDismiss = { errorMsg = null }) }
        if (loading) {
            item { RoxyLoadingBox() }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoxyKpiCard("Total Komisi", Formatters.rupiah(summary.totalCommission), Icons.Rounded.AccountBalanceWallet, "teal", Modifier.weight(1f))
                    RoxyKpiCard("Layanan", "${summary.totalServices}", Icons.Rounded.ContentCut, "emerald", Modifier.weight(1f))
                }
            }
            if (summary.dailyBreakdown.isEmpty()) {
                item { RoxyEmptyState(Icons.Rounded.History, "Belum ada komisi", "Belum ada layanan selesai pada periode ini.") }
            } else {
                items(summary.dailyBreakdown, key = { it.date }) { day ->
                    RoxyCard {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(day.formattedDate, style = MaterialTheme.typography.titleMedium)
                            RoxyStatusBadge(Formatters.rupiah(day.totalCommission), "emerald")
                        }
                        Text("${day.totalServices} layanan", style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 8.dp))
                        day.items.forEach { it ->
                            RoxyKeyValueRow("${it.time} · ${it.serviceName} x${it.quantity}", Formatters.rupiah(it.commission), RoxyColors.Primary)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
