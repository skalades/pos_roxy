package id.biz.skalades.roxy.feature.management

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.UserDto
import id.biz.skalades.roxy.data.model.UsersResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun UsersScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var roleFilter by remember { mutableStateOf("") }
    var page by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<UsersResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<UserDto?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<UserDto?>(null) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(p: Int = page, debounced: Boolean = false) {
        page = p
        loadJob?.cancel()
        loadJob = scope.launch {
            if (debounced) delay(280)
            loading = true
            when (val res = repo.users(search.ifBlank { null }, roleFilter.ifBlank { null }, p)) {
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
                title = "Manajemen User",
                subtitle = "Kelola staff, role & komisi",
                trailing = { RoxyPrimaryButton("Tambah", icon = Icons.Rounded.Add, onClick = { editing = null; showForm = true }) }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        item { RoxySearchField(search, { search = it; load(1, debounced = true) }, "Cari nama / email / HP...", onSearch = { load(1) }) }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(roleFilter.isEmpty(), { roleFilter = ""; load(1) }, { Text("Semua") })
                data?.roles.orEmpty().forEach { r ->
                    FilterChip(roleFilter == r.value, { roleFilter = r.value; load(1) }, { Text(r.label) })
                }
            }
        }
        val list = data?.items.orEmpty()
        if (loading && list.isEmpty()) item { RoxyLoadingBox() }
        else if (list.isEmpty()) item { RoxyEmptyState(Icons.Rounded.Group, "Belum ada user") }
        else {
            items(list, key = { it.id }) { u ->
                RoxyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(u.name, style = MaterialTheme.typography.titleMedium)
                            Text("${u.email} · ${u.branch?.name ?: "Semua Cabang"}", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RoxyStatusBadge(Formatters.roleLabel(u.role), "indigo")
                                RoxyStatusBadge(if (u.isActive) "Aktif" else "Nonaktif", if (u.isActive) "emerald" else "slate")
                                if ((u.commissionRate ?: 0.0) > 0) RoxyStatusBadge("${u.commissionRate}%", "teal")
                            }
                        }
                        IconButton(onClick = { editing = u; showForm = true }) { Icon(Icons.Rounded.Edit, null, tint = RoxyColors.Primary) }
                        IconButton(onClick = { deleteTarget = u }) { Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText) }
                    }
                }
            }
            data?.meta?.let { m -> item { RoxyPaginationBar(m.currentPage, m.lastPage, m.total) { load(it) } } }
        }
    }

    if (showForm) {
        val roles = data?.roles.orEmpty()
        val branches = data?.branches.orEmpty()
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var email by remember(editing) { mutableStateOf(editing?.email ?: "") }
        var phone by remember(editing) { mutableStateOf(editing?.phone ?: "") }
        var role by remember(editing) { mutableStateOf(editing?.role ?: "barber") }
        var branchId by remember(editing) { mutableStateOf(editing?.branchId) }
        var password by remember(editing) { mutableStateOf("") }
        var commRate by remember(editing) { mutableStateOf((editing?.commissionRate ?: 0.0).toString()) }
        var salary by remember(editing) { mutableStateOf((editing?.monthlySalary ?: 0.0).toLong().toString()) }
        var active by remember(editing) { mutableStateOf(editing?.isActive ?: true) }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember(editing) { mutableStateOf<String?>(null) }

        val pwValid = editing != null && password.isEmpty() || password.length >= 8

        RoxyCenteredDialog(if (editing == null) "Tambah User" else "Edit User", { showForm = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyTextField(name, { name = it }, "Nama Lengkap")
                RoxyTextField(email, { email = it }, "Email", keyboardType = KeyboardType.Email)
                RoxyTextField(phone, { phone = it }, "No. HP", keyboardType = KeyboardType.Phone)
                RoxyTextField(
                    password,
                    { password = it },
                    if (editing == null) "Password (min. 8 karakter)" else "Password Baru (opsional)",
                    visualTransformation = PasswordVisualTransformation(),
                    isError = !pwValid && password.isNotEmpty()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxyTextField(commRate, { commRate = it.filter { c -> c.isDigit() || c == '.' } }, "Komisi (%)", Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    RoxyCurrencyField(salary, { salary = it }, "Gaji Pokok", Modifier.weight(1f))
                }
                Text("ROLE", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { r -> FilterChip(role == r.value, { role = r.value }, { Text(r.label) }) }
                }
                Text("CABANG", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(branchId == null, { branchId = null }, { Text("Global") })
                    branches.forEach { b -> FilterChip(branchId == b.id, { branchId = b.id }, { Text(b.name ?: "-") }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Aktif", Modifier.weight(1f)); Switch(active, { active = it }) }
                RoxyPrimaryButton(
                    "Simpan",
                    loading = saving,
                    enabled = name.isNotBlank() && email.isNotBlank() && pwValid,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        saving = true
                        scope.launch {
                            val body = mutableMapOf<String, Any?>(
                                "name" to name.trim(), "email" to email.trim(), "phone" to phone.ifBlank { null },
                                "role" to role, "branch_id" to branchId,
                                "commission_rate" to (commRate.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0),
                                "monthly_salary" to (salary.toDoubleOrNull() ?: 0.0),
                                "is_active" to active
                            )
                            if (password.isNotBlank()) {
                                body["password"] = password
                                body["password_confirmation"] = password
                            }
                            when (val res = repo.saveUser(editing?.id, body)) {
                                is ApiResult.Success -> { isError = false; message = res.message; showForm = false; load(page) }
                                is ApiResult.Error -> { modalError = res.message }
                            }
                            saving = false
                        }
                    }
                )
            }
        }
    }

    deleteTarget?.let { t ->
        RoxyConfirmDialog("Hapus User", "Yakin menghapus '${t.name}'?", "Hapus", true, {
            scope.launch {
                when (val res = repo.deleteUser(t.id)) {
                    is ApiResult.Success -> { isError = false; message = res.message; load(page) }
                    is ApiResult.Error -> { isError = true; message = res.message }
                }
                deleteTarget = null
            }
        }, { deleteTarget = null })
    }
}
