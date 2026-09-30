package com.example.lagerverwaltung.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import com.example.lagerverwaltung.data.PostgresRepository;
import com.example.lagerverwaltung.ui.compose.ShoppingListScreenKt;
import com.example.lagerverwaltung.ui.compose.ThemeKt;
import com.example.lagerverwaltung.ui.models.Article;
import androidx.activity.compose.ComponentActivityKt;
import kotlin.Unit;
import java.util.List;

public class ShoppingListActivity extends ComponentActivity {
    private final SnapshotStateList<Article> shoppingItems = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ComponentActivityKt.setContent(this, null, (composer, i) -> {
            ThemeKt.LagerverwaltungTheme((c1, i1) -> {
                ShoppingListScreenKt.ShoppingListScreen(
                    shoppingItems,
                    () -> { finish(); return Unit.INSTANCE; },
                    c1, 0
                );
                return Unit.INSTANCE;
            }, composer, 0);
            return Unit.INSTANCE;
        });

        PostgresRepository.fetchAllArticles(new PostgresRepository.Callback<List<Article>>() {
            @Override public void onResult(List<Article> result) {
                shoppingItems.clear();
                for (Article a : result) {
                    if (a.menge <= 1) {
                        shoppingItems.add(a);
                    }
                }
            }
            @Override public void onError(String message) {}
        });
    }
}
