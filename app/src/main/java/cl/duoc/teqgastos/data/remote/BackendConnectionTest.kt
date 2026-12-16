
package cl.duoc.teqgastos.data.remote

object BackendConnectionTest {

    suspend fun checkConnection(): String {
        return try {
            val response = TeqGastosApiClient.api.getReports()
            "Conexión exitosa. Rendiciones recibidas: ${response.size}"
        } catch (e: Exception) {
            "Error de conexión: ${e.message}"
        }
    }
}
