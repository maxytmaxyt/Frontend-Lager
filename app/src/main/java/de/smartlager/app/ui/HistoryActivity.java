package de.smartlager.app.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.HistoryEntry;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import kotlin.Unit;

public class HistoryActivity extends ComponentActivity {
    private final SnapshotStateList<HistoryEntry> historyList = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenBridgeKt.setHistoryContent(this, historyList, () -> {
            finish();
            return Unit.INSTANCE;
        });

        LagerData data = LagerFileStore.loadData(this);
        historyList.addAll(data.history);
    }
}
