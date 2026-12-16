
package cl.duoc.teqgastos.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object TeqGastosApiClient {

    private const val BASE_URL = "http://10.0.2.2:8080/"

    val api: TeqGastosApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TeqGastosApiService::class.java)
    }
}
