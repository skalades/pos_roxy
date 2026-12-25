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
        return adapter?.bondedDevices?.toList().orEmpty()
    }

    @SuppressLint("MissingPermission")
    suspend fun printRaw(context: Context, deviceAddress: String, data: ByteArray): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                    ?: error("Bluetooth tidak tersedia")
                val adapter = manager.adapter ?: error("Bluetooth tidak aktif")
                val device = adapter.getRemoteDevice(deviceAddress)
                val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                socket.outputStream.use { out ->
                    out.write(data)
                    out.flush()
                }
                socket.close()
            }
        }

    fun buildTransactionReceipt(trx: TransactionDto, appName: String): ByteArray {
        val out = ByteArrayOutputStream()
        fun cmd(vararg bytes: Int) { bytes.forEach { out.write(it) } }
        fun line(text: String) { out.write("$text\n".toByteArray(Charsets.UTF_8)) }
        fun row(left: String, right: String, width: Int = 32) {
            val l = left.take(width - right.length - 1)
            val spaces = (width - l.length - right.length).coerceAtLeast(1)
            line(l + " ".repeat(spaces) + right)
        }

        cmd(0x1B, 0x40)       // Init
        cmd(0x1B, 0x61, 0x01) // Center
        cmd(0x1B, 0x45, 0x01) // Bold on
        line(appName.uppercase())
        cmd(0x1B, 0x45, 0x00) // Bold off
        trx.branch?.name?.let { line(it) }
        trx.branch?.address?.let { line(it) }
        trx.branch?.phone?.let { line("Telp: $it") }
        line("--------------------------------")
        cmd(0x1B, 0x61, 0x00) // Left
        line("No   : ${trx.transactionNumber ?: "-"}")
        line("Tgl  : ${Formatters.shortDateTime(trx.createdAt)}")
        line("Kasir: ${trx.cashier?.name ?: "-"}")
        trx.customer?.name?.let { line("Cust : $it") }
        line("--------------------------------")
        trx.items.orEmpty().forEach { item ->
            line(item.itemName ?: "-")
            val staff = listOfNotNull(item.barber?.name, item.nailTechnician?.name).joinToString(", ")
            if (staff.isNotBlank()) line("  Staff: $staff")
            row("${item.quantity} x ${Formatters.rupiah(item.unitPrice)}", Formatters.rupiah(item.totalPrice))
        }
        line("--------------------------------")
        row("Subtotal", Formatters.rupiah(trx.subtotal))
        if ((trx.discountAmount ?: 0.0) > 0) row("Diskon", "-${Formatters.rupiah(trx.discountAmount)}")
        if ((trx.taxAmount ?: 0.0) > 0) row("Pajak", Formatters.rupiah(trx.taxAmount))
        cmd(0x1B, 0x45, 0x01)
        row("TOTAL", Formatters.rupiah(trx.totalAmount))
        cmd(0x1B, 0x45, 0x00)
        row("Bayar (${Formatters.paymentLabel(trx.paymentMethod)})", Formatters.rupiah(trx.amountPaid))
        row("Kembali", Formatters.rupiah(trx.changeAmount))
        line("--------------------------------")
        cmd(0x1B, 0x61, 0x01)
        line("Terima kasih atas kunjungan Anda")
        line("\n\n\n")
        return out.toByteArray()
    }

    fun buildShiftReport(report: ShiftReportDataDto, appName: String): ByteArray {
        val out = ByteArrayOutputStream()
        fun cmd(vararg bytes: Int) { bytes.forEach { out.write(it) } }
        fun line(text: String) { out.write("$text\n".toByteArray(Charsets.UTF_8)) }
        fun row(left: String, right: String, width: Int = 32) {
            val l = left.take(width - right.length - 1)
            val spaces = (width - l.length - right.length).coerceAtLeast(1)
            line(l + " ".repeat(spaces) + right)
        }

        cmd(0x1B, 0x40)
        cmd(0x1B, 0x61, 0x01)
        cmd(0x1B, 0x45, 0x01)
        line("LAPORAN TUTUP SHIFT")
        line(appName.uppercase())
        cmd(0x1B, 0x45, 0x00)
        line("--------------------------------")
        cmd(0x1B, 0x61, 0x00)
        report.branchName?.let { line("Cabang: $it") }
        report.cashierName?.let { line("Kasir : $it") }
        line("Buka  : ${Formatters.shortDateTime(report.openedAt)}")
        line("Tutup : ${Formatters.shortDateTime(report.closedAt)}")
        line("--------------------------------")
        row("Modal Awal", Formatters.rupiah(report.openingBalance))
        row("Penj. Tunai", Formatters.rupiah(report.cashSales))
        row("Pengeluaran", "-${Formatters.rupiah(report.cashExpenses)}")
        row("Total Jasa", Formatters.rupiah(report.servicesTotal))
        row("Total Produk", Formatters.rupiah(report.productsTotal))
        row("Total Diskon", Formatters.rupiah(report.totalDiscount))
        line("--------------------------------")
        cmd(0x1B, 0x45, 0x01)
        row("Seharusnya", Formatters.rupiah(report.expectedBalance))
        row("Uang Laci", Formatters.rupiah(report.closingBalance))
        row("Selisih", Formatters.rupiah(report.difference))
        cmd(0x1B, 0x45, 0x00)
        if (!report.barberCommissions.isNullOrEmpty()) {
            line("--------------------------------")
            line("KOMISI STAFF:")
            report.barberCommissions.forEach {
                row(it.name ?: "-", Formatters.rupiah(it.total))
            }
        }
        line("\n\n\n")
        return out.toByteArray()
    }
}
