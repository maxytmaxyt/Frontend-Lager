package de.smartlager.app.data.room

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArticleDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: ArticleDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.articleDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertQueryUpdateAndDeleteArticle() = runBlocking {
        val entity = ArticleEntity(
            id = 1L,
            name = "Hafermilch",
            category = "Getränke",
            imageUrl = "",
            barcode = "4001112223334",
            menge = 6,
            minStock = 2
        )

        dao.insertArticle(entity)

        val byBarcode = dao.getArticleByBarcode("4001112223334")
        assertNotNull(byBarcode)
        assertEquals("Hafermilch", byBarcode!!.name)
        assertEquals(6, byBarcode.menge)

        dao.updateArticle(byBarcode.copy(menge = 4))
        val flowItems = dao.getAllArticlesFlow().first()
        assertEquals(1, flowItems.size)
        assertEquals(4, flowItems.first().menge)

        dao.deleteArticle(flowItems.first())
        assertNull(dao.getArticleById(1L))
    }
}
