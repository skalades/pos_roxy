package id.biz.skalades.roxy.feature.profile

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.biz.skalades.roxy.BuildConfig
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.printer.ThermalPrinterManager
import id.biz.skalades.roxy.core.storage.SessionStore
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.UserDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
@Composable
fun ProfileScreen(
    repo: RoxyRepository,
    user: UserDto,
    onUserUpdated: (UserDto) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember(user) { mutableStateOf(user.name) }
    var email by remember(user) { mutableStateOf(user.email) }
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var savingProfile by remember { mutableStateOf(false) }
    var savingPw by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var showPrinterDialog by remember { mutableStateOf(false) }
    var savedPrinter by remember { mutableStateOf(repo.sessionStore.printerName) }
    var serverUrl by remember { mutableStateOf(repo.sessionStore.baseUrl) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        showPrinterDialog = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RoxyPageHeader("Profil Saya", "${Formatters.roleLabel(user.role)} · ${user.branch?.name ?: "HQ"}")
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }

        item {
            RoxyCard {
                Text("Informasi Akun", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                RoxyTextField(name, { name = it }, "Nama Lengkap")
                Spacer(Modifier.height(8.dp))
                RoxyTextField(email, { email = it }, "Email")
                Spacer(Modifier.height(12.dp))
                RoxyPrimaryButton("Simpan Profil", loading = savingProfile, enabled = name.isNotBlank() && email.isNotBlank(), modifier = Modifier.fillMaxWidth(), onClick = {
                    savingProfile = true
                    scope.launch {
                        when (val res = repo.updateProfile(name.trim(), email.trim())) {
                            is ApiResult.Success -> {
                                res.data["user"]?.let { repo.sessionStore.saveUser(it); onUserUpdated(it) }
                                isError = false; message = res.message
                            }
                            is ApiResult.Error -> { isError = true; message = res.message }
                        }
                        savingProfile = false
                    }
                })
            }
        }

        item {
            RoxyCard {
                Text("Printer Thermal Bluetooth (ESC/POS)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(savedPrinter ?: "Belum ada printer dipilih", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                RoxySecondaryButton("Pilih Printer Bluetooth", icon = Icons.Rounded.Print, modifier = Modifier.fillMaxWidth(), onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        btLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN))
                    } else {
                        showPrinterDialog = true
                    }
                })
            }
        }

        item {
            RoxyCard {
                Text("Ganti Password", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                RoxyTextField(currentPw, { currentPw = it }, "Password Saat Ini", visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(8.dp))
                RoxyTextField(newPw, { newPw = it }, "Password Baru", visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(8.dp))
                RoxyTextField(confirmPw, { confirmPw = it }, "Konfirmasi Password Baru", visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(12.dp))
                RoxyPrimaryButton(
                    "Ubah Password",
                    loading = savingPw,
                    enabled = currentPw.isNotBlank() && newPw.length >= 8 && newPw == confirmPw,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        savingPw = true
                        scope.launch {
                            when (val res = repo.updatePassword(currentPw, newPw, confirmPw)) {
                                is ApiResult.Success -> {
                                    isError = false; message = res.message
                                    currentPw = ""; newPw = ""; confirmPw = ""
                                }
                                is ApiResult.Error -> { isError = true; message = res.message }
                            }
                            savingPw = false
                        }
                    }
                )
            }
        }

        item {
            RoxyCard {
                Text("Server API", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                RoxyTextField(serverUrl, { serverUrl = it }, "Base URL", placeholder = BuildConfig.DEFAULT_BASE_URL)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxySecondaryButton("Default", modifier = Modifier.weight(1f), onClick = {
                        serverUrl = BuildConfig.DEFAULT_BASE_URL
                        repo.setBaseUrl(serverUrl)
                        isError = false
                        message = "Server URL direset ke default: ${repo.sessionStore.baseUrl}"
                    })
                    RoxyPrimaryButton("Simpan URL", modifier = Modifier.weight(1f), onClick = {
                        if (!SessionStore.isValidBaseUrl(serverUrl)) {
                            isError = true
                            message = "URL tidak valid. Gunakan HTTPS (HTTP hanya diizinkan untuk localhost/emulator)."
                            return@RoxyPrimaryButton
                        }
                        repo.setBaseUrl(serverUrl)
                        serverUrl = repo.sessionStore.baseUrl
                        isError = false
                        message = "Server URL disimpan: ${repo.sessionStore.baseUrl}"
                    })
                }
            }
        }

        item {
            RoxyPrimaryButton(
                text = "Keluar dari Akun",
                icon = Icons.AutoMirrored.Rounded.Logout,
                containerColor = RoxyColors.DangerSolid,
                modifier = Modifier.fillMaxWidth(),
                onClick = { showLogoutConfirm = true }
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showPrinterDialog) {
        val btOn = remember { runCatching { ThermalPrinterManager.isBluetoothEnabled(context) }.getOrDefault(false) }
        val devices = remember(btOn) { if (btOn) runCatching { ThermalPrinterManager.pairedDevices(context) }.getOrDefault(emptyList()) else emptyList() }
        RoxyCenteredDialog("Pilih Printer Bluetooth", { showPrinterDialog = false }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!btOn) {
                    Text("Bluetooth belum aktif. Aktifkan Bluetooth terlebih dahulu di pengaturan perangkat.", style = MaterialTheme.typography.bodyMedium)
                } else if (devices.isEmpty()) {
                    Text("Tidak ada perangkat Bluetooth ter-pair. Silakan pair printer thermal Anda di Pengaturan Bluetooth HP terlebih dahulu.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    devices.forEach { d ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            color = RoxyColors.SurfaceMuted,
                            onClick = {
                                repo.sessionStore.printerAddress = d.address
                                repo.sessionStore.printerName = d.name ?: d.address
                                savedPrinter = d.name ?: d.address
                                showPrinterDialog = false
                                isError = false
                                message = "Printer terpilih: $savedPrinter"
                            }
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Print, null, tint = RoxyColors.Primary)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(d.name ?: "Printer", style = MaterialTheme.typography.titleMedium)
                                    Text(d.address, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogoutConfirm) {
        RoxyConfirmDialog(
            title = "Keluar dari Akun",
            message = "Anda yakin ingin logout dari Roxy POS?",
            confirmText = "Logout",
            isDanger = true,
            onDismiss = { showLogoutConfirm = false },
            onConfirm = {
                scope.launch {
                    runCatching { repo.logout() }
                    repo.sessionStore.clearSession()
                    onLogout()
                }
            }
        )
    }
}
