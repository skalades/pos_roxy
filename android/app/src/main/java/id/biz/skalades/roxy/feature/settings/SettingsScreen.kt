package id.biz.skalades.roxy.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.PromotionDto
import id.biz.skalades.roxy.data.model.SettingsResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("branding") }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<SettingsResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var showPromoForm by remember { mutableStateOf(false) }
    var editPromo by remember { mutableStateOf<PromotionDto?>(null) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.settings()) {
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
        item { RoxyPageHeader("Pengaturan Sistem", "Branding, Loyalitas & Promosi") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tab == "branding", { tab = "branding" }, { Text("Branding") })
                FilterChip(tab == "loyalty", { tab = "loyalty" }, { Text("Loyalitas") })
                FilterChip(tab == "promo", { tab = "promo" }, { Text("Promosi") })
            }
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        if (loading && data == null) item { RoxyLoadingBox() }
        else data?.let { d ->
            when (tab) {
                "branding" -> item {
                    var appName by remember(d) { mutableStateOf(d.settings["app_name"] ?: "Roxy POS") }
                    var website by remember(d) { mutableStateOf(d.settings["app_website"] ?: "") }
                    var instagram by remember(d) { mutableStateOf(d.settings["app_instagram"] ?: "") }
                    var whatsapp by remember(d) { mutableStateOf(d.settings["app_whatsapp"] ?: "") }
                    var saving by remember { mutableStateOf(false) }
                    RoxyCard {
                        RoxyTextField(appName, { appName = it }, "Nama Aplikasi")
                        Spacer(Modifier.height(8.dp))
                        RoxyTextField(website, { website = it }, "Website")
                        Spacer(Modifier.height(8.dp))
                        RoxyTextField(instagram, { instagram = it }, "Instagram")
                        Spacer(Modifier.height(8.dp))
                        RoxyTextField(whatsapp, { whatsapp = it }, "WhatsApp", keyboardType = KeyboardType.Phone)
                        Spacer(Modifier.height(14.dp))
                        RoxyPrimaryButton("Simpan Branding", loading = saving, modifier = Modifier.fillMaxWidth(), onClick = {
                            saving = true
                            scope.launch {
                                val body = mapOf("app_name" to appName, "app_website" to website, "app_instagram" to instagram, "app_whatsapp" to whatsapp)
                                when (val res = repo.updateBranding(body)) {
                                    is ApiResult.Success -> { isError = false; message = res.message; load() }
                                    is ApiResult.Error -> { isError = true; message = res.message }
                                }
                                saving = false
                            }
                        })
                    }
                }
                "loyalty" -> item {
                    var rate by remember(d) { mutableStateOf(d.settings["member_discount_rate"] ?: "0") }
                    var saving by remember { mutableStateOf(false) }
                    RoxyCard {
                        RoxyTextField(rate, { rate = it }, "Diskon Member Otomatis (%)", keyboardType = KeyboardType.Decimal)
                        Spacer(Modifier.height(14.dp))
                        RoxyPrimaryButton("Simpan Loyalitas", loading = saving, modifier = Modifier.fillMaxWidth(), onClick = {
                            saving = true
                            scope.launch {
                                when (val res = repo.updateLoyalty(rate.toDoubleOrNull() ?: 0.0)) {
                                    is ApiResult.Success -> { isError = false; message = res.message; load() }
                                    is ApiResult.Error -> { isError = true; message = res.message }
                                }
                                saving = false
                            }
                        })
                    }
                }
                "promo" -> {
                    item {
                        RoxyPrimaryButton("Tambah Promosi", icon = Icons.Rounded.Add, modifier = Modifier.fillMaxWidth(), onClick = { editPromo = null; showPromoForm = true })
                    }
                    items(d.promotions, key = { it.id }) { p ->
                        RoxyCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${if (p.discountType == "percentage") "${p.discountValue}%" else "Rp ${p.discountValue.toLong()}"} · ${p.branch?.name ?: "Semua Cabang"}", style = MaterialTheme.typography.bodyMedium)
                                    RoxyStatusBadge(if (p.isActive) "Aktif" else "Nonaktif", if (p.isActive) "emerald" else "slate")
                                }
                                IconButton(onClick = { editPromo = p; showPromoForm = true }) { Icon(Icons.Rounded.Edit, null, tint = RoxyColors.Primary) }
                                IconButton(onClick = {
                                    scope.launch {
                                        when (val res = repo.deletePromotion(p.id)) {
                                            is ApiResult.Success -> { isError = false; message = res.message; load() }
                                            is ApiResult.Error -> { isError = true; message = res.message }
                                        }
                                    }
                                }) { Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPromoForm) {
        var name by remember(editPromo) { mutableStateOf(editPromo?.name ?: "") }
        var type by remember(editPromo) { mutableStateOf(editPromo?.discountType ?: "percentage") }
        var value by remember(editPromo) { mutableStateOf(editPromo?.discountValue?.toString() ?: "") }
        var start by remember(editPromo) { mutableStateOf(editPromo?.startDate?.take(10) ?: "2026-12-01") }
        var end by remember(editPromo) { mutableStateOf(editPromo?.endDate?.take(10) ?: "2026-12-31") }
        var active by remember(editPromo) { mutableStateOf(editPromo?.isActive ?: true) }

        RoxyCenteredDialog(if (editPromo == null) "Tambah Promosi" else "Edit Promosi", { showPromoForm = false }) {
            RoxyTextField(name, { name = it }, "Nama Promosi")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(type == "percentage", { type = "percentage" }, { Text("Persen") })
                FilterChip(type == "fixed", { type = "fixed" }, { Text("Nominal") })
            }
            Spacer(Modifier.height(8.dp))
            if (type == "fixed") {
                RoxyCurrencyField(value.filter { it.isDigit() }, { value = it }, "Nominal Diskon")
            } else {
                RoxyTextField(value, { value = it }, "Nilai Diskon (%)", keyboardType = KeyboardType.Decimal)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoxyTextField(start, { start = it }, "Mulai", Modifier.weight(1f))
                RoxyTextField(end, { end = it }, "Selesai", Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Aktif", Modifier.weight(1f)); Switch(active, { active = it }) }
            Spacer(Modifier.height(10.dp))
            RoxyPrimaryButton("Simpan Promosi", modifier = Modifier.fillMaxWidth(), onClick = {
                scope.launch {
                    val body = mapOf("name" to name.trim(), "discount_type" to type, "discount_value" to (value.toDoubleOrNull() ?: 0.0), "start_date" to start, "end_date" to end, "is_active" to active)
                    when (val res = repo.savePromotion(editPromo?.id, body)) {
                        is ApiResult.Success -> { isError = false; message = res.message; showPromoForm = false; load() }
                        is ApiResult.Error -> { isError = true; message = res.message }
                    }
                }
            })
        }
    }
}
