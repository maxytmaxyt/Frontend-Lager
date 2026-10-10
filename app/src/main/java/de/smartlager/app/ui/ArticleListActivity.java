package de.smartlager.app.ui;

import android.os.Bundle;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.MutableState;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.model.Article;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import de.smartlager.app.ui.dialogs.ArticleDialogHelper;
import kotlin.Unit;

import java.util.List;

public class ArticleListActivity extends ComponentActivity {
    private final SnapshotStateList<Article> allArticles = SnapshotStateKt.mutableStateListOf();
    private final MutableState<Boolean> isLoading =
        SnapshotStateKt.mutableStateOf(false, SnapshotStateKt.structuralEqualityPolicy());
    private final MutableState<String> searchQuery =
        SnapshotStateKt.mutableStateOf("", SnapshotStateKt.structuralEqualityPolicy());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScreenBridgeKt.setArticleListContent(
            this,
            allArticles,
            isLoading,
            searchQuery,
            () -> { finish(); return Unit.INSTANCE; },
            article -> { ArticleDialogHelper.showEditArticleDialog(this, article, this::fetchArticles); return Unit.INSTANCE; },
            (article, entry) -> { ArticleDialogHelper.showEditStockDialog(this, article, entry, this::fetchArticles); return Unit.INSTANCE; },
            () -> { ArticleDialogHelper.showAddManualArticleDialog(this, this::fetchArticles); return Unit.INSTANCE; }
        );

        fetchArticles();
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchArticles();
    }

    private void fetchArticles() {
        isLoading.setValue(true);
        LagerRepository.fetchAllArticles(new LagerRepository.Callback<List<Article>>() {
            @Override public void onResult(List<Article> result) {
                allArticles.clear();
                allArticles.addAll(result);
                isLoading.setValue(false);
            }
            @Override public void onError(String message) {
                isLoading.setValue(false);
            }
        });
    }
}
