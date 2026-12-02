package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ExchangeRateMode
import com.example.model.NumberLocaleMode
import com.example.model.TemplateStyle
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rizz_invoice_prefs")

data class AppPreferences(
    val invoicePrefix: String = "INV",
    val invoiceFormatPattern: String = "{PREFIX}/{YEAR}{MONTH}/{SEQ}",
    val nextInvoiceSeq: Int = 1,
    val receiptPrefix: String = "KWT",
    val nextReceiptSeq: Int = 1,
    val defaultCurrencyCode: String = "IDR",
    val baseCurrencyCode: String = "IDR",
    val exchangeRateMode: ExchangeRateMode = ExchangeRateMode.MANUAL,
    val dateFormatPattern: String = "dd MMM yyyy",
    val numberLocaleMode: NumberLocaleMode = NumberLocaleMode.INDONESIAN,
    val defaultTaxPercent: Double = 11.0,
    val defaultDiscountPercent: Double = 0.0,
    val defaultTemplate: TemplateStyle = TemplateStyle.CORPORATE_BLUE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val INVOICE_PREFIX = stringPreferencesKey("invoice_prefix")
        val INVOICE_FORMAT = stringPreferencesKey("invoice_format")
        val NEXT_INVOICE_SEQ = intPreferencesKey("next_invoice_seq")
        val RECEIPT_PREFIX = stringPreferencesKey("receipt_prefix")
        val NEXT_RECEIPT_SEQ = intPreferencesKey("next_receipt_seq")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val BASE_CURRENCY = stringPreferencesKey("base_currency")
        val FX_MODE = stringPreferencesKey("fx_mode")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val NUMBER_LOCALE = stringPreferencesKey("number_locale")
        val DEFAULT_TAX = doublePreferencesKey("default_tax")
        val DEFAULT_DISCOUNT = doublePreferencesKey("default_discount")
        val DEFAULT_TEMPLATE = stringPreferencesKey("default_template")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            invoicePrefix = prefs[Keys.INVOICE_PREFIX] ?: "INV",
            invoiceFormatPattern = prefs[Keys.INVOICE_FORMAT] ?: "{PREFIX}/{YEAR}{MONTH}/{SEQ}",
            nextInvoiceSeq = prefs[Keys.NEXT_INVOICE_SEQ] ?: 1,
            receiptPrefix = prefs[Keys.RECEIPT_PREFIX] ?: "KWT",
            nextReceiptSeq = prefs[Keys.NEXT_RECEIPT_SEQ] ?: 1,
            defaultCurrencyCode = prefs[Keys.DEFAULT_CURRENCY] ?: "IDR",
            baseCurrencyCode = prefs[Keys.BASE_CURRENCY] ?: "IDR",
            exchangeRateMode = runCatching {
                ExchangeRateMode.valueOf(prefs[Keys.FX_MODE] ?: ExchangeRateMode.MANUAL.name)
            }.getOrDefault(ExchangeRateMode.MANUAL),
            dateFormatPattern = prefs[Keys.DATE_FORMAT] ?: "dd MMM yyyy",
            numberLocaleMode = runCatching {
                NumberLocaleMode.valueOf(prefs[Keys.NUMBER_LOCALE] ?: NumberLocaleMode.INDONESIAN.name)
            }.getOrDefault(NumberLocaleMode.INDONESIAN),
            defaultTaxPercent = prefs[Keys.DEFAULT_TAX] ?: 11.0,
            defaultDiscountPercent = prefs[Keys.DEFAULT_DISCOUNT] ?: 0.0,
            defaultTemplate = runCatching {
                TemplateStyle.valueOf(prefs[Keys.DEFAULT_TEMPLATE] ?: TemplateStyle.CORPORATE_BLUE.name)
            }.getOrDefault(TemplateStyle.CORPORATE_BLUE),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)
        )
    }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        val current = getSnapshot()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[Keys.INVOICE_PREFIX] = updated.invoicePrefix
            prefs[Keys.INVOICE_FORMAT] = updated.invoiceFormatPattern
            prefs[Keys.NEXT_INVOICE_SEQ] = updated.nextInvoiceSeq
            prefs[Keys.RECEIPT_PREFIX] = updated.receiptPrefix
            prefs[Keys.NEXT_RECEIPT_SEQ] = updated.nextReceiptSeq
            prefs[Keys.DEFAULT_CURRENCY] = updated.defaultCurrencyCode
            prefs[Keys.BASE_CURRENCY] = updated.baseCurrencyCode
            prefs[Keys.FX_MODE] = updated.exchangeRateMode.name
            prefs[Keys.DATE_FORMAT] = updated.dateFormatPattern
            prefs[Keys.NUMBER_LOCALE] = updated.numberLocaleMode.name
            prefs[Keys.DEFAULT_TAX] = updated.defaultTaxPercent
            prefs[Keys.DEFAULT_DISCOUNT] = updated.defaultDiscountPercent
            prefs[Keys.DEFAULT_TEMPLATE] = updated.defaultTemplate.name
            prefs[Keys.THEME_MODE] = updated.themeMode.name
        }
    }

    suspend fun incrementInvoiceSequence(): Int {
        var usedSeq = 1
        context.dataStore.edit { prefs ->
            usedSeq = prefs[Keys.NEXT_INVOICE_SEQ] ?: 1
            prefs[Keys.NEXT_INVOICE_SEQ] = usedSeq + 1
        }
        return usedSeq
    }

    suspend fun incrementReceiptSequence(): Int {
        var usedSeq = 1
        context.dataStore.edit { prefs ->
            usedSeq = prefs[Keys.NEXT_RECEIPT_SEQ] ?: 1
            prefs[Keys.NEXT_RECEIPT_SEQ] = usedSeq + 1
        }
        return usedSeq
    }
}
