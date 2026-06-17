package com.example.lagerverwaltung;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ArticleListActivity extends AppCompatActivity {

    private RecyclerView rvArticles;
    private ProgressBar progressBar;
    private EditText etSearch;
    private final OkHttpClient httpClient = new OkHttpClient();
    private ArticleAdapter adapter;
    private List<Article> allArticles = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_article_list);

        rvArticles = findViewById(R.id.rvArticles);
        progressBar = findViewById(R.id.progressBar);
        etSearch = findViewById(R.id.etSearch);

        findViewById(R.id.toolbar).setOnClickListener(v -> finish());

        rvArticles.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ArticleAdapter();
        rvArticles.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        String baseUrl = getIntent().getStringExtra("BASE_URL");
        String apiKey = getIntent().getStringExtra("API_KEY");

        if (baseUrl != null) {
            fetchArticles(baseUrl, apiKey);
        }
    }

    private void filter(String text) {
        if (text.isEmpty()) {
            adapter.updateData(allArticles);
        } else {
            List<Article> filtered = allArticles.stream()
                    .filter(a -> a.name.toLowerCase().contains(text.toLowerCase()))
                    .collect(Collectors.toList());
            adapter.updateData(filtered);
        }
    }

    private void fetchArticles(String baseUrl, String apiKey) {
        progressBar.setVisibility(View.VISIBLE);
        String url = baseUrl + (baseUrl.endsWith("/") ? "" : "/") + "artikel";

        Request.Builder builder = new Request.Builder().url(url).get();
        if (apiKey != null && !apiKey.isEmpty()) {
            builder.addHeader("X-API-Key", apiKey);
        }

        httpClient.newCall(builder.build()).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(ArticleListActivity.this, "Netzwerkfehler: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                final String body = response.body() != null ? response.body().string() : "{\"data\":[]}";
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    if (response.isSuccessful()) {
                        try {
                            JSONObject jsonResponse = new JSONObject(body);
                            JSONArray arr = jsonResponse.getJSONArray("data");
                            allArticles.clear();
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject obj = arr.getJSONObject(i);
                                
                                List<MhdEntry> mhdList = new ArrayList<>();
                                if (obj.has("bestand")) {
                                    JSONArray bestandArr = obj.getJSONArray("bestand");
                                    for (int j = 0; j < bestandArr.length(); j++) {
                                        JSONObject bEntry = bestandArr.getJSONObject(j);
                                        String mhd = bEntry.optString("mhd", "Kein MHD");
                                        if (mhd.equals("null")) mhd = "Kein MHD";
                                        mhdList.add(new MhdEntry(mhd, bEntry.getInt("menge")));
                                    }
                                }
                                
                                allArticles.add(new Article(obj.getString("name"), obj.getInt("menge"), mhdList));
                            }
                            adapter.updateData(allArticles);
                        } catch (JSONException e) {
                            Toast.makeText(ArticleListActivity.this, "Datenfehler: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    } else {
                        Toast.makeText(ArticleListActivity.this, "Fehler " + response.code(), Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private static class MhdEntry {
        String mhd;
        int menge;
        MhdEntry(String mhd, int menge) { this.mhd = mhd; this.menge = menge; }
    }

    private static class Article {
        String name;
        int menge;
        List<MhdEntry> mhdEntries;
        Article(String name, int menge, List<MhdEntry> mhdEntries) { 
            this.name = name; 
            this.menge = menge; 
            this.mhdEntries = mhdEntries;
        }
    }

    private static class ArticleAdapter extends RecyclerView.Adapter<ArticleAdapter.ViewHolder> {
        private final List<Article> articles = new ArrayList<>();

        void updateData(List<Article> newArticles) {
            articles.clear();
            articles.addAll(newArticles);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_article, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Article a = articles.get(position);
            holder.tvName.setText(a.name);
            holder.tvQuantity.setText(String.valueOf(a.menge));
            
            if (a.mhdEntries != null && !a.mhdEntries.isEmpty()) {
                StringBuilder sb = new StringBuilder("MHDs: ");
                for (MhdEntry me : a.mhdEntries) {
                    sb.append(me.mhd).append(" (").append(me.menge).append("), ");
                }
                String s = sb.toString();
                holder.tvStatus.setText(s.substring(0, s.length() - 2));
            } else {
                holder.tvStatus.setText("Kein MHD hinterlegt");
            }
        }

        @Override public int getItemCount() { return articles.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvQuantity, tvStatus;
            ViewHolder(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvArticleName);
                tvQuantity = v.findViewById(R.id.tvArticleQuantity);
                tvStatus = v.findViewById(R.id.tvLastAdded);
            }
        }
    }
}
