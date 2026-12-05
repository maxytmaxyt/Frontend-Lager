package de.smartlager.app.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.compose.runtime.MutableState;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.model.Article;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import de.smartlager.app.ui.dialogs.ArticleDialogHelper;
import kotlin.Unit;

import java.util.List;

public class ArticleListActivity extends ComponentActivity {
    private static final String KEY_SEARCH_QUERY = "search_query";
    private final SnapshotStateList<Article> allArticles = SnapshotStateKt.mutableStateListOf();
    private final MutableState<Boolean> isLoading =
        SnapshotStateKt.mutableStateOf(false, SnapshotStateKt.structuralEqualityPolicy());
    private final MutableState<String> searchQuery =
        SnapshotStateKt.mutableStateOf("", SnapshotStateKt.structuralEqualityPolicy());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
            this,
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            searchQuery.setValue(savedInstanceState.getString(KEY_SEARCH_QUERY, ""));
        }

        ScreenBridgeKt.setArticleListContent(
            this,
            allArticles,
            isLoading,
            searchQuery,
            () -> { finish(); return Unit.INSTANCE; },
            article -> { ArticleDialogHelper.showEditArticleDialog(this, article, this::fetchArticles); return Unit.INSTANCE; },
            (article, entry) -> { ArticleDialogHelper.showEditStockDialog(this, article, entry, this::fetchArticles); return Unit.INSTANCE; },
            () -> { ArticleDialogHelper.showAddManualArticleDialog(this, this::fetchArticles); return Unit.INSTANCE; },
            (article, delta) -> {
                adjustStock(article, delta);
                return Unit.INSTANCE;
            }
        );

        fetchArticles();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_SEARCH_QUERY, searchQuery.getValue());
    }

    @Override
    protected void onResume() {
        super.onResume();
        fetchArticles();
    }

    private void adjustStock(Article article, int delta) {
        String identifier = (article.barcode != null && !article.barcode.trim().isEmpty())
            ? article.barcode
            : String.valueOf(article.id);
        ActionMode mode = delta >= 0 ? ActionMode.ADD : ActionMode.REMOVE;
        InventoryRepository.executeMovement(this, mode, identifier, Math.abs(delta), new InventoryRepository.ApiCallback() {
            @Override public void onSuccess(String response) {
                fetchArticles();
            }

            @Override public void onError(String message) {
                Toast.makeText(ArticleListActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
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
