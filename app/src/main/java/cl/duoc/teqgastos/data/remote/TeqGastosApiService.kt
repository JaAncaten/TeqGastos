package cl.duoc.teqgastos.data.remote

import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.Expense
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.PUT
import cl.duoc.teqgastos.data.remote.dto.ReportDecisionRequest
import cl.duoc.teqgastos.data.remote.dto.ReportDecisionResponse

import cl.duoc.teqgastos.data.remote.dto.ReportFinanceApprovalRequest
import cl.duoc.teqgastos.data.remote.dto.ReportFinanceApprovalResponse
import cl.duoc.teqgastos.data.remote.dto.ReportPaymentRequest
import cl.duoc.teqgastos.data.remote.dto.ReportPaymentResponse





interface TeqGastosApiService {

    // Obtener todas las rendiciones desde Spring Boot
    @GET("api/rendiciones")
    suspend fun getReports(): List<Report>

    // Registrar una nueva rendición
    @POST("api/rendiciones")
    suspend fun createReport(
        @Body report: Report
    ): Response<Report>

    // Obtener una rendición por ID
    @GET("api/rendiciones/{id}")
    suspend fun getReportById(
        @Path("id") id: String
    ): Response<Report>

    // Actualizar una rendición existente
    @PUT("api/rendiciones/{id}")
    suspend fun updateReport(
        @Path("id") id: String,
        @Body report: Report
    ): Response<Report>

    // Enviar una rendición previamente sincronizada
    @POST("api/rendiciones/{id}/envio")
    suspend fun sendReport(
        @Path("id") id: String
    ): Response<Report>

    // Eliminar una rendición existente
    @DELETE("api/rendiciones/{id}")
    suspend fun deleteReport(
        @Path("id") id: String
    ): Response<Void>

    // Obtener todos los gastos desde Spring Boot
    @GET("api/gastos")
    suspend fun getExpenses(): List<Expense>

    // Obtener los gastos asociados a una rendición
    @GET("api/gastos/rendicion/{reportId}")
    suspend fun getExpensesByReport(
        @Path("reportId") reportId: String
    ): List<Expense>

    // Registrar un nuevo gasto
    @POST("api/gastos")
    suspend fun createExpense(
        @Body expense: Expense
    ): Response<Expense>

    // Obtener un gasto por ID desde Spring Boot
    @GET("api/gastos/{id}")
    suspend fun getExpenseById(
        @Path("id") id: String
    ): Response<Expense>

    // Subir comprobante de gasto mediante Multipart
    @Multipart
    @POST("api/gastos/{id}/comprobante")
    suspend fun uploadReceipt(
        @Path("id") expenseId: String,
        @Part file: MultipartBody.Part
    ): Response<Expense>

    // Obtener comprobante de gasto desde el servidor
    @GET("api/gastos/{id}/comprobante")
    suspend fun getReceipt(
        @Path("id") expenseId: String
    ): Response<ResponseBody>

    // Eliminar comprobante de gasto en el servidor
    @DELETE("api/gastos/{id}/comprobante")
    suspend fun deleteReceipt(
        @Path("id") expenseId: String
    ): Response<Void>



    // Registrar una decisión de Jefatura
    @POST("api/rendiciones/{id}/decisiones")
    suspend fun submitDecision(
        @Path("id") reportId: String,
        @Body request: ReportDecisionRequest
    ): Response<ReportDecisionResponse>

    // Obtener historial de decisiones de una rendición
    @GET("api/rendiciones/{id}/decisiones")
    suspend fun getDecisionHistory(
        @Path("id") reportId: String
    ): List<ReportDecisionResponse>

    @POST("api/rendiciones/{id}/aprobacion-finanzas")
    suspend fun approveReportFinance(
        @Path("id") reportId: String,
        @Body request: ReportFinanceApprovalRequest
    ): Response<ReportFinanceApprovalResponse>

    @POST("api/rendiciones/{id}/pagos")
    suspend fun registerReportPayment(
        @Path("id") reportId: String,
        @Body request: ReportPaymentRequest
    ): Response<ReportPaymentResponse>
}
