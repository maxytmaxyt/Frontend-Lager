package de.smartlager.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import de.smartlager.app.core.ActionMode
import de.smartlager.app.data.repository.StockRepository
import de.smartlager.app.data.storage.LagerFileStore
import de.smartlager.app.model.Article
import de.smartlager.app.model.MhdEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LagerFileStoreAndStockRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        ShadowLog.stream = System.out
        context = ApplicationProvider.getApplicationContext()
        val file = LagerFileStore.getFile(context)
        if (file.exists()) {
            file.delete()
        }
    }

    @Test
    fun saveAndLoadDataPreservesArticlesMhdEntriesAndMinStock() {
        val article = Article(101L, "Vollmilch 3,5%", "Lebensmittel (Grundnahrungsmittel)", "", 5).apply {
            barcode = "4001234567890"
            minStock = 3
            mhdEntries = arrayListOf(
                MhdEntry(1, "1L", "2026-12-01", 2, "Kühlschrank", "4001234567890"),
                MhdEntry(2, "1L", "2026-12-15", 3, "Vorratskammer", "4001234567890")
            )
        }

        LagerFileStore.saveData(
            context,
            listOf(article),
            listOf(arrayOf("Kühlschrank", ""), arrayOf("Vorratskammer", "")),
            listOf("Lebensmittel (Grundnahrungsmittel)", "Unsortiert")
        )

        val loaded = LagerFileStore.loadData(context)
        assertEquals(1, loaded.articles.size)
        val loadedArticle = loaded.articles.first()
        assertEquals("Vollmilch 3,5%", loadedArticle.name)
        assertEquals(5, loadedArticle.menge)
        assertEquals(3, loadedArticle.minStock)
        assertEquals(2, loadedArticle.mhdEntries.size)
        assertEquals("01.12.2026", loadedArticle.mhdEntries[0].mhd)
    }

    @Test
    fun removeStockDeductsEarliestExpiringMhdEntryFirstFefo() {
        val article = Article(202L, "Joghurt", "Lebensmittel (Grundnahrungsmittel)", "", 4).apply {
            barcode = "4009998887771"
            minStock = 1
            mhdEntries = arrayListOf(
                MhdEntry(1, "Natur", "20.12.2026", 2, "Kühlschrank", "4009998887771"),
                MhdEntry(2, "Natur", "05.12.2026", 2, "Kühlschrank", "4009998887771")
            )
        }
        LagerFileStore.saveData(
            context,
            listOf(article),
            listOf(arrayOf("Kühlschrank", "")),
            listOf("Lebensmittel (Grundnahrungsmittel)")
        )

        val latch = CountDownLatch(1)
        val errorRef = AtomicReference<String?>()
        StockRepository.executeMovement(
            context,
            ActionMode.REMOVE,
            "4009998887771",
            2,
            object : StockRepository.Callback {
                override fun onSuccess(response: String?) {
                    latch.countDown()
                }

                override fun onError(message: String?) {
                    errorRef.set(message)
                    latch.countDown()
                }
            }
        )

        // Drain main looper while background executor completes
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(5)
        while (latch.count > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(context.mainLooper).idle()
            Thread.sleep(20)
        }

        assertTrue("StockRepository.executeMovement did not finish in time", latch.count == 0L)
        assertNull(errorRef.get())

        val updated = LagerFileStore.loadData(context).articles.firstOrNull { it.id == 202L }
        assertNotNull(updated)
        assertEquals(2, updated!!.menge)
        assertEquals(1, updated.mhdEntries.size)
        assertEquals("20.12.2026", updated.mhdEntries.first().mhd)
    }
}
