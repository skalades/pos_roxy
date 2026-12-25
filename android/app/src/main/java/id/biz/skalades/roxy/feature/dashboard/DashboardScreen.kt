package id.biz.skalades.roxy.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.DashboardResponseDto
import id.biz.skalades.roxy.data.model.NavItemDto
import id.biz.skalades.roxy.data.model.UserDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    repo: RoxyRepository,
    user: UserDto,
    onNavigate: (String) -> Unit,
    onNavUpdated: (List<NavItemDto>) -> Unit
) {
    val scope = rememberCoroutineScope()
    var period by remember { mutableStateOf("today") }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var dashboard by remember { mutableStateOf<DashboardResponseDto?>(null) }

    fun load(selectedPeriod: String = period) {
        period = selectedPeriod
        loading = true
        errorMsg = null
        scope.launch {
            when (val res = repo.dashboard(selectedPeriod)) {
                is ApiResult.Success -> {
                    dashboard = res.data
                    repo.sessionStore.saveNavigation(res.data.navigation)
                    repo.sessionStore.saveAppSettings(res.data.appSettings)
                    onNavUpdated(res.data.navigation)
                }
                is ApiResult.Error -> errorMsg = res.message
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load("today") }

    val periods = listOf(
        "today" to "Hari Ini",
        "this_week" to "Minggu Ini",
        "this_month" to "Bulan Ini"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RoxyPageHeader(
                title = dashboard?.config?.title ?: "Dashboard",
                subtitle = "${user.name} · ${Formatters.roleLabel(user.role)}${user.branch?.name?.let { " · $it" } ?: ""}",
                trailing = {
                    IconButton(onClick = { load() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang", tint = RoxyColors.Primary)
                    }
                }
            )
        }

        // Period Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                periods.forEach { (key, label) ->
                    FilterChip(
                        selected = period == key,
                        onClick = { load(key) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = RoxyColors.Primary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (errorMsg != null) {
            item { RoxyBanner(errorMsg!!, isError = true, onDismiss = { errorMsg = null }) }
        }

        if (loading && dashboard == null) {
            item { RoxyLoadingBox() }
        } else {
            val cfg = dashboard?.config

            // Active Shift Banner (Cashier / Staff with shift)
            if (user.role == "cashier") {
                item {
                    val activeShift = cfg?.activeShift
                    RoxyCard(
                        containerColor = if (activeShift != null) RoxyColors.Ink else RoxyColors.WarningBg,
                        borderColor = if (activeShift != null) RoxyColors.Ink else RoxyColors.WarningBorder
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (activeShift != null) RoxyColors.Primary else RoxyColors.WarningText),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Store, null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (activeShift != null) "Shift Kasir Aktif" else "Shift Belum Dibuka",
                                    color = if (activeShift != null) Color.White else RoxyColors.WarningText,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    if (activeShift != null) "Modal awal ${Formatters.rupiah(activeShift.openingBalance)}"
                                    else "Buka shift terlebih dahulu untuk mulai transaksi POS",
                                    color = if (activeShift != null) Color(0xFFCBD5E1) else RoxyColors.WarningText,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoxyPrimaryButton(
                                text = if (activeShift != null) "Buka POS" else "Buka Shift",
                                icon = if (activeShift != null) Icons.Rounded.ShoppingBag else Icons.Rounded.LockOpen,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(if (activeShift != null) "pos" else "shifts") }
                            )
                            if (activeShift != null) {
                                RoxySecondaryButton(
                                    text = "Kelola Shift",
                                    onClick = { onNavigate("shifts") }
                                )
                            }
                        }
                    }
                }
            }

            // KPI Stats Grid
            val stats = cfg?.stats.orEmpty()
            if (stats.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        stats.chunked(2).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowItems.forEach { stat ->
                                    RoxyKpiCard(
                                        title = stat.title,
                                        value = stat.value,
                                        icon = RoxyIcons.fromName(stat.icon),
                                        colorKey = stat.color,
                                        subtitle = cfg?.filters?.formattedRange,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Super Admin Branch Summaries
            val branchSummaries = cfg?.branchSummaries.orEmpty()
            if (branchSummaries.isNotEmpty()) {
                item {
                    Text(
                        "RINGKASAN CABANG HARI INI",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                branchSummaries.forEach { b ->
                    item(key = "branch_${b.id}") {
                        RoxyCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${b.customers} pelanggan selesai", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    b.revenue,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = RoxyColors.Primary,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RoxyStatusBadge("Tepat Waktu: ${b.ontime}", "emerald")
                                RoxyStatusBadge("Terlambat: ${b.late}", if (b.late > 0) "rose" else "slate")
                            }
                            if (b.lateNames.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Telat: ${b.lateNames.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RoxyColors.DangerText
                                )
                            }
                        }
                    }
                }
            }

            // Quick Module Grid
            val navCards = dashboard?.navigation.orEmpty().ifEmpty { cfg?.navCards.orEmpty() }
            if (navCards.isNotEmpty()) {
                item {
                    Text(
                        "MENU CEPAT",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                navCards.chunked(2).forEach { pair ->
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { item ->
                                val (fg, bg) = semanticColorPair(item.color)
                                RoxyCard(
                                    modifier = Modifier.weight(1f),
                                    padding = PaddingValues(14.dp),
                                    onClick = { onNavigate(item.key) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(RoxyIcons.fromName(item.icon), null, tint = fg, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.description, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
