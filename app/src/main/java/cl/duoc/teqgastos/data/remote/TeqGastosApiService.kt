
package cl.duoc.teqgastos.data.remote

import cl.duoc.teqgastos.model.Report
import cl.duoc.teqgastos.model.Expense
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface TeqGastosApiService {

    // Obtener todas las rendiciones desde Spring Boot
    @GET("api/rendiciones")
    suspend fun getReports(): List<Report>

    // Registrar una nueva rendición
    @POST("api/rendiciones")
    suspend fun createReport(
        @Body report: Report
    ): Response<Report>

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
}
