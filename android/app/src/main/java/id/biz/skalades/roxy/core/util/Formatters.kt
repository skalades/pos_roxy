package id.biz.skalades.roxy.core.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val idLocale = Locale("in", "ID")
    private val currencyFormat = NumberFormat.getNumberInstance(idLocale).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    fun rupiah(amount: Double?): String {
        val value = amount ?: 0.0
        val sign = if (value < 0) "-" else ""
        return "${sign}Rp ${currencyFormat.format(kotlin.math.abs(value))}"
    }

    fun rupiah(amount: Int?): String = rupiah(amount?.toDouble() ?: 0.0)

    fun roleLabel(role: String?): String = when (role) {
        "super_admin" -> "Super Admin"
        "admin" -> "Admin"
        "manager" -> "Manager"
        "cashier" -> "Kasir"
        "barber" -> "Barber"
        "nail_technician" -> "Nail Technician"
        else -> role ?: "-"
    }

    fun paymentLabel(method: String?): String = when (method?.lowercase()) {
        "cash" -> "Tunai"
        "qris" -> "QRIS"
        "transfer" -> "Transfer Bank"
        "debit" -> "Kartu Debit"
        "credit" -> "Kartu Kredit"
        "ewallet", "e-wallet" -> "E-Wallet"
        else -> method?.replaceFirstChar { it.uppercase() } ?: "-"
    }

    fun shortDateTime(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        return iso
            .replace("T", " ")
            .substringBefore(".")
            .substringBefore("+")
            .take(16)
    }

    fun shortDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        return iso.take(10)
    }

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentYearMonth(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun startOfMonthIso(): String {
        val ym = currentYearMonth()
        return "$ym-01"
    }
}
