package cl.duoc.teqgastos.data.remote

import com.google.gson.annotations.SerializedName

data class MindicadorDateResponse(
    @SerializedName("serie")
    val serie: List<MindicadorValue>?
)

data class MindicadorLatestResponse(
    @SerializedName("dolar")
    val dolar: MindicadorValue?,

    @SerializedName("uf")
    val uf: MindicadorValue?,

    @SerializedName("euro")
    val euro: MindicadorValue?
)

data class MindicadorValue(
    @SerializedName("valor")
    val valor: Double,

    @SerializedName("fecha")
    val fecha: String
)