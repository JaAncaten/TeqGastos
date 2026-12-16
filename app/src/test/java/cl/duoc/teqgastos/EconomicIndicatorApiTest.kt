package cl.duoc.teqgastos

import cl.duoc.teqgastos.data.remote.EconomicIndicatorApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

/**
 * Pruebas unitarias para el cliente de red de indicadores económicos (EconomicIndicatorApi)
 * utilizando Robolectric para emular org.json.JSONObject y MockWebServer para simular la API pública
 * de mindicador.cl sin conexión real a internet.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class EconomicIndicatorApiTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var mockWebServer: MockWebServer
    private lateinit var api: EconomicIndicatorApi

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockWebServer = MockWebServer()
        mockWebServer.start()

        val baseUrl = mockWebServer.url("/api").toString().removeSuffix("/")
        api = EconomicIndicatorApi(baseUrl = baseUrl)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        mockWebServer.shutdown()
    }

    @Test
    fun testFetchRateForDateSuccess() = runTest {
        val mockJsonResponse = """
            {
                "version": "1.7.0",
                "autor": "mindicador.cl",
                "codigo": "dolar",
                "nombre": "Dólar observado",
                "unidad_medida": "Pesos",
                "serie": [
                    {
                        "fecha": "2025-02-28T03:00:00.000Z",
                        "valor": 950.25
                    }
                ]
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(mockJsonResponse)
                .addHeader("Content-Type", "application/json")
        )

        val rate = api.fetchRateForDate("USD", "2025-02-28")

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("/api/dolar/28-02-2025", recordedRequest.path)

        assertNotNull(rate)
        assertEquals("USD", rate?.code)
        assertEquals("2025-02-28", rate?.date)
        assertEquals(BigDecimal("950.25"), rate?.value)
        assertEquals("mindicador.cl", rate?.source)
    }

    @Test
    fun testFetchRateForDateUnmappedCodeReturnsNull() = runTest {
        // Moneda CLP no se consulta a la API remota (mapea a null)
        val rate = api.fetchRateForDate("CLP", "2025-02-28")

        assertNull(rate)
        assertEquals(0, mockWebServer.requestCount)
    }

    @Test
    fun testFetchRateForDateEmptySerieReturnsNull() = runTest {
        val mockJsonResponse = """
            {
                "codigo": "dolar",
                "serie": []
            }
        """.trimIndent()

        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody(mockJsonResponse))

        val rate = api.fetchRateForDate("USD", "2025-02-28")

        assertNull(rate)
    }

    @Test
    fun testFetchRateForDateHttpErrorReturnsNull() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(500).setBody("Server Error"))

        val rate = api.fetchRateForDate("USD", "2025-02-28")

        assertNull(rate)
    }

    @Test
    fun testFetchLatestRatesSuccess() = runTest {
        val mockJsonResponse = """
            {
                "version": "1.7.0",
                "dolar": {
                    "codigo": "dolar",
                    "nombre": "Dólar observado",
                    "unidad_medida": "Pesos",
                    "fecha": "2025-02-28T03:00:00.000Z",
                    "valor": 950.25
                },
                "uf": {
                    "codigo": "uf",
                    "nombre": "Unidad de fomento (UF)",
                    "unidad_medida": "Pesos",
                    "fecha": "2025-02-28T03:00:00.000Z",
                    "valor": 38200.50
                },
                "euro": {
                    "codigo": "euro",
                    "nombre": "Euro",
                    "unidad_medida": "Pesos",
                    "fecha": "2025-02-28T03:00:00.000Z",
                    "valor": 1020.10
                }
            }
        """.trimIndent()

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(mockJsonResponse)
                .addHeader("Content-Type", "application/json")
        )

        val ratesMap = api.fetchLatestRates()

        val recordedRequest = mockWebServer.takeRequest()
        assertEquals("/api/", recordedRequest.path)

        assertEquals(3, ratesMap.size)
        assertTrue(ratesMap.containsKey("USD"))
        assertTrue(ratesMap.containsKey("UF"))
        assertTrue(ratesMap.containsKey("EUR"))

        assertEquals(0, BigDecimal("950.25").compareTo(ratesMap["USD"]!!.value))
        assertEquals(0, BigDecimal("38200.50").compareTo(ratesMap["UF"]!!.value))
        assertEquals(0, BigDecimal("1020.10").compareTo(ratesMap["EUR"]!!.value))
    }

    @Test
    fun testFetchLatestRatesHttpErrorReturnsEmptyMap() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(404).setBody("Not Found"))

        val ratesMap = api.fetchLatestRates()

        assertTrue(ratesMap.isEmpty())
    }

    @Test
    fun testFetchLatestRatesCorruptJsonReturnsEmptyMap() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(200).setBody("corrupt json"))

        val ratesMap = api.fetchLatestRates()

        assertTrue(ratesMap.isEmpty())
    }
}
