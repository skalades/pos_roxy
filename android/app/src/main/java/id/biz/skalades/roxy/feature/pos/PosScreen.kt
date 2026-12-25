package id.biz.skalades.roxy.feature.pos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.printer.ThermalPrinterManager
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.*
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.ceil

@Composable
fun PosScreen(
    repo: RoxyRepository,
    onGoToShift: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var shiftClosed by remember { mutableStateOf(false) }
    var initData by remember { mutableStateOf<PosInitResponseDto?>(null) }
    var products by remember { mutableStateOf<List<ProductDto>>(emptyList()) }
    var customers by remember { mutableStateOf<List<CustomerDto>>(emptyList()) }

    var activeTab by remember { mutableStateOf("service") } // service | product
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var search by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    var productJob by remember { mutableStateOf<Job?>(null) }
    var customerJob by remember { mutableStateOf<Job?>(null) }

    // Cart & Checkout State
    var cart by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var selectedCustomer by remember { mutableStateOf<CustomerDto?>(null) }
    var manualDiscountType by remember { mutableStateOf("percentage") } // percentage | fixed
    var manualDiscountValue by remember { mutableStateOf(0.0) }
    var showCartDialog by remember { mutableStateOf(false) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var pendingService by remember { mutableStateOf<ServiceDto?>(null) }
    var receiptTrx by remember { mutableStateOf<TransactionDto?>(null) }

    fun loadProducts(query: String = search, debounced: Boolean = false) {
        productJob?.cancel()
        productJob = scope.launch {
            if (debounced) delay(280)
            when (val res = repo.posProducts(query.ifBlank { null }, selectedCategoryId)) {
                is ApiResult.Success -> products = res.data["products"].orEmpty()
                is ApiResult.Error -> {
                    isError = true
                    message = res.message
                }
            }
        }
    }

    fun loadCustomers(query: String = "", debounced: Boolean = false) {
        customerJob?.cancel()
        customerJob = scope.launch {
            if (debounced) delay(280)
            when (val res = repo.posCustomers(query.ifBlank { null })) {
                is ApiResult.Success -> customers = res.data["customers"].orEmpty()
                is ApiResult.Error -> {}
            }
        }
    }

    fun loadInit() {
        loading = true
        shiftClosed = false
        scope.launch {
            when (val res = repo.posInit()) {
                is ApiResult.Success -> {
                    initData = res.data
                    loadProducts()
                }
                is ApiResult.Error -> {
                    if (res.code == 409) {
                        shiftClosed = true
                    } else {
                        isError = true
                        message = res.message
                    }
                }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadInit() }

    val subtotal = cart.sumOf { it.price * it.quantity }
    val memberRate = if (selectedCustomer != null) (initData?.memberDiscountRate ?: 0.0) else 0.0
    val memberDiscount = subtotal * (memberRate / 100.0)
    val manualDiscount = if (manualDiscountValue > 0) {
        if (manualDiscountType == "percentage") subtotal * (manualDiscountValue.coerceIn(0.0, 100.0) / 100.0)
        else manualDiscountValue.coerceAtLeast(0.0)
    } else 0.0
    val totalDiscount = (memberDiscount + manualDiscount).coerceAtMost(subtotal)
    val taxable = (subtotal - totalDiscount).coerceAtLeast(0.0)
    val taxAmount = if (initData?.enableTax == true) taxable * ((initData?.taxRate ?: 0.0) / 100.0) else 0.0
    val grandTotal = taxable + taxAmount
    val grandTotalRounded = ceil(grandTotal)
    val totalQty = cart.sumOf { it.quantity }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { RoxyLoadingBox() }
        return
    }

    if (shiftClosed) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            RoxyEmptyState(
                icon = Icons.Rounded.Lock,
                title = "Shift Kasir Belum Dibuka",
                subtitle = "Buka shift terlebih dahulu untuk mulai transaksi POS.",
                actionLabel = "Buka Shift",
                onAction = onGoToShift
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                RoxyPageHeader(
                    title = "Kasir POS",
                    subtitle = initData?.branch?.name ?: "Transaksi Baru",
                    trailing = {
                        TextButton(onClick = {
                            loadCustomers()
                            showCustomerDialog = true
                        }) {
                            Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(selectedCustomer?.name?.take(10) ?: "Member", maxLines = 1)
                        }
                    }
                )
            }

            if (message != null) {
                item { RoxyBanner(message!!, isError = isError, onDismiss = { message = null }) }
            }

            item {
                RoxySearchField(
                    value = search,
                    onValueChange = {
                        search = it
                        if (activeTab == "product") loadProducts(it, debounced = true)
                    },
                    onSearch = {
                        if (activeTab == "product") loadProducts(search)
                    },
                    placeholder = if (activeTab == "service") "Cari layanan..." else "Cari produk / barcode..."
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeTab == "service",
                        onClick = { activeTab = "service"; selectedCategoryId = null },
                        label = { Text("Layanan") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCut, null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RoxyColors.Primary, selectedLabelColor = Color.White, selectedLeadingIconColor = Color.White)
                    )
                    FilterChip(
                        selected = activeTab == "product",
                        onClick = { activeTab = "product"; selectedCategoryId = null; loadProducts() },
                        label = { Text("Produk") },
                        leadingIcon = { Icon(Icons.Rounded.Inventory2, null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RoxyColors.Primary, selectedLabelColor = Color.White, selectedLeadingIconColor = Color.White)
                    )
                }
            }

            val cats = initData?.categories.orEmpty().filter { it.type == activeTab }
            if (cats.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = {
                                selectedCategoryId = null
                                if (activeTab == "product") loadProducts()
                            },
                            label = { Text("Semua") }
                        )
                        cats.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = {
                                    selectedCategoryId = cat.id
                                    if (activeTab == "product") loadProducts()
                                },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }

            if (activeTab == "service") {
                val filtered = initData?.services.orEmpty().filter { svc ->
                    val matchCat = selectedCategoryId == null || svc.categoryId == selectedCategoryId
                    val matchSearch = search.isBlank() || svc.name.contains(search, ignoreCase = true)
                    matchCat && matchSearch
                }
                if (filtered.isEmpty()) {
                    item { RoxyEmptyState(Icons.Rounded.ContentCut, "Layanan tidak ditemukan") }
                } else {
                    items(filtered, key = { "svc_${it.id}" }) { svc ->
                        RoxyCard(
                            padding = PaddingValues(14.dp),
                            onClick = {
                                if (svc.requiresBarber || svc.requiresNailTechnician) {
                                    pendingService = svc
                                } else {
                                    cart = cart + CartItem(
                                        uid = UUID.randomUUID().toString(),
                                        id = svc.id, name = svc.name, type = "service",
                                        price = svc.price, quantity = 1
                                    )
                                }
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(RoxyColors.PrimarySoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.ContentCut, null, tint = RoxyColors.Primary, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(svc.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${svc.durationMinutes} menit", style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    Formatters.rupiah(svc.price),
                                    style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            } else {
                if (products.isEmpty()) {
                    item { RoxyEmptyState(Icons.Rounded.Inventory2, "Produk tidak ditemukan") }
                } else {
                    items(products, key = { "prd_${it.id}" }) { prd ->
                        val outOfStock = prd.stockQuantity <= 0
                        RoxyCard(
                            padding = PaddingValues(14.dp),
                            onClick = if (outOfStock) null else {
                                {
                                    val existing = cart.find { it.type == "product" && it.id == prd.id }
                                    cart = if (existing != null) {
                                        cart.map {
                                            if (it.uid == existing.uid && it.quantity < prd.stockQuantity) it.copy(quantity = it.quantity + 1)
                                            else it
                                        }
                                    } else {
                                        cart + CartItem(
                                            uid = UUID.randomUUID().toString(),
                                            id = prd.id, name = prd.name, type = "product",
                                            price = prd.price, quantity = 1, maxStock = prd.stockQuantity
                                        )
                                    }
                                }
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(RoxyColors.InfoBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Inventory2, null, tint = RoxyColors.InfoText, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(prd.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    RoxyStatusBadge(
                                        if (outOfStock) "Stok Habis" else "Stok: ${prd.stockQuantity}",
                                        if (outOfStock) "rose" else if (prd.stockQuantity <= prd.minStockLevel) "amber" else "emerald"
                                    )
                                }
                                Text(
                                    Formatters.rupiah(prd.price),
                                    style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.Primary, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = cart.isNotEmpty(),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            Surface(
                color = RoxyColors.Ink,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("$totalQty item dipilih", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall)
                        Text(
                            Formatters.rupiah(grandTotal),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                        )
                    }
                    RoxySecondaryButton(text = "Keranjang", onClick = { showCartDialog = true })
                    RoxyPrimaryButton(
                        text = "Bayar",
                        icon = Icons.Rounded.Payment,
                        onClick = { showPaymentDialog = true }
                    )
                }
            }
        }
    }

    // Staff Picker Dialog for Service
    pendingService?.let { svc ->
        val barbers = initData?.barbers.orEmpty()
        val nailTechs = initData?.nailTechnicians.orEmpty()
        var chosenBarber by remember(svc.id) { mutableStateOf(barbers.firstOrNull()) }
        var chosenNail by remember(svc.id) { mutableStateOf(if (svc.requiresNailTechnician) nailTechs.firstOrNull() else null) }
        val barberValid = !svc.requiresBarber || chosenBarber != null
        val nailValid = !svc.requiresNailTechnician || chosenNail != null

        RoxyCenteredDialog(title = "Pilih Staff · ${svc.name}", onDismiss = { pendingService = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (svc.requiresBarber) {
                    Text("BARBER", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    if (barbers.isEmpty()) {
                        RoxyBanner("Belum ada barber aktif di cabang ini.", isError = true)
                    } else {
                        barbers.forEach { b ->
                            val selected = chosenBarber?.id == b.id
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) RoxyColors.PrimarySoft else RoxyColors.SurfaceMuted,
                                onClick = { chosenBarber = b }
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(b.name, Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                    if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = RoxyColors.Primary)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (svc.requiresNailTechnician) {
                    Text("NAIL TECHNICIAN", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    if (nailTechs.isEmpty()) {
                        RoxyBanner("Belum ada nail technician aktif di cabang ini.", isError = true)
                    } else {
                        nailTechs.forEach { n ->
                            val selected = chosenNail?.id == n.id
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) RoxyColors.PrimarySoft else RoxyColors.SurfaceMuted,
                                onClick = { chosenNail = n }
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(n.name, Modifier.weight(1f), fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                    if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = RoxyColors.Primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                RoxyPrimaryButton(
                    text = "Tambah ke Keranjang",
                    enabled = barberValid && nailValid,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        cart = cart + CartItem(
                            uid = UUID.randomUUID().toString(),
                            id = svc.id,
                            name = svc.name,
                            type = "service",
                            price = svc.price,
                            quantity = 1,
                            barberId = if (svc.requiresBarber) chosenBarber?.id else null,
                            barberName = if (svc.requiresBarber) chosenBarber?.name else null,
                            nailTechnicianId = if (svc.requiresNailTechnician) chosenNail?.id else null,
                            nailTechnicianName = if (svc.requiresNailTechnician) chosenNail?.name else null,
                            requiresBarber = svc.requiresBarber,
                            requiresNailTechnician = svc.requiresNailTechnician
                        )
                        pendingService = null
                    }
                )
            }
        }
    }

    // Cart Dialog
    if (showCartDialog) {
        RoxyCenteredDialog(title = "Keranjang ($totalQty item)", onDismiss = { showCartDialog = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                cart.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val staff = listOfNotNull(item.barberName, item.nailTechnicianName).joinToString(", ")
                            if (staff.isNotBlank()) Text(staff, style = MaterialTheme.typography.bodyMedium)
                            Text(Formatters.rupiah(item.price), color = RoxyColors.Primary, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                cart = if (item.quantity <= 1) cart.filterNot { it.uid == item.uid }
                                else cart.map { if (it.uid == item.uid) it.copy(quantity = it.quantity - 1) else it }
                            }) { Icon(Icons.Rounded.RemoveCircleOutline, null) }
                            Text("${item.quantity}", fontWeight = FontWeight.Bold)
                            IconButton(onClick = {
                                cart = cart.map {
                                    if (it.uid == item.uid && (it.maxStock == null || it.quantity < it.maxStock)) it.copy(quantity = it.quantity + 1)
                                    else it
                                }
                            }) { Icon(Icons.Rounded.AddCircleOutline, null) }
                        }
                    }
                }
                HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 8.dp))
                RoxyKeyValueRow("Subtotal", Formatters.rupiah(subtotal))
                if (memberDiscount > 0) RoxyKeyValueRow("Diskon Member (${memberRate}%)", "-${Formatters.rupiah(memberDiscount)}", RoxyColors.SuccessText)
                if (manualDiscount > 0) RoxyKeyValueRow("Diskon Manual", "-${Formatters.rupiah(manualDiscount)}", RoxyColors.SuccessText)
                if (taxAmount > 0) RoxyKeyValueRow("Pajak (${initData?.taxRate}%)", Formatters.rupiah(taxAmount))
                RoxyKeyValueRow("Total", Formatters.rupiah(grandTotal), RoxyColors.Primary, bold = true)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxySecondaryButton("Diskon", icon = Icons.Rounded.Percent, modifier = Modifier.weight(1f), onClick = { showDiscountDialog = true })
                    RoxyPrimaryButton("Bayar", icon = Icons.Rounded.Payment, enabled = cart.isNotEmpty(), modifier = Modifier.weight(1f), onClick = {
                        showCartDialog = false
                        showPaymentDialog = true
                    })
                }
            }
        }
    }

    // Manual Discount Dialog
    if (showDiscountDialog) {
        var valText by remember { mutableStateOf(if (manualDiscountValue > 0) manualDiscountValue.toLong().toString() else "") }
        RoxyCenteredDialog(title = "Diskon Manual", onDismiss = { showDiscountDialog = false }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = manualDiscountType == "percentage",
                    onClick = { manualDiscountType = "percentage" },
                    label = { Text("Persen (%)") }
                )
                FilterChip(
                    selected = manualDiscountType == "fixed",
                    onClick = { manualDiscountType = "fixed" },
                    label = { Text("Nominal (Rp)") }
                )
            }
            Spacer(Modifier.height(10.dp))
            if (manualDiscountType == "fixed") {
                RoxyCurrencyField(
                    value = valText.filter { it.isDigit() },
                    onValueChange = { valText = it },
                    label = "Nominal Diskon"
                )
            } else {
                RoxyTextField(
                    value = valText,
                    onValueChange = { valText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = "Nilai Diskon (%)",
                    keyboardType = KeyboardType.Decimal
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoxySecondaryButton("Reset", modifier = Modifier.weight(1f), onClick = {
                    manualDiscountValue = 0.0
                    showDiscountDialog = false
                })
                RoxyPrimaryButton("Terapkan", modifier = Modifier.weight(1f), onClick = {
                    val parsed = valText.toDoubleOrNull() ?: 0.0
                    manualDiscountValue = if (manualDiscountType == "percentage") parsed.coerceIn(0.0, 100.0) else parsed.coerceAtLeast(0.0)
                    showDiscountDialog = false
                })
            }
        }
    }

    // Customer Selection / Create Dialog
    if (showCustomerDialog) {
        var custSearch by remember { mutableStateOf("") }
        var newName by remember { mutableStateOf("") }
        var newPhone by remember { mutableStateOf("") }
        var savingCust by remember { mutableStateOf(false) }
        var modalError by remember { mutableStateOf<String?>(null) }

        RoxyCenteredDialog(title = "Pilih Pelanggan", onDismiss = { showCustomerDialog = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) {
                    RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                }
                RoxySearchField(
                    value = custSearch,
                    onValueChange = { custSearch = it; loadCustomers(it, debounced = true) },
                    onSearch = { loadCustomers(custSearch) },
                    placeholder = "Cari nama / HP..."
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RoxyColors.SurfaceMuted,
                    onClick = { selectedCustomer = null; showCustomerDialog = false }
                ) {
                    Text("Pelanggan Umum (Tanpa Member)", modifier = Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
                customers.take(8).forEach { c ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCustomer?.id == c.id) RoxyColors.PrimarySoft else RoxyColors.Surface,
                        onClick = { selectedCustomer = c; showCustomerDialog = false }
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontWeight = FontWeight.SemiBold)
                                Text(c.phone ?: "-", style = MaterialTheme.typography.bodyMedium)
                            }
                            RoxyStatusBadge("${c.transactionsCount}x", "teal")
                        }
                    }
                }
                HorizontalDivider(color = RoxyColors.Border, modifier = Modifier.padding(vertical = 10.dp))
                Text("TAMBAH PELANGGAN BARU", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                RoxyTextField(value = newName, onValueChange = { newName = it }, label = "Nama Pelanggan")
                Spacer(Modifier.height(6.dp))
                RoxyTextField(value = newPhone, onValueChange = { newPhone = it }, label = "No. WhatsApp / HP", keyboardType = KeyboardType.Phone)
                Spacer(Modifier.height(8.dp))
                RoxyPrimaryButton(
                    text = "Simpan & Pilih",
                    loading = savingCust,
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        savingCust = true
                        scope.launch {
                            when (val res = repo.createCustomer(newName.trim(), newPhone.ifBlank { null }, null, null)) {
                                is ApiResult.Success -> {
                                    selectedCustomer = res.data["customer"]
                                    showCustomerDialog = false
                                }
                                is ApiResult.Error -> {
                                    modalError = res.message
                                }
                            }
                            savingCust = false
                        }
                    }
                )
            }
        }
    }

    // Payment Modal
    if (showPaymentDialog) {
        val methods = listOf("cash" to "Tunai", "qris" to "QRIS", "transfer" to "Transfer", "debit" to "Debit", "credit" to "Kredit")
        var paymentMethod by remember { mutableStateOf("cash") }
        var paidText by remember(grandTotalRounded) { mutableStateOf(grandTotalRounded.toLong().toString()) }
        var notes by remember { mutableStateOf("") }
        var paying by remember { mutableStateOf(false) }
        var modalError by remember { mutableStateOf<String?>(null) }
        val amountPaid = if (paymentMethod == "cash") (paidText.toDoubleOrNull() ?: 0.0) else grandTotal
        val change = (amountPaid - grandTotal).coerceAtLeast(0.0)

        RoxyCenteredDialog(title = "Pembayaran", onDismiss = { showPaymentDialog = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) {
                    RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                }
                RoxyKeyValueRow("Total Tagihan", Formatters.rupiah(grandTotal), RoxyColors.Primary, bold = true)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    methods.forEach { (key, label) ->
                        FilterChip(
                            selected = paymentMethod == key,
                            onClick = {
                                paymentMethod = key
                                if (key != "cash") paidText = grandTotalRounded.toLong().toString()
                            },
                            label = { Text(label) }
                        )
                    }
                }
                if (paymentMethod == "cash") {
                    Spacer(Modifier.height(8.dp))
                    RoxyCurrencyField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = "Jumlah Bayar"
                    )
                    Spacer(Modifier.height(6.dp))
                    RoxyKeyValueRow("Kembalian", Formatters.rupiah(change), RoxyColors.SuccessText, bold = true)
                }
                Spacer(Modifier.height(8.dp))
                RoxyTextField(value = notes, onValueChange = { notes = it }, label = "Catatan (opsional)")
                Spacer(Modifier.height(14.dp))
                RoxyPrimaryButton(
                    text = "Simpan Transaksi",
                    icon = Icons.Rounded.CheckCircle,
                    loading = paying,
                    enabled = amountPaid + 0.01 >= grandTotal && cart.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        paying = true
                        val payload = StoreTransactionPayload(
                            items = cart.map {
                                StoreTransactionItemPayload(
                                    id = it.id, name = it.name, type = it.type,
                                    quantity = it.quantity, price = it.price,
                                    barberId = it.barberId, nailTechnicianId = it.nailTechnicianId
                                )
                            },
                            customerId = selectedCustomer?.id,
                            paymentMethod = paymentMethod,
                            subtotal = subtotal,
                            taxAmount = taxAmount,
                            discountAmount = totalDiscount,
                            manualDiscountType = if (manualDiscountValue > 0) manualDiscountType else null,
                            manualDiscountValue = if (manualDiscountValue > 0) manualDiscountValue else null,
                            totalAmount = grandTotal,
                            amountPaid = amountPaid,
                            changeAmount = change,
                            notes = notes.ifBlank { null }
                        )
                        scope.launch {
                            when (val res = repo.storeTransaction(payload)) {
                                is ApiResult.Success -> {
                                    receiptTrx = res.data["transaction"]
                                    cart = emptyList()
                                    selectedCustomer = null
                                    manualDiscountValue = 0.0
                                    showPaymentDialog = false
                                    isError = false
                                    message = res.message ?: "Transaksi berhasil!"
                                    loadProducts()
                                }
                                is ApiResult.Error -> {
                                    modalError = res.message
                                }
                            }
                            paying = false
                        }
                    }
                )
            }
        }
    }

    // Success Receipt Dialog with Bluetooth Print
    receiptTrx?.let { trx ->
        var printMsg by remember(trx.id) { mutableStateOf<String?>(null) }
        var printErr by remember(trx.id) { mutableStateOf(false) }

        RoxyCenteredDialog(title = "Struk Transaksi", onDismiss = { receiptTrx = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (printMsg != null) RoxyBanner(printMsg!!, isError = printErr, onDismiss = { printMsg = null })
                RoxyStatusBadge("Pembayaran Sukses", "emerald")
                Spacer(Modifier.height(8.dp))
                RoxyKeyValueRow("No. Transaksi", trx.transactionNumber ?: "-")
                RoxyKeyValueRow("Total", Formatters.rupiah(trx.totalAmount), RoxyColors.Primary, bold = true)
                RoxyKeyValueRow("Bayar", Formatters.rupiah(trx.amountPaid))
                RoxyKeyValueRow("Kembali", Formatters.rupiah(trx.changeAmount))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxySecondaryButton(
                        text = "Cetak Struk",
                        icon = Icons.Rounded.Print,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val addr = repo.sessionStore.printerAddress
                            if (addr.isNullOrBlank()) {
                                printErr = true
                                printMsg = "Pilih printer Bluetooth dulu di menu Profil Saya."
                            } else {
                                scope.launch {
                                    val bytes = ThermalPrinterManager.buildTransactionReceipt(
                                        trx,
                                        repo.sessionStore.getAppSettings()?.appName ?: "Roxy POS"
                                    )
                                    ThermalPrinterManager.printRaw(context, addr, bytes)
                                        .onSuccess { printErr = false; printMsg = "Struk dikirim ke printer." }
                                        .onFailure { printErr = true; printMsg = "Gagal cetak: ${it.message}" }
                                }
                            }
                        }
                    )
                    RoxyPrimaryButton("Selesai", modifier = Modifier.weight(1f), onClick = { receiptTrx = null })
                }
            }
        }
    }
}
