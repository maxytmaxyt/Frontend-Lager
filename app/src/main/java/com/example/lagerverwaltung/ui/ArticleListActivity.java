package com.example.lagerverwaltung.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.ui.adapter.ArticleAdapter;
import com.example.lagerverwaltung.ui.adapter.ListItem;
import com.example.lagerverwaltung.ui.models.Article;

import java.util.*;
import java.util.stream.Collectors;

public class ArticleListActivity extends AppCompatActivity {
    private RecyclerView rvArticles;
    private ProgressBar progressBar;
    private EditText etSearch;
    private ArticleAdapter adapter;
    private final List<Article> allArticles = new ArrayList<>();
    private final Set<String> collapsedCategories = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_article_list);
        rvArticles = findViewById(R.id.rvArticles);
        progressBar = findViewById(R.id.progressBar);
        etSearch = findViewById(R.id.etSearch);
        setupToolbar();

        int spanCount = getResources().getConfiguration().screenWidthDp >= 600 ? 2 : 1;
        GridLayoutManager glm = new GridLayoutManager(this, spanCount);
        glm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return adapter.getItemViewType(position) == ListItem.TYPE_CATEGORY ? spanCount : 1;
            }
        });
        rvArticles.setLayoutManager(glm);

        adapter = new ArticleAdapter(collapsedCategories, this::updateList);
        rvArticles.setAdapter(adapter);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { updateList(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        fetchArticles();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void updateList() {
        String query = etSearch.getText().toString().toLowerCase();
        List<ListItem> items = new ArrayList<>();
        Map<String, List<Article>> grouped = allArticles.stream()
                .filter(a -> a.name.toLowerCase().contains(query))
                .collect(Collectors.groupingBy(a -> a.category, TreeMap::new, Collectors.toList()));
        for (Map.Entry<String, List<Article>> entry : grouped.entrySet()) {
            String cat = entry.getKey();
            boolean isCollapsed = collapsedCategories.contains(cat);
            items.add(new ListItem(cat, isCollapsed));
            if (!isCollapsed) {
                List<Article> sorted = entry.getValue();
                sorted.sort((a1, a2) -> a1.name.compareToIgnoreCase(a2.name));
                for (Article a : sorted) items.add(new ListItem(a));
            }
        }
        adapter.updateData(items);
    }

    private void fetchArticles() {
        progressBar.setVisibility(View.VISIBLE);

        new Thread(() -> {
            try {
                com.example.lagerverwaltung.data.AppDatabase db = com.example.lagerverwaltung.data.AppDatabase.getDatabase(this);
                java.util.List<com.example.lagerverwaltung.data.dao.ArticleWithMhd> dbArticles = db.lagerDao().getFullArticlesWithMhd();

                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    allArticles.clear();
                    for (com.example.lagerverwaltung.data.dao.ArticleWithMhd am : dbArticles) {
                        java.util.List<com.example.lagerverwaltung.ui.models.MhdEntry> mhdEntries = new java.util.ArrayList<>();
                        for (com.example.lagerverwaltung.data.dao.VarianteWithBestand vb : am.variantenWithBestand) {
                            for (com.example.lagerverwaltung.data.entity.Bestand b : vb.bestand) {
                                mhdEntries.add(new com.example.lagerverwaltung.ui.models.MhdEntry((int) b.id, vb.variante.bezeichnung, b.mhd, b.menge));
                            }
                        }
                        allArticles.add(new Article(am.artikel.name, am.artikel.kategorie != null ? am.artikel.kategorie : "Unsortiert", am.artikel.imageUrl, am.artikel.menge, mhdEntries));
                    }
                    updateList();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    com.google.android.material.snackbar.Snackbar.make(rvArticles, "Fehler: " + e.getMessage(), com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}
