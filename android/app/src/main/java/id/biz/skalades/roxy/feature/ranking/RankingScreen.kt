package id.biz.skalades.roxy.feature.ranking

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.RankingResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RankingScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("barbers") }
    var search by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<RankingResponseDto?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(p: Int = page, debounced: Boolean = false) {
        page = p
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.ranking(search = search.ifBlank { null }, page = p)) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> errorMsg = res.message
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
        item { RoxyPageHeader("Peringkat", "Top performa bisnis & loyalitas") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("barbers" to "Top Barber", "customers" to "Pelanggan Loyal", "services" to "Layanan Favorit", "products" to "Produk Favorit", "all" to "Semua Pelanggan").forEach { (k, label) ->
                    FilterChip(tab == k, { tab = k }, { Text(label) })
                }
            }
        }
        if (errorMsg != null) item { RoxyBanner(errorMsg!!, true, onDismiss = { errorMsg = null }) }
        if (tab == "all") {
            item { RoxySearchField(search, { search = it; load(1, debounced = true) }, "Cari nama / HP pelanggan...", onSearch = { load(1) }) }
        }
        if (loading && data == null) item { RoxyLoadingBox() }
        else {
            val r = data?.rankings
            when (tab) {
                "barbers" -> itemsIndexed(r?.barbers.orEmpty()) { i, b ->
                    RoxyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoxyStatusBadge("#${i + 1}", if (i < 3) "amber" else "slate")
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(b.name, style = MaterialTheme.typography.titleMedium)
                                Text("${b.totalCount} layanan", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(Formatters.rupiah(b.totalCommission), style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                        }
                    }
                }
                "customers" -> itemsIndexed(r?.customers.orEmpty()) { i, c ->
                    RoxyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoxyStatusBadge("#${i + 1}", if (i < 3) "amber" else "slate")
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                Text("${c.phone ?: "-"} · ${c.transactionsCount} kunjungan", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(Formatters.rupiah(c.transactionsSumTotalAmount), style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                        }
                    }
                }
                "services" -> itemsIndexed(r?.services.orEmpty()) { i, s ->
                    RoxyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoxyStatusBadge("#${i + 1}", if (i < 3) "amber" else "slate")
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.itemName, style = MaterialTheme.typography.titleMedium)
                                Text("${s.totalSold}x terjual", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(Formatters.rupiah(s.totalRevenue), style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                        }
                    }
                }
                "products" -> itemsIndexed(r?.products.orEmpty()) { i, p ->
                    RoxyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoxyStatusBadge("#${i + 1}", if (i < 3) "amber" else "slate")
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.itemName, style = MaterialTheme.typography.titleMedium)
                                Text("${p.totalSold}x terjual", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(Formatters.rupiah(p.totalRevenue), style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"))
                        }
                    }
                }
                "all" -> {
                    val cPage = data?.customers
                    itemsIndexed(cPage?.items.orEmpty()) { _, c ->
                        RoxyCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${c.phone ?: "-"} · ${c.branch?.name ?: "-"}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    RoxyStatusBadge("${c.transactionsCount}x", "teal")
                                    Text(Formatters.rupiah(c.transactionsSumTotalAmount), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    cPage?.meta?.let { m -> item { RoxyPaginationBar(m.currentPage, m.lastPage, m.total) { load(it) } } }
                }
            }
        }
    }
}
