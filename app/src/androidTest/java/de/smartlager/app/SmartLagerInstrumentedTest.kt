package de.smartlager.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.smartlager.app.data.room.AppDatabase
import de.smartlager.app.data.room.ArticleEntity
import de.smartlager.app.ui.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SmartLagerInstrumentedTest {

    @Test
    fun roomInMemoryDatabaseCrudWorksOnDevice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.articleDao()
            val entity = ArticleEntity(
                id = 99L,
                name = "Espresso Test Artikel",
                category = "Unsortiert",
                imageUrl = "",
                barcode = "4000000000099",
                menge = 3,
                minStock = 1
            )
            dao.insertArticle(entity)
            val loaded = dao.getArticleByBarcode("4000000000099")
            assertNotNull(loaded)
            assertEquals("Espresso Test Artikel", loaded!!.name)
        } finally {
            db.close()
        }
    }

    @Test
    fun mainDashboardNavigatesToArticleList() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.btnViewArticles)).check(matches(isDisplayed())).perform(click())
        }
    }
}
