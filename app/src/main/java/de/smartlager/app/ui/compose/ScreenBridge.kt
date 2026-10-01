package de.smartlager.app.ui.compose

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import de.smartlager.app.data.LagerFileManager
import de.smartlager.app.ui.models.Article

fun ComponentActivity.setShoppingListContent(
    items: List<Article>,
    onBackClick: () -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            ShoppingListScreen(items = items, onBackClick = onBackClick)
        }
    }
}

fun ComponentActivity.setHistoryContent(
    historyList: List<LagerFileManager.HistoryEntry>,
    onBackClick: () -> Unit
) {
    setContent {
        LagerverwaltungTheme {
            HistoryScreen(historyList = historyList, onBackClick = onBackClick)
        }
    }
}
