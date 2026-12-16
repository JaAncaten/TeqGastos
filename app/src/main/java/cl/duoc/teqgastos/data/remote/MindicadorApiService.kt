package cl.duoc.teqgastos.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface MindicadorApiService {

    // Consulta un indicador para una fecha específica
    @GET("{indicator}/{date}")
    suspend fun getRateForDate(
        @Path("indicator") indicator: String,
        @Path("date") date: String
    ): Response<MindicadorDateResponse>

    // Consulta los indicadores más recientes
    @GET(".")
    suspend fun getLatestRates(): Response<MindicadorLatestResponse>
}