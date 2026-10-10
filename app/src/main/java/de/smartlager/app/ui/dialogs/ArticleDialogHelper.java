package de.smartlager.app.ui.dialogs;

import android.content.Context;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import de.smartlager.app.data.repository.ArticleCreator;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.MhdEntry;

import java.util.List;

public class ArticleDialogHelper {

    public interface OnArticleChangedListener {
        void onChanged();
    }

    public static void showEditArticleDialog(Context context, Article article, OnArticleChangedListener listener) {
        LinearLayout layout = createEditorLayout(context);
        EditText nameField = addTextField(context, layout, "Produktname", article.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        MaterialAutoCompleteTextView categoryField = new MaterialAutoCompleteTextView(context);
        categoryField.setHint("Kategorie");
        categoryField.setText(article.category, false);
        categoryField.setThreshold(1);
        categoryField.setOnClickListener(view -> categoryField.showDropDown());
        layout.addView(categoryField, editorFieldLayoutParams(context));
        EditText imageField = addTextField(context, layout, "Bild-URL oder lokaler Pfad", article.imageUrl, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);

        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> categories) {
                categoryField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, categories));
            }
            @Override public void onError(String message) {}
        });

        AlertDialog editor = new MaterialAlertDialogBuilder(context)
            .setTitle("Artikel bearbeiten")
            .setView(wrapEditor(context, layout))
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Speichern", null)
            .create();
        editor.show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = nameField.getText().toString().trim();
            String category = categoryField.getText().toString().trim();
            String image = imageField.getText().toString().trim();
            if (name.isEmpty()) {
                nameField.setError("Name erforderlich");
                return;
            }
            InventoryRepository.updateArticle(context, article.id, name, category, image, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String response) {
                    editor.dismiss();
                    if (listener != null) listener.onChanged();
                    Toast.makeText(context, "Artikel gespeichert", Toast.LENGTH_SHORT).show();
                }
                @Override public void onError(String message) {
                    Toast.makeText(context, "Fehler: " + message, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    public static void showAddManualArticleDialog(Context context, OnArticleChangedListener listener) {
        LinearLayout layout = createEditorLayout(context);
        EditText nameField = addTextField(context, layout, "Produktname", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText quantityField = addTextField(context, layout, "Anzahl", "1", InputType.TYPE_CLASS_NUMBER);
        EditText variantField = addTextField(context, layout, "Variante / Notiz (optional)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        MaterialAutoCompleteTextView categoryField = new MaterialAutoCompleteTextView(context);
        categoryField.setHint("Kategorie (optional)");
        categoryField.setThreshold(1);
        categoryField.setOnClickListener(view -> categoryField.showDropDown());
        layout.addView(categoryField, editorFieldLayoutParams(context));

        MaterialAutoCompleteTextView locationField = new MaterialAutoCompleteTextView(context);
        locationField.setHint("Lagerort / Box (optional)");
        locationField.setThreshold(1);
        locationField.setOnClickListener(view -> locationField.showDropDown());
        layout.addView(locationField, editorFieldLayoutParams(context));

        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> categories) {
                categoryField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, categories));
            }
            @Override public void onError(String message) {}
        });
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> locations) {
                locationField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, locations));
            }
            @Override public void onError(String message) {}
        });

        AlertDialog editor = new MaterialAlertDialogBuilder(context)
            .setTitle("Artikel ohne Barcode hinzufügen")
            .setView(wrapEditor(context, layout))
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Hinzufügen", null)
            .create();
        editor.show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = nameField.getText().toString().trim();
            if (name.isEmpty()) {
                nameField.setError("Name erforderlich");
                return;
            }

            int quantity;
            try {
                quantity = Integer.parseInt(quantityField.getText().toString().trim());
                if (quantity < 1) throw new NumberFormatException();
            } catch (NumberFormatException exception) {
                quantityField.setError("Ganze Anzahl ab 1 eingeben");
                return;
            }

            ArticleCreator.createManual(
                context,
                name,
                variantField.getText().toString().trim(),
                categoryField.getText().toString().trim(),
                locationField.getText().toString().trim(),
                quantity,
                new ArticleCreator.ArticleCallback() {
                    @Override public void onSuccess(String message) {
                        editor.dismiss();
                        if (listener != null) listener.onChanged();
                        Toast.makeText(context, "Artikel hinzugefügt", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onError(String message) {
                        Toast.makeText(context, "Fehler beim Hinzufügen: " + message, Toast.LENGTH_LONG).show();
                    }
                }
            );
        });
    }

    public static void showEditStockDialog(Context context, Article article, MhdEntry entry, OnArticleChangedListener listener) {
        LinearLayout layout = createEditorLayout(context);
        EditText variantField = addTextField(context, layout, "Variante / Packungsgröße", entry.variant, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText barcodeField = addTextField(context, layout, "Barcode", entry.barcode, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        EditText quantityField = addTextField(context, layout, "Menge", String.valueOf(entry.menge), InputType.TYPE_CLASS_NUMBER);
        EditText mhdField = addTextField(context, layout, "MHD (TT.MM.JJJJ)", entry.mhd, InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        MaterialAutoCompleteTextView locationField = new MaterialAutoCompleteTextView(context);
        locationField.setHint("Lagerort");
        locationField.setText(entry.lagerort, false);
        locationField.setThreshold(1);
        locationField.setOnClickListener(view -> locationField.showDropDown());
        layout.addView(locationField, editorFieldLayoutParams(context));
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> locations) {
                locationField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, locations));
            }
            @Override public void onError(String message) {}
        });

        AlertDialog editor = new MaterialAlertDialogBuilder(context)
            .setTitle("Bestandseintrag bearbeiten")
            .setView(wrapEditor(context, layout))
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Speichern", null)
            .create();
        editor.show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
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
            InventoryRepository.updateStock(context, article.id, entry.id, quantity, variant,
                barcodeField.getText().toString().trim(), mhdField.getText().toString().trim(),
                locationField.getText().toString().trim(), new InventoryRepository.ApiCallback() {
                    @Override public void onSuccess(String response) {
                        editor.dismiss();
                        if (listener != null) listener.onChanged();
                        Toast.makeText(context, "Bestandseintrag gespeichert", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onError(String message) {
                        Toast.makeText(context, "Fehler: " + message, Toast.LENGTH_LONG).show();
                    }
                });
        });
    }

    private static LinearLayout createEditorLayout(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * context.getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding, padding, 0);
        return layout;
    }

    private static ScrollView wrapEditor(Context context, LinearLayout layout) {
        ScrollView scrollView = new ScrollView(context);
        scrollView.addView(layout);
        return scrollView;
    }

    private static EditText addTextField(Context context, LinearLayout layout, String hint, String value, int inputType) {
        EditText field = new EditText(context);
        field.setHint(hint);
        field.setText(value == null ? "" : value);
        field.setInputType(inputType);
        layout.addView(field, editorFieldLayoutParams(context));
        return field;
    }

    private static LinearLayout.LayoutParams editorFieldLayoutParams(Context context) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = (int) (8 * context.getResources().getDisplayMetrics().density);
        return params;
    }
}
