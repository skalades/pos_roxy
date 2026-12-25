package id.biz.skalades.roxy.feature.expenses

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
import id.biz.skalades.roxy.data.model.ExpenseDto
import id.biz.skalades.roxy.data.model.ExpensesResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun ExpensesScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<ExpensesResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ExpenseDto?>(null) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.expenses()) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { load() }

    val total = data?.expenses.orEmpty().sumOf { it.amount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "Pengeluaran",
                subtitle = "Catat biaya operasional kas shift",
                trailing = {
                    RoxyPrimaryButton(
                        text = "Tambah",
                        icon = Icons.Rounded.Add,
                        enabled = data?.activeShift != null,
                        onClick = { showAdd = true }
                    )
                }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        if (loading && data == null) {
            item { RoxyLoadingBox() }
        } else {
            item {
                RoxyKpiCard("Total Pengeluaran Hari Ini", Formatters.rupiah(total), Icons.Rounded.Payments, "rose")
            }
            if (data?.activeShift == null) {
                item {
                    RoxyBanner("Shift kasir belum dibuka. Buka shift untuk mencatat pengeluaran baru.", isError = true)
                }
            }
            val list = data?.expenses.orEmpty()
            if (list.isEmpty()) {
                item { RoxyEmptyState(Icons.Rounded.MoneyOff, "Belum ada pengeluaran hari ini") }
            } else {
                items(list, key = { it.id }) { exp ->
                    RoxyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(exp.reason, style = MaterialTheme.typography.titleMedium)
                                Text("${exp.user?.name ?: "-"} · ${Formatters.shortDateTime(exp.createdAt)}", style = MaterialTheme.typography.bodyMedium)
                                if (!exp.notes.isNullOrBlank()) Text(exp.notes, style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                Formatters.rupiah(exp.amount),
                                style = MaterialTheme.typography.titleMedium.copy(color = RoxyColors.DangerText, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                            )
                            if (exp.shift?.status != "closed") {
                                IconButton(onClick = { deleteTarget = exp }) {
                                    Icon(Icons.Rounded.DeleteOutline, null, tint = RoxyColors.DangerText)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAdd) {
        var amount by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var saving by remember { mutableStateOf(false) }
        var modalError by remember { mutableStateOf<String?>(null) }
        RoxyCenteredDialog(title = "Catat Pengeluaran", onDismiss = { showAdd = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                RoxyCurrencyField(amount, { amount = it }, "Nominal")
                Spacer(Modifier.height(10.dp))
                RoxyTextField(reason, { reason = it }, "Keperluan / Alasan")
                Spacer(Modifier.height(10.dp))
                RoxyTextField(notes, { notes = it }, "Catatan (opsional)", singleLine = false)
                Spacer(Modifier.height(14.dp))
                RoxyPrimaryButton(
                    text = "Simpan",
                    loading = saving,
                    enabled = (amount.toDoubleOrNull() ?: 0.0) > 0 && reason.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        modalError = null
                        saving = true
                        scope.launch {
                            when (val res = repo.storeExpense(amount.toDoubleOrNull() ?: 0.0, reason.trim(), notes.ifBlank { null })) {
                                is ApiResult.Success -> { isError = false; message = res.message; showAdd = false; load() }
                                is ApiResult.Error -> { modalError = res.message }
                            }
                            saving = false
                        }
                    }
                )
            }
        }
    }

    deleteTarget?.let { target ->
        RoxyConfirmDialog(
            title = "Hapus Pengeluaran",
            message = "Yakin ingin menghapus '${target.reason}'?",
            confirmText = "Hapus",
            isDanger = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                scope.launch {
                    when (val res = repo.deleteExpense(target.id)) {
                        is ApiResult.Success -> { isError = false; message = res.message; load() }
                        is ApiResult.Error -> { isError = true; message = res.message }
                    }
                    deleteTarget = null
                }
            }
        )
    }
}
