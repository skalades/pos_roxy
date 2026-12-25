package id.biz.skalades.roxy.core.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import id.biz.skalades.roxy.core.util.Formatters
import id.biz.skalades.roxy.data.model.ShiftReportDataDto
import id.biz.skalades.roxy.data.model.TransactionDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

object ThermalPrinterManager {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun pairedDevices(context: Context): List<BluetoothDevice> {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null || !adapter.isEnabled) return emptyList()
        return adapter.bondedDevices?.toList().orEmpty()
    }

    fun isBluetoothEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter?.isEnabled == true
    }

    @SuppressLint("MissingPermission")
    suspend fun printRaw(context: Context, deviceAddress: String, data: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    ?: error("Bluetooth tidak tersedia di perangkat ini.")
                val adapter = manager.adapter ?: error("Bluetooth tidak tersedia di perangkat ini.")
                if (!adapter.isEnabled) error("Bluetooth belum diaktifkan.")
                runCatching { adapter.cancelDiscovery() }

                val device = adapter.getRemoteDevice(deviceAddress)
                device.createRfcommSocketToServiceRecord(SPP_UUID).use { socket ->
                    socket.connect()
                    socket.outputStream.apply {
                        write(data)
                        flush()
                    }
                    Unit
                }
            }
        }

    private fun sanitize(text: String): String =
        text.replace("\r", " ")
            .replace("\n", " ")
            .replace(Regex("[^\\x20-\\x7E]"), " ")

    private fun ByteArrayOutputStream.writeEscPosRow(left: String, right: String, width: Int = 32) {
        val safeLeft = sanitize(left)
        val safeRight = sanitize(right)
        val formatted = if (safeRight.length >= width) {
            "$safeLeft\n${safeRight.padStart(width)}"
        } else {
            val maxLeft = (width - safeRight.length - 1).coerceAtLeast(0)
            val l = if (maxLeft > 0) safeLeft.take(maxLeft) else ""
            val spaces = (width - l.length - safeRight.length).coerceAtLeast(1)
            l + " ".repeat(spaces) + safeRight
        }
        write("$formatted\n".toByteArray(Charsets.US_ASCII))
    }

    private fun ByteArrayOutputStream.writeEscPosLine(text: String) {
        write("${sanitize(text)}\n".toByteArray(Charsets.US_ASCII))
    }

    private fun ByteArrayOutputStream.writeCmd(vararg bytes: Int) {
        bytes.forEach { write(it) }
    }

    fun buildTransactionReceipt(trx: TransactionDto, appName: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.apply {
            writeCmd(0x1B, 0x40)       // Init
            writeCmd(0x1B, 0x61, 0x01) // Center
            writeCmd(0x1B, 0x45, 0x01) // Bold on
            writeEscPosLine(appName.uppercase())
            writeCmd(0x1B, 0x45, 0x00) // Bold off
            trx.branch?.name?.let { writeEscPosLine(it) }
            trx.branch?.address?.let { writeEscPosLine(it) }
            trx.branch?.phone?.let { writeEscPosLine("Telp: $it") }
            writeEscPosLine("--------------------------------")
            writeCmd(0x1B, 0x61, 0x00) // Left
            writeEscPosLine("No   : ${trx.transactionNumber ?: "-"}")
            writeEscPosLine("Tgl  : ${Formatters.shortDateTime(trx.createdAt)}")
            writeEscPosLine("Kasir: ${trx.cashier?.name ?: "-"}")
            trx.customer?.name?.let { writeEscPosLine("Cust : $it") }
            writeEscPosLine("--------------------------------")
            trx.items.orEmpty().forEach { item ->
                writeEscPosLine(item.itemName ?: "-")
                val staff = listOfNotNull(item.barber?.name, item.nailTechnician?.name).joinToString(", ")
                if (staff.isNotBlank()) writeEscPosLine("  Staff: $staff")
                writeEscPosRow("${item.quantity} x ${Formatters.rupiah(item.unitPrice)}", Formatters.rupiah(item.totalPrice))
            }
            writeEscPosLine("--------------------------------")
            writeEscPosRow("Subtotal", Formatters.rupiah(trx.subtotal))
            if ((trx.discountAmount ?: 0.0) > 0) writeEscPosRow("Diskon", "-${Formatters.rupiah(trx.discountAmount)}")
            if ((trx.taxAmount ?: 0.0) > 0) writeEscPosRow("Pajak", Formatters.rupiah(trx.taxAmount))
            writeCmd(0x1B, 0x45, 0x01)
            writeEscPosRow("TOTAL", Formatters.rupiah(trx.totalAmount))
            writeCmd(0x1B, 0x45, 0x00)
            writeEscPosRow("Bayar (${Formatters.paymentLabel(trx.paymentMethod)})", Formatters.rupiah(trx.amountPaid))
            writeEscPosRow("Kembali", Formatters.rupiah(trx.changeAmount))
            writeEscPosLine("--------------------------------")
            writeCmd(0x1B, 0x61, 0x01)
            writeEscPosLine("Terima kasih atas kunjungan Anda")
            write("\n\n\n".toByteArray(Charsets.US_ASCII))
        }
        return out.toByteArray()
    }

    fun buildShiftReport(report: ShiftReportDataDto, appName: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.apply {
            writeCmd(0x1B, 0x40)
            writeCmd(0x1B, 0x61, 0x01)
            writeCmd(0x1B, 0x45, 0x01)
            writeEscPosLine("LAPORAN TUTUP SHIFT")
            writeEscPosLine(appName.uppercase())
            writeCmd(0x1B, 0x45, 0x00)
            writeEscPosLine("--------------------------------")
            writeCmd(0x1B, 0x61, 0x00)
            report.branchName?.let { writeEscPosLine("Cabang: $it") }
            report.cashierName?.let { writeEscPosLine("Kasir : $it") }
            writeEscPosLine("Buka  : ${Formatters.shortDateTime(report.openedAt)}")
            writeEscPosLine("Tutup : ${Formatters.shortDateTime(report.closedAt)}")
            writeEscPosLine("--------------------------------")
            writeEscPosRow("Modal Awal", Formatters.rupiah(report.openingBalance))
            writeEscPosRow("Penj. Tunai", Formatters.rupiah(report.cashSales))
            writeEscPosRow("Pengeluaran", "-${Formatters.rupiah(report.cashExpenses)}")
            writeEscPosRow("Total Jasa", Formatters.rupiah(report.servicesTotal))
            writeEscPosRow("Total Produk", Formatters.rupiah(report.productsTotal))
            writeEscPosRow("Total Diskon", Formatters.rupiah(report.totalDiscount))
            writeEscPosLine("--------------------------------")
            writeCmd(0x1B, 0x45, 0x01)
            writeEscPosRow("Seharusnya", Formatters.rupiah(report.expectedBalance))
            writeEscPosRow("Uang Laci", Formatters.rupiah(report.closingBalance))
            writeEscPosRow("Selisih", Formatters.rupiah(report.difference))
            writeCmd(0x1B, 0x45, 0x00)
            if (!report.barberCommissions.isNullOrEmpty()) {
                writeEscPosLine("--------------------------------")
                writeEscPosLine("KOMISI STAFF:")
                report.barberCommissions.forEach {
                    writeEscPosRow(it.name ?: "-", Formatters.rupiah(it.total))
                }
            }
            write("\n\n\n".toByteArray(Charsets.US_ASCII))
        }
        return out.toByteArray()
    }
}
