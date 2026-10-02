package de.smartlager.app.ui.compose

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.snapshots.SnapshotStateList
import de.smartlager.app.data.LagerFileManager
import de.smartlager.app.ui.models.Article

fun ComponentActivity.setArticleListContent(
    articles: SnapshotStateList<Article>,
    isLoading: MutableState<Boolean>,
    searchQuery: MutableState<String>,
    onBackClick: () -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            ArticleListScreen(
                articles = articles,
                isLoading = isLoading.value,
                searchQuery = searchQuery.value,
                onSearchQueryChange = { searchQuery.value = it },
                onBackClick = onBackClick
            )
        }
    }
}

fun ComponentActivity.setShoppingListContent(
    items: SnapshotStateList<Article>,
    onBackClick: () -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            ShoppingListScreen(items = items, onBackClick = onBackClick)
        }
    }
}

fun ComponentActivity.setHistoryContent(
    historyList: SnapshotStateList<LagerFileManager.HistoryEntry>,
    onBackClick: () -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            HistoryScreen(historyList = historyList, onBackClick = onBackClick)
        }
    }
}
