package de.smartlager.app.ui.compose

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList
import de.smartlager.app.model.Article
import de.smartlager.app.model.HistoryEntry
import de.smartlager.app.model.MhdEntry

fun ComponentActivity.setArticleListContent(
    articles: SnapshotStateList<Article>,
    isLoading: MutableState<Boolean>,
    searchQuery: MutableState<String>,
    onBackClick: () -> Unit,
    onEditArticle: (Article) -> Unit,
    onEditStock: (Article, MhdEntry) -> Unit,
    onAddManualArticle: () -> Unit,
    onQuickStockDelta: (Article, Int) -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            ArticleListScreen(
                articles = articles,
                isLoading = isLoading.value,
                searchQuery = searchQuery.value,
                onSearchQueryChange = { searchQuery.value = it },
                onBackClick = onBackClick,
                onEditArticle = onEditArticle,
                onEditStock = onEditStock,
                onAddManualArticle = onAddManualArticle,
                onQuickStockDelta = onQuickStockDelta
            )
        }
    }
}

fun ComponentActivity.setShoppingListContent(
    items: SnapshotStateList<Article>,
    onBackClick: () -> Unit,
    onRestockOne: (Article) -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            ShoppingListScreen(
                items = items,
                onBackClick = onBackClick,
                onRestockOne = onRestockOne
            )
        }
    }
}

fun ComponentActivity.setHistoryContent(
    historyList: SnapshotStateList<HistoryEntry>,
    onBackClick: () -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            HistoryScreen(historyList = historyList, onBackClick = onBackClick)
        }
    }
}
