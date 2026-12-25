package id.biz.skalades.roxy.feature.system

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.data.model.FeatureAccessResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun FeatureAccessScreen(repo: RoxyRepository) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var updatingKey by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<FeatureAccessResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.featureAccess()) {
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
        item {
            RoxyPageHeader(
                title = "Kontrol Akses",
                subtitle = "Aktifkan/nonaktifkan fitur per role",
                trailing = {
                    TextButton(onClick = { showResetConfirm = true }) { Text("Reset") }
                }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        if (loading && data == null) item { RoxyLoadingBox() }
        else data?.let { d ->
            items(d.features, key = { it.key }) { feat ->
                RoxyCard {
                    Text(feat.name, style = MaterialTheme.typography.titleMedium)
                    Text(feat.description, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    d.roles.forEach { role ->
                        val enabled = feat.access[role] ?: false
                        val lockId = "${feat.key}:$role"
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text(d.roleLabels[role] ?: role, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = enabled,
                                enabled = updatingKey == null,
                                onCheckedChange = { newVal ->
                                    updatingKey = lockId
                                    scope.launch {
                                        when (val res = repo.updateFeatureAccess(feat.key, role, newVal)) {
                                            is ApiResult.Success -> { isError = false; message = res.message; load() }
                                            is ApiResult.Error -> { isError = true; message = res.message }
                                        }
                                        updatingKey = null
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        RoxyConfirmDialog(
            title = "Reset Kontrol Akses",
            message = "Semua pengaturan akses fitur per role akan dikembalikan ke default.",
            confirmText = "Reset",
            isDanger = true,
            onDismiss = { showResetConfirm = false },
            onConfirm = {
                showResetConfirm = false
                scope.launch {
                    when (val res = repo.resetFeatureAccess()) {
                        is ApiResult.Success -> { isError = false; message = res.message; load() }
                        is ApiResult.Error -> { isError = true; message = res.message }
                    }
                }
            }
        )
    }
}
