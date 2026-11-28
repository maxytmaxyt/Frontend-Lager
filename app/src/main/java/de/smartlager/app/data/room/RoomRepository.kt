package de.smartlager.app.data.room

import android.content.Context
import de.smartlager.app.model.Article
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomRepository(context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val articleDao = db.articleDao()

    suspend fun syncFromArticles(articles: List<Article>) = withContext(Dispatchers.IO) {
        val entities = articles.map { a ->
            ArticleEntity(
                id = a.id,
                name = a.name ?: "",
                category = a.category ?: "",
                imageUrl = a.imageUrl ?: "",
                barcode = a.barcode ?: "",
                menge = a.menge,
                minStock = a.minStock
            )
        }
        articleDao.deleteAll()
        articleDao.insertAll(entities)
    }

    suspend fun getAllArticles(): List<Article> = withContext(Dispatchers.IO) {
        articleDao.getAllArticles().map { e ->
            val a = Article(e.id, e.name, e.category, e.imageUrl, e.menge)
            a.barcode = e.barcode
            a.minStock = e.minStock
            a
        }
    }

    suspend fun saveArticle(article: Article) = withContext(Dispatchers.IO) {
        articleDao.insertArticle(
            ArticleEntity(
                id = article.id,
                name = article.name ?: "",
                category = article.category ?: "",
                imageUrl = article.imageUrl ?: "",
                barcode = article.barcode ?: "",
                menge = article.menge,
                minStock = article.minStock
            )
        )
    }
}
