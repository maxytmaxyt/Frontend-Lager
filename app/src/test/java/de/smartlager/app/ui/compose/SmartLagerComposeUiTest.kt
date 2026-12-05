package de.smartlager.app.ui.compose

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DarkMode
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import de.smartlager.app.model.Article
import de.smartlager.app.model.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SmartLagerComposeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun shoppingListScreenDisplaysEmptyStateWhenNoLowStockItems() {
        composeTestRule.setContent {
            LagerverwaltungTheme {
                ShoppingListScreen(
                    items = emptyList(),
                    onBackClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Alles vorrätig!").assertIsDisplayed()
    }

    @Test
    fun shoppingListScreenDisplaysLowStockItemAndTriggersRestock() {
        var restockedArticle: Article? = null
        val milk = Article(1L, "Vollmilch 3,5%", "Getränke", "", 1).apply {
            minStock = 3
        }

        composeTestRule.setContent {
            LagerverwaltungTheme {
                ShoppingListScreen(
                    items = listOf(milk),
                    onBackClick = {},
                    onRestockOne = { restockedArticle = it }
                )
            }
        }

        composeTestRule.onNodeWithText("Vollmilch 3,5%").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bestand: 1 / Min: 3").assertIsDisplayed()
        composeTestRule.onNodeWithText("+1").performClick()

        assertEquals(1L, restockedArticle?.id)
    }

    @Test
    fun articleListScreenAdaptiveTabletDarkModeAndStateRestoration() {
        val restorationTester = StateRestorationTester(composeTestRule)
        val articles = listOf(
            Article(1L, "Haferflocken", "Lebensmittel (Grundnahrungsmittel)", "", 8).apply {
                minStock = 2
            },
            Article(2L, "Olivenöl", "Lebensmittel (Grundnahrungsmittel)", "", 1).apply {
                minStock = 2
            }
        )
        var query by mutableStateOf("")

        restorationTester.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(900.dp, 800.dp)) then
                    DeviceConfigurationOverride.DarkMode(true)
            ) {
                LagerverwaltungTheme(darkTheme = true) {
                    ArticleListScreen(
                        articles = articles,
                        isLoading = false,
                        searchQuery = query,
                        onSearchQueryChange = { query = it },
                        onBackClick = {},
                        onEditArticle = {},
                        onEditStock = { _, _ -> }
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Haferflocken").assertIsDisplayed()
        composeTestRule.onNodeWithText("Olivenöl").assertIsDisplayed()

        // Filter auf "Knapper Bestand (1)" umschalten und State-Wiederherstellung prüfen
        composeTestRule.onNodeWithText("Knapper Bestand (1)").performClick()
        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("Olivenöl").assertIsDisplayed()
        composeTestRule.onNodeWithText("Haferflocken").assertDoesNotExist()
    }

    @Test
    fun historyScreenFiltersAndRestoresChipSelection() {
        val restorationTester = StateRestorationTester(composeTestRule)
        val entries = listOf(
            HistoryEntry("28.11.2026 10:00:00", "Bestand zugefügt", "Vollmilch (+2)"),
            HistoryEntry("28.11.2026 11:00:00", "Bestand entnommen", "Spaghetti (-1)")
        )

        restorationTester.setContent {
            LagerverwaltungTheme {
                HistoryScreen(
                    historyList = entries,
                    onBackClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Entnahme").performClick()
        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("Spaghetti (-1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Vollmilch (+2)").assertDoesNotExist()
    }
}
