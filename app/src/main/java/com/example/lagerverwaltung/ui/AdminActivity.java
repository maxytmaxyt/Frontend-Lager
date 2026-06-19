package com.example.lagerverwaltung.ui;

import android.content.Intent;
import android.os.Bundle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.TextView;
import com.google.android.material.appbar.MaterialToolbar;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.network.NetworkClient;
import com.example.lagerverwaltung.ui.adapter.AdminArticleAdapter;
import com.example.lagerverwaltung.ui.dialogs.ScanDialogManager;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.utils.JsonParser;
import java.util.ArrayList;
import java.util.List;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class AdminActivity extends AppCompatActivity {
    private AdminArticleAdapter adapter;
    private final List<Article> articles = new ArrayList<>();
    private ScanDialogManager scanManager;

    private final ActivityResultLauncher<Intent> sL = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
        if (r.getResultCode() == RESULT_OK && r.getData() != null) scanManager.handleScanResult(r.getData().getStringExtra("SCAN_RESULT"));
    });
    private final ActivityResultLauncher<Intent> oL = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
        if (r.getResultCode() == RESULT_OK && r.getData() != null) scanManager.executeFinalRequest(r.getData().getStringExtra("SCAN_RESULT"));
    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);
        
        MaterialToolbar toolbar = findViewById(R.id.toolbarAdmin);
        toolbar.setNavigationOnClickListener(v -> finish());

        scanManager = new ScanDialogManager(this, sL, oL);
        RecyclerView rv = findViewById(R.id.rvAdminArticles);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AdminArticleAdapter(articles, this);
        rv.setAdapter(adapter);

        findViewById(R.id.btnExitKiosk).setOnClickListener(v -> { stopLockTask(); finish(); });
        findViewById(R.id.btnRefreshAdmin).setOnClickListener(v -> fetchArticles());
        findViewById(R.id.btnMassAdmin).setOnClickListener(v -> scanManager.startMode(ActionMode.MASS_CREATE));
        fetchArticles();
    }

    private void fetchArticles() {
        NetworkClient.getInstance().get("artikel", new Callback() {
            @Override public void onFailure(Call c, java.io.IOException e) {}
            @Override public void onResponse(Call c, Response r) throws java.io.IOException {
                try (ResponseBody b = r.body()) {
                    if (r.isSuccessful() && b != null) {
                        List<Article> fetched = JsonParser.parseArticles(b.string());
                        runOnUiThread(() -> { 
                            articles.clear(); 
                            articles.addAll(fetched); 
                            adapter.notifyDataSetChanged();
                            TextView tvStats = findViewById(R.id.tvAdminStats);
                            if (tvStats != null) tvStats.setText(getString(R.string.admin_stats_format, articles.size()));
                        });
                    }
                }
            }
        });
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (scanManager.onKeyEvent(event)) return true;
        return super.dispatchKeyEvent(event);
    }
}
