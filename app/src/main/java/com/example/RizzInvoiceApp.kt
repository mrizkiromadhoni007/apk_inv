package com.example

import android.app.Application
import com.example.data.InvoiceRepository
import com.example.data.local.AppDatabase
import com.example.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RizzInvoiceApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
    val invoiceRepository: InvoiceRepository by lazy {
        InvoiceRepository(this, database, preferencesRepository)
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            invoiceRepository.ensureDefaultsInitialized()
        }
    }
}
