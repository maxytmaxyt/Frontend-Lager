package de.smartlager.app.ui.compose

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import de.smartlager.app.model.Article
import de.smartlager.app.model.HistoryEntry
import de.smartlager.app.model.MhdEntry

@Preview(name = "400x400", widthDp = 400, heightDp = 400, showBackground = true)
@Preview(name = "400x500", widthDp = 400, heightDp = 500, showBackground = true)
@Preview(name = "400x1000", widthDp = 400, heightDp = 1000, showBackground = true)
@Preview(name = "610x400", widthDp = 610, heightDp = 400, showBackground = true)
@Preview(name = "610x500", widthDp = 610, heightDp = 500, showBackground = true)
@Preview(name = "610x1000", widthDp = 610, heightDp = 1000, showBackground = true)
@Preview(name = "900x400", widthDp = 900, heightDp = 400, showBackground = true)
@Preview(name = "900x500", widthDp = 900, heightDp = 500, showBackground = true)
@Preview(name = "900x1000", widthDp = 900, heightDp = 1000, showBackground = true)
annotation class ScreenMatrixPreviews

@Preview(
    name = "Mobile Dark",
    widthDp = 400,
    heightDp = 500,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true
)
@Preview(
    name = "Mobile FontScale 1.5",
    widthDp = 400,
    heightDp = 500,
    fontScale = 1.5f,
    showBackground = true
)
annotation class ScreenVariationPreviews

private fun sampleArticles(): List<Article> = listOf(
    Article(1L, "Vollmilch 3,5%", "Getränke", "", 1).apply {
        barcode = "4001234567890"
        minStock = 3
        mhdEntries = arrayListOf(MhdEntry(1, "1L", "2026-12-10", 1, "Kühlschrank", "4001234567890"))
    },
    Article(2L, "Barilla Spaghetti", "Nudeln", "", 6).apply {
        barcode = "8076800195057"
        minStock = 2
        mhdEntries = arrayListOf(MhdEntry(2, "500g", "2027-08-15", 6, "Vorratskammer", "8076800195057"))
    }
)

@PreviewTest
@ScreenMatrixPreviews
@ScreenVariationPreviews
@Composable
fun ArticleListScreenScreenshot() {
    LagerverwaltungTheme {
        ArticleListScreen(
            articles = sampleArticles(),
            isLoading = false,
            searchQuery = "",
            onSearchQueryChange = {},
            onBackClick = {},
            onEditArticle = {},
            onEditStock = { _, _ -> }
        )
    }
}

@PreviewTest
@ScreenMatrixPreviews
@ScreenVariationPreviews
@Composable
fun ShoppingListScreenScreenshot() {
    LagerverwaltungTheme {
        ShoppingListScreen(
            items = listOf(sampleArticles().first()),
            onBackClick = {}
        )
    }
}

@PreviewTest
@ScreenVariationPreviews
@Composable
fun HistoryScreenScreenshot() {
    LagerverwaltungTheme {
        HistoryScreen(
            historyList = listOf(
                HistoryEntry("28.11.2026 09:30:00", "Bestand zugefügt", "Vollmilch 3,5% (+2)"),
                HistoryEntry("28.11.2026 10:15:00", "Bestand entnommen", "Barilla Spaghetti (-1)")
            ),
            onBackClick = {}
        )
    }
}

@PreviewTest
@Preview(name = "Item Light", widthDp = 380, showBackground = true)
@Preview(name = "Item Dark", widthDp = 380, uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Item Font 1.5", widthDp = 380, fontScale = 1.5f, showBackground = true)
@Composable
fun ArticleItemComponentScreenshot() {
    LagerverwaltungTheme {
        ArticleItem(
            article = sampleArticles().first(),
            onEditArticle = {},
            onEditStock = { _, _ -> }
        )
    }
}
