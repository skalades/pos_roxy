package id.biz.skalades.roxy.feature.reports

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.hardware.FileDownloader
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.FinanceReportResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun FinanceReportScreen(repo: RoxyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var startDate by remember { mutableStateOf(Formatters.startOfMonthIso()) }
    var endDate by remember { mutableStateOf(Formatters.todayIso()) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<FinanceReportResponseDto?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun load() {
        val s = startDate.trim()
        val e = endDate.trim()
        if (!Formatters.isValidIsoDate(s) || !Formatters.isValidIsoDate(e)) {
            errorMsg = "Format tanggal harus YYYY-MM-DD."
            return
        }
        if (s > e) {
            errorMsg = "Tanggal awal tidak boleh melebihi tanggal akhir."
            return
        }
        startDate = s
        endDate = e
        errorMsg = null
        loading = true
        scope.launch {
            when (val res = repo.financeReport(s, e)) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> errorMsg = res.message
            }
            loading = false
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
                title = "Laporan Keuangan",
                subtitle = "$startDate s/d $endDate",
                trailing = {
                    IconButton(onClick = {
                        val s = startDate.trim()
                        val e = endDate.trim()
                        if (!Formatters.isValidIsoDate(s) || !Formatters.isValidIsoDate(e)) {
                            errorMsg = "Format tanggal harus YYYY-MM-DD sebelum mengunduh PDF."
                            return@IconButton
                        }
                        val url = repo.financePdfUrl(s, e, null)
                        FileDownloader.download(context, url, "Laporan_Keuangan_${s}_${e}.pdf", repo.sessionStore.token)
                    }) { Icon(Icons.Rounded.Download, "Download PDF", tint = RoxyColors.Primary) }
                }
            )
        }
        if (errorMsg != null) item { RoxyBanner(errorMsg!!, true, onDismiss = { errorMsg = null }) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoxyTextField(startDate, { startDate = it }, "Dari", Modifier.weight(1f))
                RoxyTextField(endDate, { endDate = it }, "Sampai", Modifier.weight(1f))
                RoxyPrimaryButton("Filter", onClick = { load() })
            }
        }
        if (loading && data == null) item { RoxyLoadingBox() }
        else data?.let { rep ->
            val s = rep.summary
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoxyKpiCard("Omzet Aktual", Formatters.rupiah(s.actualRevenue), Icons.AutoMirrored.Rounded.TrendingUp, "emerald", Modifier.weight(1f))
                    RoxyKpiCard("Laba Bersih", Formatters.rupiah(s.netProfit), Icons.Rounded.Savings, "teal", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoxyKpiCard("Pengeluaran", Formatters.rupiah(s.totalExpenses), Icons.Rounded.MoneyOff, "rose", Modifier.weight(1f))
                    RoxyKpiCard("Komisi Staff", Formatters.rupiah(s.totalCommissions), Icons.Rounded.AccountBalanceWallet, "blue", Modifier.weight(1f))
                }
            }
            if (rep.revenueTrend.isNotEmpty()) {
                val maxVal = rep.revenueTrend.maxOf { it.total }.coerceAtLeast(1.0)
                item {
                    var chartReady by remember(rep.revenueTrend) { mutableStateOf(false) }
                    LaunchedEffect(rep.revenueTrend) { chartReady = true }
                    RoxyCard {
                        Text("Tren Omzet Harian", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            rep.revenueTrend.takeLast(14).forEachIndexed { idx, pt ->
                                val targetRatio = (pt.total / maxVal).toFloat().coerceIn(0.06f, 1f)
                                val animatedRatio by animateFloatAsState(
                                    targetValue = if (chartReady) targetRatio else 0.04f,
                                    animationSpec = tween(
                                        durationMillis = 520,
                                        delayMillis = idx * 30,
                                        easing = FastOutSlowInEasing
                                    ),
                                    label = "bar_$idx"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(animatedRatio)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(RoxyColors.Primary)
                                )
                            }
                        }
                    }
                }
            }
            if (rep.paymentMethods.isNotEmpty()) {
                item {
                    RoxyCard {
                        Text("Distribusi Pembayaran", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        rep.paymentMethods.forEach { pm ->
                            RoxyKeyValueRow("${Formatters.paymentLabel(pm.paymentMethod)} (${pm.count}x)", Formatters.rupiah(pm.total))
                        }
                    }
                }
            }
            if (rep.topItems.isNotEmpty()) {
                item {
                    RoxyCard {
                        Text("Item Terlaris", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        rep.topItems.forEach { item ->
                            RoxyKeyValueRow("${item.itemName} (${item.qty}x)", Formatters.rupiah(item.total), RoxyColors.Primary)
                        }
                    }
                }
            }
            if (rep.attendanceStats.totalLateCount > 0) {
                item {
                    RoxyCard {
                        Text("Monitoring Keterlambatan", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        RoxyKeyValueRow("Total Staff Telat", "${rep.attendanceStats.totalLateStaff} orang")
                        RoxyKeyValueRow("Total Potongan", Formatters.rupiah(rep.attendanceStats.totalDeduction), RoxyColors.DangerText)
                        rep.attendanceStats.staffDetails.take(5).forEach { st ->
                            RoxyKeyValueRow("${st.name} (${st.lateCount}x / ${st.lateMinutes}m)", Formatters.rupiah(st.deduction))
                        }
                    }
                }
            }
        }
    }
}
