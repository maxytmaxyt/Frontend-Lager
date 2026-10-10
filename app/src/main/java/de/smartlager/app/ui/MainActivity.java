package de.smartlager.app.ui;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import android.view.View;
import android.widget.TextView;
import de.smartlager.app.R;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.service.LagerService;
import de.smartlager.app.model.Article;
import de.smartlager.app.ui.dialogs.ArticleDialogHelper;
import de.smartlager.app.utils.KioskManager;
import de.smartlager.app.ui.dialogs.ScanDialogManager;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private ScanDialogManager scanDialogManager;

    private final ActivityResultLauncher<Intent> scannerLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null)
                scanDialogManager.handleScanResult(result.getData().getStringExtra("SCAN_RESULT"));
        });

    private final ActivityResultLauncher<Intent> ocrLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null)
                scanDialogManager.executeFinalRequest(result.getData().getStringExtra("SCAN_RESULT"));
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        new Thread(() -> {
            KioskManager.setupKioskMode(MainActivity.this);
            Intent serviceIntent = new Intent(MainActivity.this, LagerService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                startForegroundService(serviceIntent);
            else
                startService(serviceIntent);
        }).start();

        scanDialogManager = new ScanDialogManager(this, scannerLauncher, ocrLauncher);

        setupCardButton(R.id.btnAddStock, ActionMode.ADD);
        setupCardButton(R.id.btnRemoveStock, ActionMode.REMOVE);
        setupCardButton(R.id.btnCreateArticle, ActionMode.CREATE);

        View btnAddManual = findViewById(R.id.btnAddManual);
        if (btnAddManual != null) {
            btnAddManual.setOnClickListener(v ->
                ArticleDialogHelper.showAddManualArticleDialog(this, this::updateStats));
        }

        findViewById(R.id.btnViewArticles).setOnClickListener(v ->
            startActivity(new Intent(this, ArticleListActivity.class)));

        findViewById(R.id.btnShoppingList).setOnClickListener(v ->
            startActivity(new Intent(this, ShoppingListActivity.class)));

        findViewById(R.id.btnHistoryLog).setOnClickListener(v ->
            startActivity(new Intent(this, HistoryActivity.class)));

        View btnSettings = findViewById(R.id.btnSettings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v ->
                startActivity(new Intent(this, AdminActivity.class)));
        }

        View btnToolbarSettings = findViewById(R.id.btnToolbarSettings);
        if (btnToolbarSettings != null) {
            btnToolbarSettings.setOnClickListener(v ->
                startActivity(new Intent(this, AdminActivity.class)));
        }

        updateStats();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStats();
    }

    private void updateStats() {
        Executors.newSingleThreadExecutor().execute(() -> {
            LagerData data = LagerFileStore.loadData(this);
            int artikelCount = data.articles.size();
            int bestandCount = 0;
            for (Article a : data.articles) bestandCount += a.menge;
            int katCount = data.categories.size();
            int finalBestand = bestandCount;
            int finalKat = katCount;
            runOnUiThread(() -> {
                TextView tvA = findViewById(R.id.tvStatArtikelCount);
                TextView tvB = findViewById(R.id.tvStatBestandCount);
                TextView tvK = findViewById(R.id.tvStatKatCount);
                if (tvA != null) tvA.setText(String.valueOf(artikelCount));
                if (tvB != null) tvB.setText(String.valueOf(finalBestand));
                if (tvK != null) tvK.setText(String.valueOf(finalKat));
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (scanDialogManager != null) scanDialogManager.dismiss();
        super.onDestroy();
    }

    private void setupCardButton(int id, ActionMode mode) {
        findViewById(id).setOnClickListener(v -> scanDialogManager.startMode(mode));
    }

    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (scanDialogManager.onKeyEvent(event)) return true;
        return super.dispatchKeyEvent(event);
    }
}
