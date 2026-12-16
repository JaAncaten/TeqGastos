package cl.duoc.teqgastos.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.duoc.teqgastos.ui.components.AppDrawerContent
import cl.duoc.teqgastos.ui.components.TeqTopBar
import cl.duoc.teqgastos.ui.screens.*
import cl.duoc.teqgastos.ui.theme.TeqGastosTheme
import cl.duoc.teqgastos.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val user = viewModel.currentUser
    val screen = viewModel.currentScreen
    val notice = viewModel.noticeMessage
    val reports = viewModel.getReports()
    val currentReport = reports.firstOrNull { it.id == viewModel.currentReportId }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    TeqGastosTheme {
        if (user == null) {
            Scaffold(
                topBar = {
                    TeqTopBar(
                        title = "TeqGastos",
                        subtitle = "Gestión de Rendiciones de Gastos en Terreno"
                    )
                }
            ) { pad ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pad)
                        .padding(horizontal = 16.dp)
                ) {
                    LoginScreen(
                        email = viewModel.loginEmail,
                        onEmailChange = { viewModel.onLoginEmailChange(it) },
                        password = viewModel.loginPassword,
                        onPasswordChange = { viewModel.onLoginPasswordChange(it) },
                        isPasswordVisible = viewModel.isPasswordVisible,
                        onTogglePasswordVisibility = { viewModel.togglePasswordVisibility() },
                        errorMessage = viewModel.loginError,
                        isLoading = viewModel.isLoginLoading,
                        onLoginClick = { viewModel.login() },
                        onFillDemoCredentials = { email, pass ->
                            viewModel.fillDemoCredentials(email, pass)
                        }
                    )
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    AppDrawerContent(
                        user = user,
                        currentScreen = screen,
                        onNavigate = { viewModel.navigateTo(it) },
                        onLogout = { viewModel.logout() },
                        onCloseDrawer = { scope.launch { drawerState.close() } }
                    )
                }
            ) {
                Scaffold(
                    topBar = {
                        val screenTitle = when (screen) {
                            "home", "my_reports" -> "TeqGastos"
                            "pending_reports" -> "Rendiciones Pendientes"
                            "create" -> "Nueva Rendición"
                            "detail" -> "Detalle de Rendición"
                            "add" -> "Registrar Gasto"
                            "import" -> "Importar Traslados"
                            "payments" -> "Registrar Pago"
                            "export" -> "Exportar al ERP"
                            "audit" -> "Auditoría"
                            else -> "TeqGastos"
                        }
                        TeqTopBar(
                            title = screenTitle,
                            user = user,
                            onBackClick = if (screen != "home" && screen != "my_reports" && screen != "pending_reports" && screen != "payments") {
                                { viewModel.navigateTo("home") }
                            } else null,
                            onMenuClick = { scope.launch { drawerState.open() } }
                        )
                    }
                ) { pad ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(pad)
                            .padding(horizontal = 16.dp)
                    ) {
                        if (notice.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = notice,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { viewModel.clearNotice() },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("✕", fontSize = 14.sp)
                                    }
                                }
                            }
                        }

                        when (screen) {
                            "home", "my_reports" -> HomeScreen(
                                reports = reports,
                                user = user,
                                getExpensesForReport = { viewModel.getExpenses(it) },
                                onCreateNewReport = { viewModel.navigateTo("create") },
                                onSelectReport = { viewModel.selectReport(it.id) }
                            )

                            "pending_reports" -> PendingReportsScreen(
                                pendingReports = viewModel.remotePendingReports.ifEmpty { reports.filter { it.state == "PENDIENTE_JEFATURA" } },
                                getExpensesForReport = { viewModel.getExpenses(it) },
                                onSelectReport = { viewModel.selectReport(it.id) }
                            )

                            "payments" -> PaymentsScreen(
                                approvedReports = reports.filter { it.state == "APROBADO_FINANZAS" },
                                getExpensesForReport = { viewModel.getExpenses(it) },
                                isPaid = { viewModel.isPaid(it) },
                                onSelectReport = { viewModel.selectReport(it.id) }
                            )

                            "create" -> CreateReportScreen(
                                onBack = { viewModel.navigateTo("home") },
                                onCreate = { title, center -> viewModel.createReport(title, center) }
                            )

                            "detail" -> if (currentReport != null) {
                                DetailScreen(
                                    decisionHistory = viewModel.decisionHistory,
                                    report = currentReport,
                                    expenses = viewModel.getExpenses(currentReport.id),
                                    user = user,
                                    paid = viewModel.isPaid(currentReport.id),
                                    onBack = { viewModel.navigateTo("home") },
                                    onAddExpense = { viewModel.startAddExpense() },
                                    onEditExpense = { viewModel.startEditExpense(it) },
                                    onDeleteExpense = { viewModel.deleteExpense(currentReport, it.id) },
                                    onReceiptUpdated = { exp, newPath ->
                                        viewModel.updateExpenseReceipt(currentReport, exp.id, newPath)
                                    },
                                    onDownloadReceipt = { exp, callback ->
                                        viewModel.downloadReceiptFromServer(exp, context, callback)
                                    },
                                    onSubmitReport = { viewModel.submitReport(currentReport) },
                                    onUpdateReport = { title, center -> viewModel.updateReport(currentReport, title, center) },
                                    onDeleteReport = { viewModel.deleteReport(currentReport) },
                                    onDemoDeliver = { viewModel.demoDeliver(currentReport.id) },
                                    onApproveOrReject = { decision, reason ->
                                        viewModel.approveOrReject(currentReport, decision, reason)
                                    },
                                    onFinalApprove = { viewModel.finalApprove(currentReport) },
                                    onRecordPayment = { amount, ref ->
                                        viewModel.recordPayment(currentReport, amount, ref)
                                    },
                                    onImportTeqRuta = { viewModel.navigateTo("import") }
                                )
                            } else {
                                viewModel.navigateTo("home")
                            }

                            "add" -> if (currentReport != null) {
                                ExpenseEditorScreen(
                                    report = currentReport,
                                    expenseToEdit = viewModel.editingExpense,
                                    onBack = { viewModel.navigateTo("detail") },
                                    onSaveExpense = { cat, amt, curr, prov, dt, meth, rcpt, nts, rt ->
                                        val editExp = viewModel.editingExpense
                                        if (editExp != null) {
                                            viewModel.updateExpense(
                                                report = currentReport,
                                                expenseId = editExp.id,
                                                category = cat,
                                                amount = amt,
                                                currency = curr,
                                                provider = prov,
                                                date = dt,
                                                method = meth,
                                                receipt = rcpt,
                                                notes = nts,
                                                rate = rt
                                            )
                                        } else {
                                            viewModel.addExpense(
                                                report = currentReport,
                                                category = cat,
                                                amount = amt,
                                                currency = curr,
                                                provider = prov,
                                                date = dt,
                                                method = meth,
                                                receipt = rcpt,
                                                notes = nts,
                                                rate = rt
                                            )
                                        }
                                    },
                                    setNotice = { viewModel.setNotice(it) }
                                )
                            } else {
                                viewModel.navigateTo("home")
                            }

                            "import" -> if (currentReport != null) {
                                ImportScreen(
                                    report = currentReport,
                                    onBack = { viewModel.navigateTo("detail") },
                                    onImportExpense = { cat, amount, provider, date, key ->
                                        viewModel.gastoRepository.addExpense(
                                            report = currentReport,
                                            category = cat,
                                            amount = amount,
                                            currency = "CLP",
                                            provider = provider,
                                            date = date,
                                            method = "DINERO_PROPIO",
                                            receipt = "",
                                            notes = "Importado de TeqRuta (demo)",
                                            sourceKey = key
                                        )
                                    },
                                    onDone = {
                                        viewModel.reload()
                                        viewModel.navigateTo("detail")
                                    },
                                    setNotice = { viewModel.setNotice(it) }
                                )
                            } else {
                                viewModel.navigateTo("home")
                            }

                            "audit" -> AuditScreen(auditEvents = viewModel.getAuditEvents())

                            "export" -> {
                                val allReports = viewModel.getReports()
                                val approvedReports = allReports.filter { it.state == "APROBADO_FINANZAS" }
                                ExportScreen(
                                    allReports = allReports,
                                    approvedReports = approvedReports,
                                    getExpensesForReport = { viewModel.getExpenses(it) },
                                    selectedCurrencies = viewModel.selectedCurrencies,
                                    onToggleCurrency = { viewModel.toggleCurrencySelection(it) },
                                    ratesMap = viewModel.ratesMap,
                                    isFetchingRates = viewModel.isFetchingRates,
                                    missingRatesWarning = viewModel.missingRatesWarning,
                                    onFetchRates = { reportsToFetch -> viewModel.fetchRatesForApprovedReports(reportsToFetch) },
                                    onDismissWarning = { viewModel.dismissMissingRatesWarning() },
                                    exportedReportIds = viewModel.exportedReportIdsSet,
                                    exportHistoryRecords = viewModel.exportHistoryRecords,
                                    onRecordExportBatch = { mode, reportsToExport, fileName ->
                                        viewModel.recordExportBatch(mode, reportsToExport, fileName)
                                    },
                                    onConfirmExportImported = { exportId -> viewModel.confirmExportImported(exportId) },
                                    selectedTab = viewModel.exportSelectedTab,
                                    onSelectTab = { viewModel.setExportTab(it) },
                                    setNotice = { viewModel.setNotice(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
