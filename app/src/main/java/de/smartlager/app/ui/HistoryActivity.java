package de.smartlager.app.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import kotlin.Unit;

public class HistoryActivity extends ComponentActivity {
    private final SnapshotStateList<LagerFileStore.HistoryEntry> historyList = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenBridgeKt.setHistoryContent(this, historyList, () -> {
            finish();
            return Unit.INSTANCE;
        });

        LagerFileStore.LagerData data = LagerFileStore.loadData(this);
        historyList.addAll(data.history);
    }
}
