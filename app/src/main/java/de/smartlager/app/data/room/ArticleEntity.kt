package de.smartlager.app.data.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey
    val id: Long,
    val name: String,
    val category: String,
    val imageUrl: String,
    val barcode: String,
    val menge: Int,
    val minStock: Int = 1
)
