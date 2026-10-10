package de.smartlager.app.utils;

import static org.junit.Assert.assertEquals;

import de.smartlager.app.model.Article;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ProductCategoryTest {
    @Test
    public void normalizeRecognizesPastaFromProductName() {
        assertEquals("Nudeln", ProductCategory.normalize("Unsortiert", "Barilla Spaghetti"));
    }

    @Test
    public void suggestReusesCategoryForSameProductWithDifferentPackageSize() {
        Article existing = new Article(42, "Kinder Country 211.5 g", "Süßigkeiten & Snacks", "", 4);

        String suggestion = ProductCategory.suggest(
            "Unsortiert",
            "Kinder Country 40 g",
            Collections.emptyList(),
            Collections.singletonList(existing),
            Arrays.asList("Süßigkeiten & Snacks", "Nudeln")
        );

        assertEquals("Süßigkeiten & Snacks", suggestion);
    }

    @Test
    public void suggestDoesNotGuessWhenProductNameMatchesTwoCategoriesEqually() {
        List<Article> existing = Arrays.asList(
            new Article(1, "Acme Regal XL", "Büro", "", 1),
            new Article(2, "Acme Regal Pro", "Werkzeug", "", 1)
        );

        String suggestion = ProductCategory.suggest(
            "Unsortiert",
            "Acme Regal",
            Collections.emptyList(),
            existing,
            Arrays.asList("Büro", "Werkzeug")
        );

        assertEquals("Unsortiert", suggestion);
    }
}