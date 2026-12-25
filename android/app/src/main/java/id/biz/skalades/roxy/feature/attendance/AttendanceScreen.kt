package id.biz.skalades.roxy.feature.attendance

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.util.LruCache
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
import androidx.compose.foundation.verticalScroll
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
import androidx.core.content.FileProvider
import id.biz.skalades.roxy.core.design.*
import id.biz.skalades.roxy.core.hardware.ImageEncoder
import id.biz.skalades.roxy.core.hardware.LocationCheckResult
import id.biz.skalades.roxy.core.hardware.LocationHelper
import id.biz.skalades.roxy.core.network.ApiResult
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.AttendanceIndexResponseDto
import id.biz.skalades.roxy.data.repository.RoxyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private object SelfieBitmapCache {
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(4096)
    private val cache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(url: String): Bitmap? = cache.get(url)
    fun put(url: String, bmp: Bitmap) {
        if (!bmp.isRecycled) cache.put(url, bmp)
    }
}

@Composable
fun AttendanceScreen(repo: RoxyRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }
    var checkingLocation by remember { mutableStateOf(false) }
    var locCheck by remember { mutableStateOf<LocationCheckResult?>(null) }
    var data by remember { mutableStateOf<AttendanceIndexResponseDto?>(null) }
    var selectedDate by remember { mutableStateOf(Formatters.todayIso()) }
    var selectedBranchId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var modalError by remember { mutableStateOf<String?>(null) }
    var pendingMode by remember { mutableStateOf("in") } // in | out
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewPhoto by remember { mutableStateOf<Pair<String, String>?>(null) } // label, url
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun refreshPermissionFlags() {
        hasLocationPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        hasCameraPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshLocation() {
        refreshPermissionFlags()
        if (!hasLocationPermission) return
        checkingLocation = true
        scope.launch {
            locCheck = LocationHelper.getFreshLocation(context)
            checkingLocation = false
        }
    }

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
            refreshLocation()
        }
    }

    fun shiftDate(deltaDays: Int) {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        runCatching { sdf.parse(selectedDate)?.let { cal.time = it } }
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        load(date = sdf.format(cal.time))
    }

    val branch = data?.branch
    val geofenceRadius = (branch?.geofenceRadius ?: 100).coerceAtLeast(1)
    val strictPolicy = branch?.strictAttendancePolicy ?: true
    val branchLat = branch?.latitude
    val branchLng = branch?.longitude
    val hasBranchCoords = branchLat != null && branchLng != null
    val currentLoc = locCheck?.location
    val distanceMeters: Int? = if (currentLoc != null && hasBranchCoords) {
        LocationHelper.calculateDistanceMeters(
            currentLoc.latitude, currentLoc.longitude,
            branchLat!!, branchLng!!
        ).roundToInt()
    } else null
    val isOutOfRange = distanceMeters != null && distanceMeters > geofenceRadius
    val isMocked = locCheck?.isMocked == true
    val canSubmitByGeofence = hasBranchCoords && currentLoc != null && !isMocked && (!strictPolicy || (distanceMeters != null && !isOutOfRange))

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = pendingPhotoFile
        if (saved && file != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    ImageEncoder.decodeOrientedBitmap(context, file, maxDimension = 960)
                }
                if (decoded != null) {
                    modalError = null
                    capturedBitmap = decoded
                    refreshLocation()
                } else {
                    isError = true
                    message = "Gagal membaca hasil foto kamera. Coba ambil ulang."
                }
                runCatching { file.delete() }
                pendingPhotoFile = null
            }
        } else {
            runCatching { file?.delete() }
            pendingPhotoFile = null
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        refreshPermissionFlags()
        val camOk = perms[Manifest.permission.CAMERA] == true || hasCameraPermission
        val locOk = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            hasLocationPermission
        if (locOk) {
            refreshLocation()
        }
        if (!camOk || !locOk) {
            isError = true
            message = when {
                !camOk && !locOk -> "Izin Kamera & Lokasi wajib diberikan. Jika ditolak permanen, buka Pengaturan Aplikasi."
                !camOk -> "Izin Kamera diperlukan untuk Absen Selfie."
                else -> "Izin Lokasi GPS wajib diberikan untuk validasi geofencing."
            }
        } else {
            isError = false
            message = "Izin Kamera & Lokasi aktif. Mengecek posisi GPS..."
        }
    }

    fun requestPermissionsNow() {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    fun launchFullResCamera() {
        runCatching {
            val photoFile = ImageEncoder.createTempSelfieFile(context)
            pendingPhotoFile = photoFile
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingPhotoFile?.let { runCatching { it.delete() } }
            pendingPhotoFile = null
            isError = true
            message = "Tidak dapat membuka kamera: ${it.localizedMessage ?: "error"}"
        }
    }

    fun startSelfie(mode: String) {
        pendingMode = mode
        refreshPermissionFlags()
        if (!hasCameraPermission || !hasLocationPermission) {
            requestPermissionsNow()
            return
        }
        if (!hasBranchCoords) {
            isError = true
            message = "Koordinat GPS cabang belum diatur. Hubungi admin terlebih dahulu."
            return
        }
        if (isMocked) {
            isError = true
            message = "Fake GPS / Mock Location terdeteksi. Matikan terlebih dahulu."
            return
        }
        if (currentLoc == null) {
            isError = true
            message = locCheck?.error ?: "Lokasi GPS belum ditemukan. Tap 'Cek Lokasi' terlebih dahulu."
            refreshLocation()
            return
        }
        if (strictPolicy && isOutOfRange) {
            isError = true
            message = "Anda berada di luar jangkauan cabang (${distanceMeters}m). Maksimal ${geofenceRadius}m."
            return
        }
        launchFullResCamera()
    }

    LaunchedEffect(Unit) {
        load()
        refreshPermissionFlags()
        if (!hasLocationPermission || !hasCameraPermission) {
            requestPermissionsNow()
        }
    }

    val baseUrl = repo.sessionStore.baseUrl

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RoxyPageHeader(
                title = "Absen Selfie",
                subtitle = if (data?.isAdmin == true) "Presensi & Monitoring Kehadiran Staff" else (branch?.name ?: "GPS & Foto Selfie"),
                trailing = { IconButton(onClick = { load() }) { Icon(Icons.Rounded.Refresh, null, tint = RoxyColors.Primary) } }
            )
        }
        if (message != null) item { RoxyBanner(message!!, isError, onDismiss = { message = null }) }
        if (loading && data == null) {
            item { RoxyLoadingBox() }
        } else {
            item {
                val (statusText, statusColor) = when {
                    !hasLocationPermission || !hasCameraPermission -> "Izin Belum Diberikan" to "amber"
                    checkingLocation -> "Mencari GPS..." to "blue"
                    isMocked -> "Fake GPS Terdeteksi" to "rose"
                    locCheck?.gpsDisabled == true -> "GPS Nonaktif" to "rose"
                    !hasBranchCoords -> "Koordinat Cabang Kosong" to "amber"
                    currentLoc == null -> "Lokasi Belum Terkunci" to "amber"
                    isOutOfRange -> "Di Luar Jangkauan (${distanceMeters}m)" to "rose"
                    else -> "Dalam Jangkauan (${distanceMeters}m)" to "emerald"
                }

                RoxyCard(
                    borderColor = when (statusColor) {
                        "emerald" -> RoxyColors.SuccessBorder
                        "rose" -> RoxyColors.DangerBorder
                        else -> RoxyColors.Border
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = when (statusColor) {
                                    "emerald" -> RoxyColors.SuccessText
                                    "rose" -> RoxyColors.DangerText
                                    else -> RoxyColors.Primary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Validasi Lokasi Cabang", style = MaterialTheme.typography.titleMedium)
                        }
                        RoxyStatusBadge(statusText, statusColor)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Radius izin: ${geofenceRadius}m · Kebijakan: ${if (strictPolicy) "Ketat (Wajib di lokasi)" else "Fleksibel"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (!hasBranchCoords) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Admin belum mengisi koordinat latitude/longitude cabang ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoxyColors.WarningText
                        )
                    } else if (locCheck?.error != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(locCheck!!.error!!, style = MaterialTheme.typography.bodyMedium, color = RoxyColors.DangerText)
                    } else if (currentLoc != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "GPS: ${"%.5f".format(currentLoc.latitude)}, ${"%.5f".format(currentLoc.longitude)} (±${currentLoc.accuracy.roundToInt()}m)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    if (!hasLocationPermission || !hasCameraPermission) {
                        Text(
                            "Izin Kamera: ${if (hasCameraPermission) "Aktif" else "Belum"} · Izin Lokasi: ${if (hasLocationPermission) "Aktif" else "Belum"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoxyColors.WarningText
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoxyPrimaryButton(
                                text = "Berikan Izin",
                                icon = Icons.Rounded.VerifiedUser,
                                modifier = Modifier.weight(1f),
                                onClick = { requestPermissionsNow() }
                            )
                            RoxySecondaryButton(
                                text = "Pengaturan",
                                icon = Icons.Rounded.Settings,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            setData(Uri.fromParts("package", context.packageName, null))
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RoxySecondaryButton(
                                text = if (checkingLocation) "Mencari..." else "Cek Lokasi",
                                icon = Icons.Rounded.GpsFixed,
                                enabled = !checkingLocation,
                                modifier = Modifier.weight(1f),
                                onClick = { refreshLocation() }
                            )
                            if (locCheck?.gpsDisabled == true) {
                                RoxyPrimaryButton(
                                    text = "Aktifkan GPS",
                                    icon = Icons.Rounded.Settings,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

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
                            enabled = today?.clockInAt == null && canSubmitByGeofence,
                            modifier = Modifier.weight(1f),
                            onClick = { startSelfie("in") }
                        )
                        RoxyPrimaryButton(
                            text = "Absen Pulang",
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            containerColor = RoxyColors.Ink,
                            enabled = today?.clockInAt != null && today.clockOutAt == null && canSubmitByGeofence,
                            modifier = Modifier.weight(1f),
                            onClick = { startSelfie("out") }
                        )
                    }
                }
            }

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

    previewPhoto?.let { (label, url) ->
        var bmp by remember(url) { mutableStateOf(SelfieBitmapCache.get(url)) }
        var failed by remember(url) { mutableStateOf(false) }
        LaunchedEffect(url) {
            if (bmp == null) {
                bmp = loadRemoteBitmap(url)
                if (bmp == null) failed = true
            }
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
            onDismiss = {
                capturedBitmap = null
                modalError = null
            }
        ) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (modalError != null) {
                    RoxyBanner(modalError!!, isError = true, onDismiss = { modalError = null })
                }
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Selfie",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.height(10.dp))
                if (currentLoc != null) {
                    RoxyKeyValueRow("Koordinat", "${"%.5f".format(currentLoc.latitude)}, ${"%.5f".format(currentLoc.longitude)}")
                    distanceMeters?.let {
                        RoxyKeyValueRow(
                            "Jarak ke Cabang",
                            "${it}m / maks ${geofenceRadius}m",
                            if (isOutOfRange) RoxyColors.DangerText else RoxyColors.SuccessText,
                            bold = true
                        )
                    }
                } else {
                    Text("Menunggu sinyal GPS yang valid...", color = RoxyColors.DangerText, style = MaterialTheme.typography.bodyMedium)
                }
                if (isMocked) {
                    Text("Fake GPS terdeteksi! Pengiriman diblokir.", color = RoxyColors.DangerText, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoxySecondaryButton("Ulang", modifier = Modifier.weight(1f), onClick = {
                        capturedBitmap = null
                        modalError = null
                        startSelfie(pendingMode)
                    })
                    RoxyPrimaryButton(
                        text = "Kirim Absen",
                        loading = submitting,
                        enabled = canSubmitByGeofence,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val loc = currentLoc ?: run {
                                modalError = "Lokasi GPS tidak valid."
                                return@RoxyPrimaryButton
                            }
                            modalError = null
                            submitting = true
                            scope.launch {
                                val dataUrl = withContext(Dispatchers.Default) {
                                    ImageEncoder.bitmapToDataUrl(bmp)
                                }
                                val res = if (pendingMode == "in") {
                                    repo.clockIn(dataUrl, loc.latitude, loc.longitude)
                                } else {
                                    repo.clockOut(dataUrl, loc.latitude, loc.longitude)
                                }
                                when (res) {
                                    is ApiResult.Success -> {
                                        isError = false
                                        message = res.message ?: "Absen berhasil!"
                                        capturedBitmap = null
                                        modalError = null
                                        load()
                                    }
                                    is ApiResult.Error -> {
                                        modalError = res.message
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
    var bitmap by remember(fullUrl) { mutableStateOf(fullUrl?.let { SelfieBitmapCache.get(it) }) }

    LaunchedEffect(fullUrl) {
        if (fullUrl != null && bitmap == null) {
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
    SelfieBitmapCache.get(url)?.let { return@withContext it }
    runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 10000
            doInput = true
            connect()
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
            if (bmp != null) SelfieBitmapCache.put(url, bmp)
            bmp
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
