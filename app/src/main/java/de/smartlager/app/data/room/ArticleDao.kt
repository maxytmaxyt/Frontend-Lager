package de.smartlager.app.data.room

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY name ASC")
    fun getAllArticlesFlow(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles ORDER BY name ASC")
    fun getAllArticles(): List<ArticleEntity>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    fun getArticleById(id: Long): ArticleEntity?

    @Query("SELECT * FROM articles WHERE barcode = :barcode LIMIT 1")
    fun getArticleByBarcode(barcode: String): ArticleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertArticle(article: ArticleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(articles: List<ArticleEntity>)

    @Update
    fun updateArticle(article: ArticleEntity)

    @Delete
    fun deleteArticle(article: ArticleEntity)

    @Query("DELETE FROM articles")
    fun deleteAll()
}
