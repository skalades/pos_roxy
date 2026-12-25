package id.biz.skalades.roxy.core.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val currencyFormatThreadLocal = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(idLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
    }

    private val isoDateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val yearMonthRegex = Regex("""^\d{4}-(0[1-9]|1[0-2])$""")

    fun rupiah(amount: Double?): String {
        val value = amount ?: 0.0
        val sign = if (value < 0) "-" else ""
        val nf = currencyFormatThreadLocal.get() ?: NumberFormat.getNumberInstance(idLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        return "${sign}Rp ${nf.format(abs(value))}"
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

    fun offsetDaysFromTodayIso(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun currentYearMonth(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun startOfMonthIso(yearMonth: String = currentYearMonth()): String {
        return "${yearMonth}-01"
    }

    fun endOfMonthIso(yearMonth: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val cal = Calendar.getInstance()
        return runCatching {
            val parts = yearMonth.split("-")
            val year = parts[0].toInt()
            val month = parts[1].toInt() - 1
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, month)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, maxDay)
            sdf.format(cal.time)
        }.getOrElse { "${yearMonth}-28" }
    }

    fun isValidIsoDate(date: String): Boolean {
        if (!isoDateRegex.matches(date)) return false
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return runCatching { sdf.parse(date) != null }.getOrDefault(false)
    }

    fun isValidYearMonth(ym: String): Boolean = yearMonthRegex.matches(ym)
}
