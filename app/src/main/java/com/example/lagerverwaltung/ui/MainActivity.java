package com.example.lagerverwaltung.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.utils.KioskManager;
import com.example.lagerverwaltung.ui.dialogs.ScanDialogManager;
import com.example.lagerverwaltung.ui.dialogs.AdminDialogManager;

public class MainActivity extends AppCompatActivity {

    private ScanDialogManager scanDialogManager;
    private androidx.appcompat.app.AlertDialog adminDialog;
    
    private final ActivityResultLauncher<Intent> scannerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    scanDialogManager.handleScanResult(result.getData().getStringExtra("SCAN_RESULT"));
                }
            });

    private final ActivityResultLauncher<Intent> ocrLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    scanDialogManager.executeFinalRequest(result.getData().getStringExtra("SCAN_RESULT"));
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        // Move slow initialization to background thread
        new Thread(() -> {
            // Initialize Firebase Crashlytics lazily in background
            com.google.firebase.crashlytics.FirebaseCrashlytics crashlytics = 
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance();
            crashlytics.setCrashlyticsCollectionEnabled(true);
            crashlytics.log("MainActivity onCreate");

            KioskManager.setupKioskMode(MainActivity.this);

            // Start Native Background Service (API Server)
            Intent serviceIntent = new Intent(MainActivity.this, com.example.lagerverwaltung.service.LagerService.class);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
        }).start();

        scanDialogManager = new ScanDialogManager(this, scannerLauncher, ocrLauncher);

        setupCardButton(R.id.btnAddStock, ActionMode.ADD);
        setupCardButton(R.id.btnRemoveStock, ActionMode.REMOVE);
        
        findViewById(R.id.btnViewArticles).setOnClickListener(v -> {
            Intent intent = new Intent(this, ArticleListActivity.class);
            startActivity(intent);
        });

        findViewById(R.id.cardStatus).setOnLongClickListener(v -> {
            adminDialog = AdminDialogManager.showExitDialog(this);
            return true;
        });
    }

    @Override
    protected void onDestroy() {
        if (scanDialogManager != null) {
            scanDialogManager.dismiss();
        }
        if (adminDialog != null && adminDialog.isShowing()) {
            adminDialog.dismiss();
        }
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
