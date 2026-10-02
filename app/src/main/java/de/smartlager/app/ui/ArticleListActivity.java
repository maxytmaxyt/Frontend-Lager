package de.smartlager.app.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.compose.runtime.MutableState;
import androidx.compose.runtime.SnapshotStateKt;
import androidx.compose.runtime.snapshots.SnapshotStateList;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.ui.compose.ScreenBridgeKt;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.MhdEntry;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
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
            article -> { showEditArticleDialog(article); return Unit.INSTANCE; },
            (article, entry) -> { showEditStockDialog(article, entry); return Unit.INSTANCE; }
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

    private void showEditArticleDialog(Article article) {
        LinearLayout layout = createEditorLayout();
        EditText nameField = addTextField(layout, "Produktname", article.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        MaterialAutoCompleteTextView categoryField = new MaterialAutoCompleteTextView(this);
        categoryField.setHint("Kategorie");
        categoryField.setText(article.category, false);
        categoryField.setThreshold(1);
        categoryField.setOnClickListener(view -> categoryField.showDropDown());
        layout.addView(categoryField, editorFieldLayoutParams());
        EditText imageField = addTextField(layout, "Bild-URL oder lokaler Pfad", article.imageUrl, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);

        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> categories) {
                categoryField.setAdapter(new ArrayAdapter<>(ArticleListActivity.this, android.R.layout.simple_dropdown_item_1line, categories));
            }
            @Override public void onError(String message) {}
        });

        androidx.appcompat.app.AlertDialog editor = new MaterialAlertDialogBuilder(this)
            .setTitle("Artikel bearbeiten")
            .setView(wrapEditor(layout))
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Speichern", null)
            .create();
        editor.show();
        editor.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = nameField.getText().toString().trim();
            String category = categoryField.getText().toString().trim();
            String image = imageField.getText().toString().trim();
            if (name.isEmpty()) {
                nameField.setError("Name erforderlich");
                return;
            }
            InventoryRepository.updateArticle(this, article.id, name, category, image, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String response) {
                    editor.dismiss();
                    fetchArticles();
                    Toast.makeText(ArticleListActivity.this, "Artikel gespeichert", Toast.LENGTH_SHORT).show();
                }
                @Override public void onError(String message) {
                    Toast.makeText(ArticleListActivity.this, "Fehler: " + message, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void showEditStockDialog(Article article, MhdEntry entry) {
        LinearLayout layout = createEditorLayout();
        EditText variantField = addTextField(layout, "Variante / Packungsgröße", entry.variant, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText barcodeField = addTextField(layout, "Barcode", entry.barcode, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        EditText quantityField = addTextField(layout, "Menge", String.valueOf(entry.menge), InputType.TYPE_CLASS_NUMBER);
        EditText mhdField = addTextField(layout, "MHD (TT.MM.JJJJ)", entry.mhd, InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        MaterialAutoCompleteTextView locationField = new MaterialAutoCompleteTextView(this);
        locationField.setHint("Lagerort");
        locationField.setText(entry.lagerort, false);
        locationField.setThreshold(1);
        locationField.setOnClickListener(view -> locationField.showDropDown());
        layout.addView(locationField, editorFieldLayoutParams());
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> locations) {
                locationField.setAdapter(new ArrayAdapter<>(ArticleListActivity.this, android.R.layout.simple_dropdown_item_1line, locations));
            }
            @Override public void onError(String message) {}
        });

        androidx.appcompat.app.AlertDialog editor = new MaterialAlertDialogBuilder(this)
            .setTitle("Bestandseintrag bearbeiten")
            .setView(wrapEditor(layout))
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Speichern", null)
            .create();
        editor.show();
        editor.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            int quantity;
            try {
                quantity = Integer.parseInt(quantityField.getText().toString().trim());
                if (quantity < 0) throw new NumberFormatException();
            } catch (NumberFormatException exception) {
                quantityField.setError("Ganze Menge ab 0 eingeben");
                return;
            }
            String variant = variantField.getText().toString().trim();
            if (variant.isEmpty()) {
                variantField.setError("Variante erforderlich");
                return;
            }
            InventoryRepository.updateStock(this, article.id, entry.id, quantity, variant,
                barcodeField.getText().toString().trim(), mhdField.getText().toString().trim(),
                locationField.getText().toString().trim(), new InventoryRepository.ApiCallback() {
                    @Override public void onSuccess(String response) {
                        editor.dismiss();
                        fetchArticles();
                        Toast.makeText(ArticleListActivity.this, "Bestandseintrag gespeichert", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onError(String message) {
                        Toast.makeText(ArticleListActivity.this, "Fehler: " + message, Toast.LENGTH_LONG).show();
                    }
                });
        });
    }

    private LinearLayout createEditorLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, 0);
        return layout;
    }

    private ScrollView wrapEditor(LinearLayout layout) {
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(layout);
        return scrollView;
    }

    private EditText addTextField(LinearLayout layout, String hint, String value, int inputType) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(value == null ? "" : value);
        field.setInputType(inputType);
        layout.addView(field, editorFieldLayoutParams());
        return field;
    }

    private LinearLayout.LayoutParams editorFieldLayoutParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = (int) (8 * getResources().getDisplayMetrics().density);
        return params;
    }
}
