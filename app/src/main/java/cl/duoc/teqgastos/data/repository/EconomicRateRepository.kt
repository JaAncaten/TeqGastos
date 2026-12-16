package cl.duoc.teqgastos.data.repository

import cl.duoc.teqgastos.data.local.TeqDatabase
import cl.duoc.teqgastos.data.remote.EconomicIndicatorApi
import cl.duoc.teqgastos.model.EconomicRate
import java.math.BigDecimal

/**
 * Resultado del proceso de obtención de tasas e indicadores económicos.
 */
sealed class RateResult {
    data class Success(val rate: EconomicRate) : RateResult()
    data class MissingRate(val code: String, val requestedDate: String) : RateResult()
}

/**
 * Repositorio para la gestión y sincronización de indicadores económicos entre la API remota y SQLite local.
 */
class EconomicRateRepository(
    private val db: TeqDatabase,
    private val api: EconomicIndicatorApi = EconomicIndicatorApi()
) {

    /**
     * Obtiene la tasa para una moneda (USD, UF, EUR) y fecha específica.
     * Estrategia:
     * 1. Si la moneda es CLP, retorna tasa fija 1.0.
     * 2. Busca en SQLite local la fecha exacta.
     * 3. Si no existe, intenta consultar la API pública para la fecha exacta.
     * 4. Si la API falla o no hay publicación para esa fecha, consulta el indicador del día actual o busca la última tasa oficial registrada en SQLite anterior o igual a la fecha requerida.
     * 5. Si se obtiene una tasa, la almacena en SQLite para uso offline futuro.
     * 6. Si no hay tasa disponible local ni remotamente, retorna MissingRate.
     */
    suspend fun getRateForCurrencyAndDate(code: String, date: String): RateResult {
        val cleanCode = code.uppercase().trim()
        if (cleanCode == "CLP") {
            return RateResult.Success(
                EconomicRate("CLP", date, BigDecimal.ONE, "Referencia Base")
            )
        }

        // 1. Buscar en SQLite exacto
        val localRate = db.getEconomicRate(cleanCode, date)
        if (localRate != null) {
            return RateResult.Success(localRate)
        }

        // 2. Intentar consultar API remota para la fecha exacta
        val remoteRate = api.fetchRateForDate(cleanCode, date)
        if (remoteRate != null) {
            db.saveEconomicRate(remoteRate)
            return RateResult.Success(remoteRate)
        }

        // 3. Buscar en SQLite la última tasa disponible previa
        val latestLocalRate = db.getLatestEconomicRate(cleanCode, date)
        if (latestLocalRate != null) {
            return RateResult.Success(latestLocalRate)
        }

        // 4. Intentar consultar las tasas del día actual en la API
        val latestRemoteMap = api.fetchLatestRates()
        val latestRemote = latestRemoteMap[cleanCode]
        if (latestRemote != null) {
            db.saveEconomicRate(latestRemote)
            return RateResult.Success(latestRemote)
        }

        // 5. No hay tasa disponible de ninguna fuente
        return RateResult.MissingRate(cleanCode, date)
    }
}
