package com.example.lagerverwaltung.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.network.NetworkClient;
import com.example.lagerverwaltung.ui.adapter.ArticleAdapter;
import com.example.lagerverwaltung.ui.adapter.ListItem;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.utils.JsonParser;
import com.google.android.material.snackbar.Snackbar;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;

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
        rvArticles.setLayoutManager(new LinearLayoutManager(this));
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
                Collections.sort(sorted, (a1, a2) -> a1.name.compareToIgnoreCase(a2.name));
                for (Article a : sorted) items.add(new ListItem(a));
            }
        }
        adapter.updateData(items);
    }

    private void fetchArticles() {
        progressBar.setVisibility(View.VISIBLE);
        NetworkClient.getInstance().get("artikel", new Callback() {
            @Override public void onFailure(@NonNull Call c, @NonNull IOException e) {
                runOnUiThread(() -> { progressBar.setVisibility(View.GONE); Snackbar.make(rvArticles, "Fehler: " + e.getMessage(), Snackbar.LENGTH_LONG).show(); });
            }
            @Override public void onResponse(@NonNull Call c, @NonNull Response r) throws IOException {
                try (ResponseBody b = r.body()) {
                    final String body = b != null ? b.string() : "{\"data\":[]}";
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        if (r.isSuccessful()) {
                            allArticles.clear();
                            allArticles.addAll(JsonParser.parseArticles(body));
                            updateList();
                        }
                    });
                }
            }
        });
    }
}
