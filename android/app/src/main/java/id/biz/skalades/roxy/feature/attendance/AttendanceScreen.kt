package id.biz.skalades.roxy.feature.attendance

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.hardware.ImageEncoder
import id.biz.skalades.roxy.core.hardware.LocationHelper
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.AttendanceIndexResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.launch

@Composable
fun AttendanceScreen(repo: RoxyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<AttendanceIndexResponseDto?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf("in") } // in | out
    var capturedBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var lat by remember { mutableStateOf<Double?>(null) }
    var lng by remember { mutableStateOf<Double?>(null) }

    fun load() {
        loading = true
        scope.launch {
            when (val res = repo.attendance()) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) {
            capturedBitmap = bmp
            val loc = LocationHelper.getLastKnownLocation(context)
            lat = loc?.latitude ?: data?.branch?.latitude ?: 0.0
            lng = loc?.longitude ?: data?.branch?.longitude ?: 0.0
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        val camOk = perms[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (camOk) {
            cameraLauncher.launch(null)
        } else {
            isError = true
            message = "Izin kamera diperlukan untuk Absen Selfie."
        }
    }

    fun startSelfie(mode: String) {
        pendingMode = mode
        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val locGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (camGranted && locGranted) {
            cameraLauncher.launch(null)
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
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
                title = "Absen Selfie",
                subtitle = data?.branch?.name ?: "GPS & Foto Selfie",
                trailing = { IconButton(onClick = { load() }) { Icon(Icons.Rounded.Refresh, null, tint = RoxyColors.Primary) } }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        if (loading && data == null) {
            item { RoxyLoadingBox() }
        } else {
            val today = data?.attendance
            item {
                RoxyCard {
                    Text("Status Hari Ini", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    RoxyKeyValueRow("Masuk", Formatters.shortDateTime(today?.clockInAt))
                    RoxyKeyValueRow("Pulang", Formatters.shortDateTime(today?.clockOutAt))
                    if (today != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoxyStatusBadge(
                                if (today.clockInOnTime == true) "Tepat Waktu" else "Terlambat ${today.lateMinutes} mnt",
                                if (today.clockInOnTime == true) "emerald" else "rose"
                            )
                            today.clockInDistance?.let { RoxyStatusBadge("Jarak ${it}m", "blue") }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RoxyPrimaryButton(
                            text = "Absen Masuk",
                            icon = Icons.Rounded.CameraAlt,
                            enabled = today?.clockInAt == null,
                            modifier = Modifier.weight(1f),
                            onClick = { startSelfie("in") }
                        )
                        RoxyPrimaryButton(
                            text = "Absen Pulang",
                            icon = Icons.Rounded.Logout,
                            containerColor = RoxyColors.Ink,
                            enabled = today?.clockInAt != null && today.clockOutAt == null,
                            modifier = Modifier.weight(1f),
                            onClick = { startSelfie("out") }
                        )
                    }
                }
            }

            if (data?.isAdmin == true && !data?.allAttendances.isNullOrEmpty()) {
                item { Text("MONITOR ABSENSI HARI INI", style = MaterialTheme.typography.labelMedium) }
                items(data!!.allAttendances, key = { it.id }) { row ->
                    RoxyCard(padding = PaddingValues(14.dp)) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(row.user?.name ?: "-", style = MaterialTheme.typography.titleMedium)
                                Text(row.branch?.name ?: "-", style = MaterialTheme.typography.bodyMedium)
                            }
                            RoxyStatusBadge(
                                if (row.clockInOnTime == true) "On Time" else "Telat ${row.lateMinutes}m",
                                if (row.clockInOnTime == true) "emerald" else "rose"
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        RoxyKeyValueRow("Masuk", Formatters.shortDateTime(row.clockInAt))
                        RoxyKeyValueRow("Pulang", Formatters.shortDateTime(row.clockOutAt))
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    capturedBitmap?.let { bmp ->
        RoxyCenteredDialog(
            title = if (pendingMode == "in") "Konfirmasi Absen Masuk" else "Konfirmasi Absen Pulang",
            onDismiss = { capturedBitmap = null }
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selfie",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.height(10.dp))
            RoxyKeyValueRow("Koordinat", "${"%.5f".format(lat ?: 0.0)}, ${"%.5f".format(lng ?: 0.0)}")
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoxySecondaryButton("Ulang", modifier = Modifier.weight(1f), onClick = {
                    capturedBitmap = null
                    startSelfie(pendingMode)
                })
                RoxyPrimaryButton(
                    text = "Kirim Absen",
                    loading = submitting,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        submitting = true
                        scope.launch {
                            val dataUrl = ImageEncoder.bitmapToDataUrl(bmp)
                            val res = if (pendingMode == "in") {
                                repo.clockIn(dataUrl, lat ?: 0.0, lng ?: 0.0)
                            } else {
                                repo.clockOut(dataUrl, lat ?: 0.0, lng ?: 0.0)
                            }
                            when (res) {
                                is ApiResult.Success -> {
                                    isError = false
                                    message = res.message ?: "Absen berhasil!"
                                    capturedBitmap = null
                                    load()
                                }
                                is ApiResult.Error -> {
                                    isError = true
                                    message = res.message
                                }
                            }
                            submitting = false
                        }
                    }
                )
            }
        }
    }
}
