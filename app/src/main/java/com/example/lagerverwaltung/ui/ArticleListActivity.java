package com.example.lagerverwaltung.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.mutableStateListOf;
import androidx.compose.runtime.mutableStateOf;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import com.example.lagerverwaltung.ui.compose.ArticleListScreen;
import com.example.lagerverwaltung.ui.compose.LagerverwaltungTheme;
import com.example.lagerverwaltung.ui.models.Article;
import androidx.activity.compose.ComponentActivityKt;

public class ArticleListActivity extends ComponentActivity {
    private final SnapshotStateList<Article> allArticles = mutableStateListOf();
    private final androidx.compose.runtime.MutableState<Boolean> isLoading = mutableStateOf(false);
    private final androidx.compose.runtime.MutableState<String> searchQuery = mutableStateOf("");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        ComponentActivityKt.setContent(this, null, (composer, i) -> {
            LagerverwaltungTheme(() -> {
                ArticleListScreen(
                    allArticles,
                    isLoading.getValue(),
                    searchQuery.getValue(),
                    query -> {
                        searchQuery.setValue(query);
                        return null;
                    },
                    composer, 0
                );
                return null;
            }, composer, 0);
            return null;
        });

        fetchArticles();
    }

    private void setupToolbar() {
    }

    private void fetchArticles() {
        isLoading.setValue(true);

        new Thread(() -> {
            try {
                com.example.lagerverwaltung.data.AppDatabase db = com.example.lagerverwaltung.data.AppDatabase.getDatabase(this);
                java.util.List<com.example.lagerverwaltung.data.dao.ArticleWithMhd> dbArticles = db.lagerDao().getFullArticlesWithMhd();

                runOnUiThread(() -> {
                    isLoading.setValue(false);
                    allArticles.clear();
                    for (com.example.lagerverwaltung.data.dao.ArticleWithMhd am : dbArticles) {
                        java.util.List<com.example.lagerverwaltung.ui.models.MhdEntry> mhdEntries = new java.util.ArrayList<>();
                        for (com.example.lagerverwaltung.data.dao.VarianteWithBestand vb : am.variantenWithBestand) {
                            for (com.example.lagerverwaltung.data.entity.Bestand b : vb.bestand) {
                                mhdEntries.add(new com.example.lagerverwaltung.ui.models.MhdEntry((int) b.id, vb.variante.bezeichnung, b.mhd, b.menge));
                            }
                        }
                        java.util.List<String> locationNames = am.assignedLagerorte.stream().map(l -> l.name).collect(java.util.stream.Collectors.toList());
                        Article art = new Article(am.artikel.name, am.artikel.kategorie != null ? am.artikel.kategorie : "Unsortiert", am.artikel.imageUrl, am.artikel.menge, mhdEntries);
                        art.id = am.artikel.id;
                        art.parentId = am.artikel.parentId;
                        art.isGroup = am.artikel.isGroup;
                        art.assignedLagerorte = locationNames;
                        allArticles.add(art);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    isLoading.setValue(false);
                });
            }
        }).start();
    }
}
