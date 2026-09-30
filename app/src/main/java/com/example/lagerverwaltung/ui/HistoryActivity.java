package com.example.lagerverwaltung.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import com.example.lagerverwaltung.data.LagerFileManager;
import com.example.lagerverwaltung.ui.compose.HistoryScreenKt;
import com.example.lagerverwaltung.ui.compose.ThemeKt;
import androidx.activity.compose.ComponentActivityKt;
import kotlin.Unit;

public class HistoryActivity extends ComponentActivity {
    private final SnapshotStateList<LagerFileManager.HistoryEntry> historyList = SnapshotStateKt.mutableStateListOf();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ComponentActivityKt.setContent(this, null, (composer, i) -> {
            ThemeKt.LagerverwaltungTheme((c1, i1) -> {
                HistoryScreenKt.HistoryScreen(
                    historyList,
                    () -> { finish(); return Unit.INSTANCE; },
                    c1, 0
                );
                return Unit.INSTANCE;
            }, composer, 0);
            return Unit.INSTANCE;
        });

        LagerFileManager.LagerData data = LagerFileManager.loadData(this);
        historyList.addAll(data.history);
    }
}
