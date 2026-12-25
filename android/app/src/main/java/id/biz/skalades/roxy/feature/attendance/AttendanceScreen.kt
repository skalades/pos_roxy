package id.biz.skalades.roxy.feature.attendance

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.hardware.ImageEncoder
import id.biz.skalades.roxy.core.hardware.LocationHelper
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.AttendanceIndexResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun AttendanceScreen(repo: RoxyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<AttendanceIndexResponseDto?>(null) }
    var selectedDate by remember { mutableStateOf(Formatters.todayIso()) }
    var selectedBranchId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf("in") } // in | out
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lat by remember { mutableStateOf<Double?>(null) }
    var lng by remember { mutableStateOf<Double?>(null) }
    var previewPhoto by remember { mutableStateOf<Pair<String, String>?>(null) } // label, url

    fun load(date: String = selectedDate, branchId: Long? = selectedBranchId) {
        selectedDate = date
        selectedBranchId = branchId
        loading = true
        scope.launch {
            when (val res = repo.attendance(date = date, branchId = branchId)) {
                is ApiResult.Success -> data = res.data
                is ApiResult.Error -> { isError = true; message = res.message }
            }
            loading = false
        }
    }

    fun shiftDate(deltaDays: Int) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching { sdf.parse(selectedDate)?.let { cal.time = it } }
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        load(date = sdf.format(cal.time))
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

    val baseUrl = repo.sessionStore.baseUrl

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "Absen Selfie",
                subtitle = if (data?.isAdmin == true) "Presensi & Monitoring Kehadiran Staff" else (data?.branch?.name ?: "GPS & Foto Selfie"),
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
                    Text("Absensi Saya Hari Ini", style = MaterialTheme.typography.titleMedium)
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
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            containerColor = RoxyColors.Ink,
                            enabled = today?.clockInAt != null && today.clockOutAt == null,
                            modifier = Modifier.weight(1f),
                            onClick = { startSelfie("out") }
                        )
                    }
                }
            }

            // Monitoring Kehadiran (selalu tampil untuk manager, admin, super_admin)
            if (data?.isAdmin == true) {
                item {
                    RoxyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("MONITOR KEHADIRAN", style = MaterialTheme.typography.labelMedium)
                                Text(selectedDate, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { shiftDate(-1) }) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Hari sebelumnya")
                                }
                                TextButton(onClick = { load(date = Formatters.todayIso()) }) {
                                    Text("Hari Ini")
                                }
                                IconButton(onClick = { shiftDate(1) }) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Hari berikutnya")
                                }
                            }
                        }

                        if (data?.isSuperAdmin == true && !data?.branches.isNullOrEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedBranchId == null,
                                    onClick = { load(branchId = null) },
                                    label = { Text("Semua Cabang") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoxyColors.Primary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                                data!!.branches.forEach { b ->
                                    FilterChip(
                                        selected = selectedBranchId == b.id,
                                        onClick = { load(branchId = b.id) },
                                        label = { Text(b.name ?: "-") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RoxyColors.Primary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }

                        val totalRows = data?.allAttendances.orEmpty().size
                        val lateRows = data?.allAttendances.orEmpty().count { it.clockInOnTime != true }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoxyStatusBadge("Hadir: $totalRows", "emerald")
                            RoxyStatusBadge("Terlambat: $lateRows", if (lateRows > 0) "rose" else "slate")
                        }
                    }
                }

                val rows = data?.allAttendances.orEmpty()
                if (loading) {
                    item { RoxyLoadingBox() }
                } else if (rows.isEmpty()) {
                    item {
                        RoxyEmptyState(
                            icon = Icons.Rounded.Schedule,
                            title = "Belum ada data presensi",
                            subtitle = "Tidak ada staff yang absen pada tanggal $selectedDate."
                        )
                    }
                } else {
                    items(rows, key = { it.id }) { row ->
                        val isLate = row.clockInOnTime != true
                        RoxyCard(
                            borderColor = if (isLate) RoxyColors.DangerBorder else RoxyColors.Border,
                            padding = PaddingValues(14.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.user?.name ?: "Staff", style = MaterialTheme.typography.titleMedium)
                                    Text(row.branch?.name ?: "Tanpa Cabang", style = MaterialTheme.typography.bodyMedium)
                                }
                                RoxyStatusBadge(
                                    if (!isLate) "Tepat Waktu" else "Telat ${row.lateMinutes}m",
                                    if (!isLate) "emerald" else "rose"
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                RemoteSelfieThumb(
                                    label = "Masuk · ${Formatters.shortDateTime(row.clockInAt).takeLast(5)}",
                                    photoPath = row.clockInPhoto,
                                    baseUrl = baseUrl,
                                    modifier = Modifier.weight(1f),
                                    onTap = { url -> previewPhoto = "Masuk - ${row.user?.name ?: "Staff"}" to url }
                                )
                                RemoteSelfieThumb(
                                    label = "Pulang · ${if (row.clockOutAt != null) Formatters.shortDateTime(row.clockOutAt).takeLast(5) else "--:--"}",
                                    photoPath = row.clockOutPhoto,
                                    baseUrl = baseUrl,
                                    modifier = Modifier.weight(1f),
                                    onTap = { url -> previewPhoto = "Pulang - ${row.user?.name ?: "Staff"}" to url }
                                )
                            }
                            if ((row.totalHours ?: 0.0) > 0) {
                                Spacer(Modifier.height(8.dp))
                                RoxyStatusBadge("Durasi: ${row.totalHours} Jam", "teal")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    // Zoom dialog untuk foto selfie absensi
    previewPhoto?.let { (label, url) ->
        var bmp by remember(url) { mutableStateOf<Bitmap?>(null) }
        var failed by remember(url) { mutableStateOf(false) }
        LaunchedEffect(url) {
            bmp = loadRemoteBitmap(url)
            if (bmp == null) failed = true
        }
        RoxyCenteredDialog(title = label, onDismiss = { previewPhoto = null }) {
            when {
                bmp != null -> Image(
                    bitmap = bmp!!.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(360.dp).clip(RoundedCornerShape(14.dp))
                )
                failed -> Text("Foto tidak dapat dimuat.", style = MaterialTheme.typography.bodyMedium)
                else -> RoxyLoadingBox()
            }
        }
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

@Composable
private fun RemoteSelfieThumb(
    label: String,
    photoPath: String?,
    baseUrl: String,
    modifier: Modifier = Modifier,
    onTap: (String) -> Unit
) {
    val fullUrl = remember(photoPath, baseUrl) {
        if (photoPath.isNullOrBlank()) null
        else if (photoPath.startsWith("http")) photoPath
        else "${baseUrl.trimEnd('/')}/storage/${photoPath.trimStart('/')}"
    }
    var bitmap by remember(fullUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(fullUrl) {
        if (fullUrl != null) {
            bitmap = loadRemoteBitmap(fullUrl)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(RoxyColors.SurfaceMuted)
                .then(if (fullUrl != null) Modifier.clickable { onTap(fullUrl) } else Modifier),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    if (fullUrl != null) Icons.Rounded.Image else Icons.Rounded.NoPhotography,
                    contentDescription = null,
                    tint = RoxyColors.TextSubtle
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
    }
}

private suspend fun loadRemoteBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            doInput = true
            connect()
        }
        val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
        conn.disconnect()
        bmp
    }.getOrNull()
}
