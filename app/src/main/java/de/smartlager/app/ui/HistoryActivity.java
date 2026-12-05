package de.smartlager.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.HistoryEntry;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import kotlin.Unit;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HistoryActivity extends ComponentActivity {
    private final SnapshotStateList<HistoryEntry> historyList = SnapshotStateKt.mutableStateListOf();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
            this,
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        ScreenBridgeKt.setHistoryContent(this, historyList, () -> {
            finish();
            return Unit.INSTANCE;
        });

        loadHistory();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadHistory();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private void loadHistory() {
        executor.execute(() -> {
            LagerData data = LagerFileStore.loadData(getApplicationContext());
            List<HistoryEntry> loaded = data.history;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                historyList.clear();
                if (loaded != null) {
                    historyList.addAll(loaded);
                }
            });
        });
    }
}
