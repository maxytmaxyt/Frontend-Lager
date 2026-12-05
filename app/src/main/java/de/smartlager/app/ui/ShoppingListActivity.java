package de.smartlager.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.model.Article;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import kotlin.Unit;

import java.util.List;

public class ShoppingListActivity extends ComponentActivity {
    private final SnapshotStateList<Article> shoppingItems = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
            this,
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        ScreenBridgeKt.setShoppingListContent(
            this,
            shoppingItems,
            () -> {
                finish();
                return Unit.INSTANCE;
            },
            article -> {
                restockOne(article);
                return Unit.INSTANCE;
            }
        );

        loadShoppingItems();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadShoppingItems();
    }

    private void restockOne(Article article) {
        String identifier = (article.barcode != null && !article.barcode.trim().isEmpty())
            ? article.barcode
            : String.valueOf(article.id);
        InventoryRepository.executeMovement(this, ActionMode.ADD, identifier, 1, new InventoryRepository.ApiCallback() {
            @Override public void onSuccess(String response) {
                Toast.makeText(ShoppingListActivity.this, article.name + " (+1) nachgefüllt", Toast.LENGTH_SHORT).show();
                loadShoppingItems();
            }

            @Override public void onError(String message) {
                Toast.makeText(ShoppingListActivity.this, "Fehler: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadShoppingItems() {
        LagerRepository.fetchAllArticles(new LagerRepository.Callback<List<Article>>() {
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
