package de.smartlager.app.ui

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import de.smartlager.app.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityEspressoTest {

    @Test
    fun mainDashboardDisplaysCoreCardsAndOpensShoppingList() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.tvStatArtikelCount)).check(matches(isDisplayed()))
            onView(withId(R.id.btnAddStock)).check(matches(isDisplayed()))
            onView(withId(R.id.btnShoppingList)).perform(scrollTo())
            onView(withId(R.id.btnShoppingList)).check(matches(isDisplayed()))
            onView(withId(R.id.btnHistoryLog)).perform(scrollTo())
            onView(withId(R.id.btnHistoryLog)).check(matches(isDisplayed()))

            onView(withId(R.id.btnShoppingList)).perform(scrollTo(), click())

            scenario.onActivity { activity ->
                val nextIntent = shadowOf(activity).nextStartedActivity
                assertEquals(ShoppingListActivity::class.java.name, nextIntent?.component?.className)
            }
        }
    }
}
