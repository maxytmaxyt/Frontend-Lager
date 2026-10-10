package de.smartlager.app.api

import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OpenFoodFactsApiService {
    @GET("api/v3/product/{barcode}.json")
    fun getProductByBarcode(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String = "code,product_name,product_name_de,brands,quantity,categories,image_front_url"
    ): Call<OffResponseDto>
}
