package cl.duoc.teqgastos.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.duoc.teqgastos.ui.components.AppTopBar
import cl.duoc.teqgastos.ui.components.DemoUserSelector
import cl.duoc.teqgastos.ui.components.UserNavigationHeader
import cl.duoc.teqgastos.ui.screens.*
import cl.duoc.teqgastos.ui.theme.TeqGastosTheme
import cl.duoc.teqgastos.viewmodel.MainViewModel

@Composable
fun AppNavigation(viewModel: MainViewModel) {
    val user = viewModel.currentUser
    val screen = viewModel.currentScreen
    val notice = viewModel.noticeMessage
    val reports = viewModel.getReports()
    val currentReport = reports.firstOrNull { it.id == viewModel.currentReportId }

    TeqGastosTheme {
        Scaffold(topBar = { AppTopBar() }) { pad ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(horizontal = 16.dp)
            ) {
                if (user == null) {
                    DemoUserSelector(onSelectUser = { viewModel.selectUser(it) })
                } else {
                    UserNavigationHeader(
                        user = user,
                        notice = notice,
                        onLogout = { viewModel.selectUser(null) },
                        onNavigate = { viewModel.navigateTo(it) }
                    )

                    when (screen) {
                        "home" -> HomeScreen(
                            reports = reports,
                            user = user,
                            onCreateNewReport = { viewModel.navigateTo("create") },
                            onSelectReport = { viewModel.selectReport(it.id) }
                        )

                        "create" -> CreateReportScreen(
                            onBack = { viewModel.navigateTo("home") },
                            onCreate = { title, center -> viewModel.createReport(title, center) }
                        )

                        "detail" -> if (currentReport != null) {
                            DetailScreen(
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
                                onSubmitReport = { viewModel.submitReport(currentReport) },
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
                            val approvedReports = viewModel.getReports().filter { it.state == "APROBADO_FINANZAS" }
                            ExportScreen(
                                approvedReports = approvedReports,
                                getExpensesForReport = { viewModel.getExpenses(it) },
                                onLogExport = { viewModel.logExport(it) },
                                setNotice = { viewModel.setNotice(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
