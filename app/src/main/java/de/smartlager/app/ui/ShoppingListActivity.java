package de.smartlager.app.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.PostgresRepository;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import de.smartlager.app.ui.models.Article;
import kotlin.Unit;
import java.util.List;

public class ShoppingListActivity extends ComponentActivity {
    private final SnapshotStateList<Article> shoppingItems = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenBridgeKt.setShoppingListContent(this, shoppingItems, () -> {
            finish();
            return Unit.INSTANCE;
        });

        PostgresRepository.fetchAllArticles(new PostgresRepository.Callback<List<Article>>() {
            @Override public void onResult(List<Article> result) {
                shoppingItems.clear();
                for (Article a : result) {
                    if (a.menge <= a.minStock) {
                        shoppingItems.add(a);
                    }
                }
            }
            @Override public void onError(String message) {}
        });
    }
}
