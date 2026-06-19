package com.example.lagerverwaltung.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.config.LagerConfig;
import com.example.lagerverwaltung.core.ActionMode;
import com.example.lagerverwaltung.utils.KioskManager;
import com.example.lagerverwaltung.ui.dialogs.ScanDialogManager;
import com.example.lagerverwaltung.ui.dialogs.AdminDialogManager;

public class MainActivity extends AppCompatActivity {

    private ScanDialogManager scanDialogManager;
    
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
        KioskManager.checkPermissions(this);
        KioskManager.setupKioskMode(this);
        KioskManager.checkAndConnectWifi(this);
        setContentView(R.layout.activity_main);

        scanDialogManager = new ScanDialogManager(this, scannerLauncher, ocrLauncher);

        setupCardButton(R.id.btnAddStock, ActionMode.ADD);
        setupCardButton(R.id.btnRemoveStock, ActionMode.REMOVE);
        
        findViewById(R.id.btnViewArticles).setOnClickListener(v -> {
            Intent intent = new Intent(this, ArticleListActivity.class);
            startActivity(intent);
        });

        findViewById(R.id.cardStatus).setOnLongClickListener(v -> {
            AdminDialogManager.showExitDialog(this);
            return true;
        });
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
