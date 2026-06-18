package com.example.lagerverwaltung;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;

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

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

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
                    Snackbar.make(rvArticles, "Netzwerkfehler: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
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
                                String name = obj.getString("name");
                                int totalMenge = obj.getInt("menge");
                                
                                List<MhdEntry> mhdList = new ArrayList<>();
                                if (obj.has("varianten")) {
                                    JSONArray varArr = obj.getJSONArray("varianten");
                                    for (int v = 0; v < varArr.length(); v++) {
                                        JSONObject varObj = varArr.getJSONObject(v);
                                        String varBez = varObj.getString("bezeichnung");
                                        if (varObj.has("bestand")) {
                                            JSONArray bestandArr = varObj.getJSONArray("bestand");
                                            for (int j = 0; j < bestandArr.length(); j++) {
                                                JSONObject bEntry = bestandArr.getJSONObject(j);
                                                String mhd = bEntry.optString("mhd", null);
                                                String formattedMhd = "Kein MHD";
                                                
                                                if (mhd != null && !mhd.isEmpty() && !mhd.equals("null")) {
                                                    try {
                                                        // Convert YYYY-MM-DD to DD.MM.YYYY
                                                        String[] parts = mhd.split("-");
                                                        if (parts.length == 3) {
                                                            formattedMhd = parts[2] + "." + parts[1] + "." + parts[0];
                                                        } else {
                                                            formattedMhd = mhd;
                                                        }
                                                    } catch (Exception e) {
                                                        formattedMhd = mhd;
                                                    }
                                                }
                                                mhdList.add(new MhdEntry(varBez, formattedMhd, bEntry.getInt("menge")));
                                            }
                                        }
                                    }
                                }
                                allArticles.add(new Article(name, totalMenge, mhdList));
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
        String variant;
        String mhd;
        int menge;
        MhdEntry(String variant, String mhd, int menge) { 
            this.variant = variant;
            this.mhd = mhd; 
            this.menge = menge; 
        }
    }

    private static class Article {
        String name;
        int menge;
        List<MhdEntry> mhdEntries;
        boolean expanded = false;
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
                StringBuilder sbShort = new StringBuilder();
                StringBuilder sbFull = new StringBuilder();
                
                for (MhdEntry me : a.mhdEntries) {
                    String line = "• " + me.variant + ": " + me.menge + "x (MHD: " + me.mhd + ")\n";
                    sbFull.append(line);
                    sbShort.append(me.mhd).append(", ");
                }
                
                String shortText = sbShort.toString();
                holder.tvStatus.setText("MHDs: " + shortText.substring(0, shortText.length() - 2));
                holder.tvMhdDetails.setText(sbFull.toString().trim());
            } else {
                holder.tvStatus.setText("Kein MHD hinterlegt");
                holder.tvMhdDetails.setText("Keine Bestandsdetails verfügbar.");
            }

            holder.llMhdContainer.setVisibility(a.expanded ? View.VISIBLE : View.GONE);
            
            holder.itemView.setOnClickListener(v -> {
                a.expanded = !a.expanded;
                notifyItemChanged(position);
            });
        }

        @Override public int getItemCount() { return articles.size(); }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvQuantity, tvStatus, tvMhdDetails;
            LinearLayout llMhdContainer;
            ViewHolder(View v) {
                super(v);
                tvName = v.findViewById(R.id.tvArticleName);
                tvQuantity = v.findViewById(R.id.tvArticleQuantity);
                tvStatus = v.findViewById(R.id.tvLastAdded);
                tvMhdDetails = v.findViewById(R.id.tvMhdDetails);
                llMhdContainer = v.findViewById(R.id.llMhdContainer);
            }
        }
    }
}
