package de.smartlager.app.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.LagerFileManager;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import kotlin.Unit;

public class HistoryActivity extends ComponentActivity {
    private final SnapshotStateList<LagerFileManager.HistoryEntry> historyList = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenBridgeKt.setHistoryContent(this, historyList, () -> {
            finish();
            return Unit.INSTANCE;
        });

        LagerFileManager.LagerData data = LagerFileManager.loadData(this);
        historyList.addAll(data.history);
    }
}
