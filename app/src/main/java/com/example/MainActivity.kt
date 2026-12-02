package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.InvoiceWithDetails
import com.example.engine.PrintAndShareHelper
import com.example.model.PdfPaperSize
import com.example.ui.MainViewModel
import com.example.ui.screens.CompanyIdentityScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoiceEditorScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ReceiptsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RizzInvoiceTheme
import kotlinx.coroutines.launch

object Routes {
    const val DASHBOARD = "dashboard"
    const val INVOICES = "invoices"
    const val CUSTOMERS = "customers"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val INVOICE_EDITOR = "invoice_editor/{invoiceId}"
    const val COMPANY_IDENTITY = "company_identity"
    const val RECEIPTS = "receipts"

    fun invoiceEditor(id: Long? = null): String = "invoice_editor/${id ?: 0L}"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    BottomNavTab(Routes.DASHBOARD, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    BottomNavTab(Routes.INVOICES, "Invoice", Icons.Filled.Description, Icons.Outlined.Description),
    BottomNavTab(Routes.CUSTOMERS, "Pelanggan", Icons.Filled.People, Icons.Outlined.People),
    BottomNavTab(Routes.REPORTS, "Laporan", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    BottomNavTab(Routes.SETTINGS, "Pengaturan", Icons.Filled.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            RizzInvoiceTheme(themeMode = preferences.themeMode) {
                RizzInvoiceMainApp(activity = this, viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RizzInvoiceMainApp(
    activity: ComponentActivity,
    viewModel: MainViewModel
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val companyProfile by viewModel.companyProfile.collectAsStateWithLifecycle()
    val signatures by viewModel.signatures.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val receipts by viewModel.receipts.collectAsStateWithLifecycle()
    val exchangeRates by viewModel.exchangeRates.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var pendingPdfSave by remember { mutableStateOf<Pair<InvoiceWithDetails, PdfPaperSize>?>(null) }
    var openCustomerDialogOnNav by remember { mutableStateOf(false) }
    var openReceiptDialogOnNav by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pending = pendingPdfSave
        if (uri != null && pending != null) {
            viewModel.saveInvoicePdfToSaf(pending.first, pending.second, uri)
        }
        pendingPdfSave = null
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStack?.destination?.route
    val showPrimaryNav = currentRoute in primaryTabs.map { it.route }

    val topTitle = when (currentRoute) {
        Routes.DASHBOARD -> "RIZZ INVOICE PRO"
        Routes.INVOICES -> "Daftar Invoice"
        Routes.CUSTOMERS -> "Pelanggan"
        Routes.REPORTS -> "Laporan Keuangan"
        Routes.SETTINGS -> "Pengaturan"
        else -> "RIZZ INVOICE PRO"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (showPrimaryNav) {
                    TopAppBar(
                        title = {
                            Text(
                                text = topTitle,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            },
            bottomBar = {
                if (showPrimaryNav && !useNavRail) {
                    NavigationBar {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showPrimaryNav && useNavRail) {
                    NavigationRail {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.DASHBOARD
                    ) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                summary = dashboardSummary,
                                companyProfile = companyProfile,
                                preferences = preferences,
                                onCreateInvoice = { navController.navigate(Routes.invoiceEditor(null)) },
                                onCreateReceipt = {
                                    openReceiptDialogOnNav = true
                                    navController.navigate(Routes.RECEIPTS)
                                },
                                onAddCustomer = {
                                    openCustomerDialogOnNav = true
                                    navController.navigate(Routes.CUSTOMERS) {
                                        popUpTo(Routes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenCompanyIdentity = { navController.navigate(Routes.COMPANY_IDENTITY) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEditor(id)) },
                                onViewAllInvoices = {
                                    navController.navigate(Routes.INVOICES) {
                                        popUpTo(Routes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }

                        composable(Routes.INVOICES) {
                            InvoicesScreen(
                                invoices = invoices,
                                preferences = preferences,
                                onCreateInvoice = { navController.navigate(Routes.invoiceEditor(null)) },
                                onEditInvoice = { id -> navController.navigate(Routes.invoiceEditor(id)) },
                                onDuplicateInvoice = { id -> viewModel.duplicateInvoice(id) },
                                onDeleteInvoice = { id -> viewModel.deleteInvoice(id) },
                                onMarkPaid = { id, method, receiver, receipt ->
                                    viewModel.markAsPaid(id, method, receiver, receipt)
                                },
                                onRecordPayment = { id, amount, method, notes, receiver, receipt ->
                                    viewModel.recordPayment(id, amount, method, notes, receiver, receipt)
                                },
                                onExportPdf = { details, size, action ->
                                    viewModel.exportAndActionInvoicePdf(details, size, action)
                                },
                                onPrintPdf = { details, size ->
                                    scope.launch {
                                        val file = viewModel.generateInvoicePdfFile(details, size)
                                        PrintAndShareHelper.printPdfFile(
                                            activity,
                                            file,
                                            "Invoice ${details.invoice.invoiceNumber}"
                                        )
                                    }
                                },
                                onSavePdfToDevice = { details, size ->
                                    pendingPdfSave = details to size
                                    val safe = details.invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    savePdfLauncher.launch("Invoice_${safe}_${size.name}.pdf")
                                }
                            )
                        }

                        composable(Routes.CUSTOMERS) {
                            CustomersScreen(
                                customers = customers,
                                invoices = invoices,
                                preferences = preferences,
                                openNewDialogInitially = openCustomerDialogOnNav,
                                onConsumeInitialDialog = { openCustomerDialogOnNav = false },
                                onSaveCustomer = { viewModel.saveCustomer(it) },
                                onDeleteCustomer = { viewModel.deleteCustomer(it) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEditor(id)) }
                            )
                        }

                        composable(Routes.REPORTS) {
                            ReportsScreen(
                                invoices = invoices,
                                preferences = preferences,
                                onExportPdf = { periodLabel, rev, rec, list ->
                                    viewModel.exportReportPdf(periodLabel, rev, rec, list)
                                },
                                onExportCsv = { list -> viewModel.exportReportCsv(list) }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                exchangeRates = exchangeRates,
                                onUpdatePreferences = { viewModel.updatePreferences(it) },
                                onSaveManualRate = { code, rate -> viewModel.saveManualRate(code, rate) },
                                onSyncOnlineRates = { viewModel.syncOnlineRates() },
                                onOpenCompanyIdentity = { navController.navigate(Routes.COMPANY_IDENTITY) },
                                onOpenReceipts = { navController.navigate(Routes.RECEIPTS) },
                                onExportBackupUri = { uri -> viewModel.exportBackupToUri(uri) },
                                onImportBackupUri = { uri -> viewModel.importBackupFromUri(uri) }
                            )
                        }

                        composable(
                            route = Routes.INVOICE_EDITOR,
                            arguments = listOf(navArgument("invoiceId") { type = NavType.LongType })
                        ) { entry ->
                            val idArg = entry.arguments?.getLong("invoiceId") ?: 0L
                            InvoiceEditorScreen(
                                invoiceId = if (idArg > 0L) idArg else null,
                                companyProfile = companyProfile,
                                signatures = signatures,
                                customers = customers,
                                preferences = preferences,
                                loadInvoice = { id -> viewModel.loadInvoice(id) },
                                previewNextInvoiceNumber = { dt -> viewModel.getNextInvoiceNumber(dt) },
                                computeRateToBase = { f, t -> viewModel.computeRateToBase(f, t) },
                                onSaveInvoice = { inv, items, consumeSeq, onDone ->
                                    viewModel.saveInvoice(inv, items, consumeSeq, onDone)
                                },
                                onExportPdf = { details, size, action ->
                                    viewModel.exportAndActionInvoicePdf(details, size, action)
                                },
                                onPrintPdf = { details, size ->
                                    scope.launch {
                                        val file = viewModel.generateInvoicePdfFile(details, size)
                                        PrintAndShareHelper.printPdfFile(
                                            activity,
                                            file,
                                            "Invoice ${details.invoice.invoiceNumber}"
                                        )
                                    }
                                },
                                onSavePdfToDevice = { details, size ->
                                    pendingPdfSave = details to size
                                    val safe = details.invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                    savePdfLauncher.launch("Invoice_${safe}_${size.name}.pdf")
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.COMPANY_IDENTITY) {
                            CompanyIdentityScreen(
                                profile = companyProfile,
                                signatures = signatures,
                                onSaveProfile = { viewModel.saveCompanyProfile(it) },
                                onUploadLogo = { uri -> viewModel.uploadLogo(uri) },
                                onUploadStamp = { uri -> viewModel.uploadStamp(uri) },
                                onUploadSignature = { uri, label, sName, sTitle ->
                                    viewModel.uploadSignatureImage(uri, label, sName, sTitle)
                                },
                                onSaveDrawnSignature = { bmp, label, sName, sTitle ->
                                    viewModel.saveDrawnSignature(bmp, label, sName, sTitle)
                                },
                                onSelectActiveSignature = { sig -> viewModel.setActiveSignature(sig) },
                                onDeleteSignature = { id -> viewModel.deleteSignature(id) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(Routes.RECEIPTS) {
                            ReceiptsScreen(
                                receipts = receipts,
                                invoices = invoices,
                                companyProfile = companyProfile,
                                signatures = signatures,
                                preferences = preferences,
                                openCreatorInitially = openReceiptDialogOnNav,
                                onConsumeInitialDialog = { openReceiptDialogOnNav = false },
                                onSaveReceipt = { r -> viewModel.saveReceipt(r) },
                                onDeleteReceipt = { id -> viewModel.deleteReceipt(id) },
                                onActionPdf = { r, action -> viewModel.exportAndActionReceiptPdf(r, action) },
                                onPrintReceipt = { r ->
                                    scope.launch {
                                        val file = viewModel.generateReceiptPdfFile(r)
                                        PrintAndShareHelper.printPdfFile(
                                            activity,
                                            file,
                                            "Kwitansi ${r.receiptNumber}"
                                        )
                                    }
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    if (isBusy) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
