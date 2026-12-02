package com.example.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    fun formatMoney(
        amount: BigDecimal,
        currencyCode: String,
        localeMode: NumberLocaleMode = NumberLocaleMode.INDONESIAN
    ): String {
        val descriptor = SupportedCurrencies.byCode(currencyCode)
        val scale = descriptor.defaultDecimalPlaces
        val rounded = amount.setScale(scale, RoundingMode.HALF_UP)

        val symbols = when (localeMode) {
            NumberLocaleMode.INDONESIAN -> DecimalFormatSymbols(Locale("id", "ID")).apply {
                groupingSeparator = '.'
                decimalSeparator = ','
            }
            NumberLocaleMode.INTERNATIONAL -> DecimalFormatSymbols(Locale.US).apply {
                groupingSeparator = ','
                decimalSeparator = '.'
            }
        }
        val pattern = if (scale == 0) "#,##0" else "#,##0." + "0".repeat(scale)
        val df = DecimalFormat(pattern, symbols)
        val formattedNumber = df.format(rounded)
        return "${descriptor.symbol} $formattedNumber"
    }

    fun formatQuantity(qty: BigDecimal): String {
        val stripped = qty.stripTrailingZeros()
        return if (stripped.scale() <= 0) stripped.toPlainString() else stripped.toPlainString()
    }

    fun formatDate(millis: Long, pattern: String = "dd MMM yyyy"): String {
        return try {
            val sdf = SimpleDateFormat(pattern, Locale("id", "ID"))
            sdf.format(Date(millis))
        } catch (_: Exception) {
            SimpleDateFormat("dd/MM/yyyy", Locale("id", "ID")).format(Date(millis))
        }
    }
}

object TerbilangHelper {
    private val units = arrayOf(
        "", "Satu", "Dua", "Tiga", "Empat", "Lima",
        "Enam", "Tujuh", "Delapan", "Sembilan", "Sepuluh", "Sebelas"
    )

    fun toTerbilang(amount: BigDecimal, currencyCode: String): String {
        val positive = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val whole = positive.toBigInteger().toLong()
        val cents = positive.remainder(BigDecimal.ONE).movePointRight(2).toInt()

        val currencyUnit = when (currencyCode.uppercase()) {
            "IDR" -> "Rupiah"
            "USD" -> "Dolar Amerika"
            "EUR" -> "Euro"
            "MYR" -> "Ringgit Malaysia"
            "SGD" -> "Dolar Singapura"
            "JPY" -> "Yen Jepang"
            "GBP" -> "Pound Sterling"
            "SAR" -> "Riyal Saudi"
            else -> currencyCode.uppercase()
        }

        val words = if (whole == 0L) "Nol" else convertLong(whole).trim().replace(Regex("\\s+"), " ")
        return if (cents > 0 && currencyCode.uppercase() != "IDR" && currencyCode.uppercase() != "JPY") {
            val centWords = convertLong(cents.toLong()).trim().replace(Regex("\\s+"), " ")
            "$words $currencyUnit $centWords Sen"
        } else {
            "$words $currencyUnit"
        }
    }

    private fun convertLong(n: Long): String {
        return when {
            n < 12L -> units[n.toInt()]
            n < 20L -> "${convertLong(n - 10L)} Belas"
            n < 100L -> "${convertLong(n / 10L)} Puluh ${convertLong(n % 10L)}"
            n < 200L -> "Seratus ${convertLong(n - 100L)}"
            n < 1000L -> "${convertLong(n / 100L)} Ratus ${convertLong(n % 100L)}"
            n < 2000L -> "Seribu ${convertLong(n - 1000L)}"
            n < 1_000_000L -> "${convertLong(n / 1000L)} Ribu ${convertLong(n % 1000L)}"
            n < 1_000_000_000L -> "${convertLong(n / 1_000_000L)} Juta ${convertLong(n % 1_000_000L)}"
            n < 1_000_000_000_000L -> "${convertLong(n / 1_000_000_000L)} Miliar ${convertLong(n % 1_000_000_000L)}"
            else -> "${convertLong(n / 1_000_000_000_000L)} Triliun ${convertLong(n % 1_000_000_000_000L)}"
        }
    }
}
