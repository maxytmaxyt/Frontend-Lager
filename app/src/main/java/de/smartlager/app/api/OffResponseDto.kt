package de.smartlager.app.api

import com.google.gson.annotations.SerializedName

data class OffResponseDto(
    @SerializedName("status")
    val status: String?,
    @SerializedName("product")
    val product: OffProductDto?
)

data class OffProductDto(
    @SerializedName("code")
    val code: String?,
    @SerializedName("product_name")
    val productName: String?,
    @SerializedName("product_name_de")
    val productNameDe: String?,
    @SerializedName("brands")
    val brands: String?,
    @SerializedName("quantity")
    val quantity: String?,
    @SerializedName("categories")
    val categories: String?,
    @SerializedName("image_front_url")
    val imageFrontUrl: String?
)
