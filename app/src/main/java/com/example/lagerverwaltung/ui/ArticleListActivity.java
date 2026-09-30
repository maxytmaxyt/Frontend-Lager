package com.example.lagerverwaltung.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.MutableState;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import com.example.lagerverwaltung.data.PostgresRepository;
import com.example.lagerverwaltung.ui.compose.ArticleListScreenKt;
import com.example.lagerverwaltung.ui.compose.ThemeKt;
import com.example.lagerverwaltung.ui.models.Article;
import androidx.activity.compose.ComponentActivityKt;
import kotlin.Unit;
import java.util.List;

public class ArticleListActivity extends ComponentActivity {
    private final SnapshotStateList<Article> allArticles = SnapshotStateKt.mutableStateListOf();
    private final MutableState<Boolean> isLoading =
        SnapshotStateKt.mutableStateOf(false, SnapshotStateKt.structuralEqualityPolicy());
    private final MutableState<String> searchQuery =
        SnapshotStateKt.mutableStateOf("", SnapshotStateKt.structuralEqualityPolicy());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ComponentActivityKt.setContent(this, null, (composer, i) -> {
            ThemeKt.LagerverwaltungTheme((c1, i1) -> {
                ArticleListScreenKt.ArticleListScreen(
                    allArticles,
                    isLoading.getValue(),
                    searchQuery.getValue(),
                    query -> { searchQuery.setValue(query); return Unit.INSTANCE; },
                    () -> { finish(); return Unit.INSTANCE; },
                    c1, 0
                );
                return Unit.INSTANCE;
            }, composer, 0);
            return Unit.INSTANCE;
        });

        fetchArticles();
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchArticles();
    }

    private void fetchArticles() {
        isLoading.setValue(true);
        PostgresRepository.fetchAllArticles(new PostgresRepository.Callback<List<Article>>() {
            @Override public void onResult(List<Article> result) {
                allArticles.clear();
                allArticles.addAll(result);
                isLoading.setValue(false);
            }
            @Override public void onError(String message) {
                isLoading.setValue(false);
            }
        });
    }
}
