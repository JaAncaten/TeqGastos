package cl.duoc.teqgastos.data.remote

import cl.duoc.teqgastos.model.EconomicRate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.math.BigDecimal

/**
 * Cliente de red para consultar indicadores económicos desde Mindicador.
 * Utiliza Retrofit y permite configurar una URL base para las pruebas.
 */
class EconomicIndicatorApi(private val baseUrl: String = BASE_URL) {

    companion object {
        const val BASE_URL = "https://mindicador.cl/api/"
    }

    private val apiService: MindicadorApiService by lazy {
        val normalizedUrl = if (baseUrl.endsWith("/")) {
            baseUrl
        } else {
            "$baseUrl/"
        }

        Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(MindicadorApiService::class.java)
    }

    private fun mapCodeToIndicator(code: String): String? {
        return when (code.uppercase()) {
            "USD" -> "dolar"
            "UF" -> "uf"
            "EUR" -> "euro"
            else -> null
        }
    }

    private fun formatDateForApi(dateStr: String): String {
        val parts = dateStr.split("-")

        return if (parts.size == 3) {
            "${parts[2]}-${parts[1]}-${parts[0]}"
        } else {
            dateStr
        }
    }

    suspend fun fetchRateForDate(
        code: String,
        dateStr: String
    ): EconomicRate? = withContext(Dispatchers.IO) {

        val indicator = mapCodeToIndicator(code)
            ?: return@withContext null

        try {
            val response = apiService.getRateForDate(
                indicator,
                formatDateForApi(dateStr)
            )

            if (response.isSuccessful) {
                val item = response.body()?.serie?.firstOrNull()

                if (item != null) {
                    val actualDate = item.fecha
                        .takeIf { it.length >= 10 }
                        ?.substring(0, 10)
                        ?: dateStr

                    return@withContext EconomicRate(
                        code = code.uppercase(),
                        date = actualDate,
                        value = BigDecimal(item.valor.toString()),
                        source = "mindicador.cl"
                    )
                }
            }
        } catch (e: Exception) {
            println(
                "ECONOMIC API ERROR FOR DATE: " +
                        "${e.javaClass.simpleName} - ${e.message}"
            )
        }

        return@withContext null
    }

    suspend fun fetchLatestRates(): Map<String, EconomicRate> =
        withContext(Dispatchers.IO) {

            val result = mutableMapOf<String, EconomicRate>()

            try {
                val response = apiService.getLatestRates()

                if (response.isSuccessful) {
                    val body = response.body()

                    val indicators = mapOf(
                        "USD" to body?.dolar,
                        "UF" to body?.uf,
                        "EUR" to body?.euro
                    )

                    for ((code, item) in indicators) {
                        if (item != null) {
                            val actualDate = item.fecha
                                .takeIf { it.length >= 10 }
                                ?.substring(0, 10)
                                ?: ""

                            result[code] = EconomicRate(
                                code = code,
                                date = actualDate,
                                value = BigDecimal(item.valor.toString()),
                                source = "mindicador.cl"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                println(
                    "ECONOMIC API ERROR LATEST: " +
                            "${e.javaClass.simpleName} - ${e.message}"
                )
            }

            return@withContext result
        }
}