package de.smartlager.app.ui.dialogs;

import android.content.Context;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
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
        TextInputLayout tilName = addOutlinedTextField(context, layout, "Produktname", article.name,
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputLayout tilCat = addOutlinedAutoCompleteField(context, layout, "Kategorie", article.category);
        TextInputLayout tilImage = addOutlinedTextField(context, layout, "Bild-URL oder lokaler Pfad (optional)", article.imageUrl,
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        TextInputLayout tilMinStock = addOutlinedTextField(context, layout, "Mindestbestand (Einkaufsliste ab ≤ x)",
            String.valueOf(article.minStock), InputType.TYPE_CLASS_NUMBER);

        MaterialAutoCompleteTextView categoryField = (MaterialAutoCompleteTextView) tilCat.getEditText();
        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> categories) {
                if (categoryField != null) {
                    categoryField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, categories));
                }
            }
            @Override public void onError(String message) {}
        });

        AlertDialog editor = new MaterialAlertDialogBuilder(context)
            .setTitle("Artikel bearbeiten")
            .setView(wrapEditor(context, layout))
            .setNeutralButton("Löschen", null)
            .setNegativeButton("Abbrechen", null)
            .setPositiveButton("Speichern", null)
            .create();
        editor.show();

        editor.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view ->
            new MaterialAlertDialogBuilder(context)
                .setTitle("Artikel löschen?")
                .setMessage("\"" + article.name + "\" wirklich dauerhaft aus dem Lager entfernen?")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Löschen", (d, w) ->
                    InventoryRepository.deleteArticle(context, article.id, true, new InventoryRepository.ApiCallback() {
                        @Override public void onSuccess(String response) {
                            editor.dismiss();
                            if (listener != null) listener.onChanged();
                            Toast.makeText(context, "Artikel gelöscht", Toast.LENGTH_SHORT).show();
                        }
                        @Override public void onError(String message) {
                            Toast.makeText(context, "Fehler: " + message, Toast.LENGTH_LONG).show();
                        }
                    })
                ).show()
        );

        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = getText(tilName);
            String category = getText(tilCat);
            String image = getText(tilImage);
            if (name.isEmpty()) {
                tilName.setError("Name erforderlich");
                return;
            }
            tilName.setError(null);

            int minStock = article.minStock;
            String minRaw = getText(tilMinStock);
            if (!minRaw.isEmpty()) {
                try {
                    minStock = Math.max(0, Integer.parseInt(minRaw));
                } catch (NumberFormatException e) {
                    tilMinStock.setError("Ganze Zahl ab 0 eingeben");
                    return;
                }
            }

            InventoryRepository.updateArticle(context, article.id, name, category, image, minStock, new InventoryRepository.ApiCallback() {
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
        TextInputLayout tilName = addOutlinedTextField(context, layout, "Produktname", "",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputLayout tilQty = addOutlinedTextField(context, layout, "Anzahl", "1", InputType.TYPE_CLASS_NUMBER);
        TextInputLayout tilVariant = addOutlinedTextField(context, layout, "Variante / Notiz (optional)", "",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputLayout tilCat = addOutlinedAutoCompleteField(context, layout, "Kategorie (optional)", "");
        TextInputLayout tilLoc = addOutlinedAutoCompleteField(context, layout, "Lagerort / Box (optional)", "");

        MaterialAutoCompleteTextView categoryField = (MaterialAutoCompleteTextView) tilCat.getEditText();
        MaterialAutoCompleteTextView locationField = (MaterialAutoCompleteTextView) tilLoc.getEditText();

        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> categories) {
                if (categoryField != null) {
                    categoryField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, categories));
                }
            }
            @Override public void onError(String message) {}
        });
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> locations) {
                if (locationField != null) {
                    locationField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, locations));
                }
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
            String name = getText(tilName);
            if (name.isEmpty()) {
                tilName.setError("Name erforderlich");
                return;
            }
            tilName.setError(null);

            int quantity;
            try {
                quantity = Integer.parseInt(getText(tilQty));
                if (quantity < 1) throw new NumberFormatException();
            } catch (NumberFormatException exception) {
                tilQty.setError("Ganze Anzahl ab 1 eingeben");
                return;
            }
            tilQty.setError(null);

            ArticleCreator.createManual(
                context,
                name,
                getText(tilVariant),
                getText(tilCat),
                getText(tilLoc),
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
        TextInputLayout tilVariant = addOutlinedTextField(context, layout, "Variante / Packungsgröße", entry.variant,
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputLayout tilBarcode = addOutlinedTextField(context, layout, "Barcode (optional)", entry.barcode,
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        TextInputLayout tilQty = addOutlinedTextField(context, layout, "Menge (0 = Eintrag entfernen)",
            String.valueOf(entry.menge), InputType.TYPE_CLASS_NUMBER);
        TextInputLayout tilMhd = addOutlinedTextField(context, layout, "MHD (TT.MM.JJJJ)", entry.mhd,
            InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE);
        TextInputLayout tilLoc = addOutlinedAutoCompleteField(context, layout, "Lagerort (optional)", entry.lagerort);

        MaterialAutoCompleteTextView locationField = (MaterialAutoCompleteTextView) tilLoc.getEditText();
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> locations) {
                if (locationField != null) {
                    locationField.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, locations));
                }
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
                quantity = Integer.parseInt(getText(tilQty));
                if (quantity < 0) throw new NumberFormatException();
            } catch (NumberFormatException exception) {
                tilQty.setError("Ganze Menge ab 0 eingeben");
                return;
            }
            tilQty.setError(null);

            String variant = getText(tilVariant);
            if (variant.isEmpty()) {
                tilVariant.setError("Variante erforderlich");
                return;
            }
            tilVariant.setError(null);

            InventoryRepository.updateStock(
                context,
                article.id,
                entry.id,
                quantity,
                variant,
                getText(tilBarcode),
                getText(tilMhd),
                getText(tilLoc),
                new InventoryRepository.ApiCallback() {
                    @Override public void onSuccess(String response) {
                        editor.dismiss();
                        if (listener != null) listener.onChanged();
                        Toast.makeText(context, "Bestandseintrag gespeichert", Toast.LENGTH_SHORT).show();
                    }
                    @Override public void onError(String message) {
                        Toast.makeText(context, "Fehler: " + message, Toast.LENGTH_LONG).show();
                    }
                }
            );
        });
    }

    private static LinearLayout createEditorLayout(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * context.getResources().getDisplayMetrics().density);
        layout.setPadding(padding, padding / 2, padding, 0);
        return layout;
    }

    private static ScrollView wrapEditor(Context context, LinearLayout layout) {
        ScrollView scrollView = new ScrollView(context);
        scrollView.addView(layout);
        return scrollView;
    }

    private static TextInputLayout addOutlinedTextField(Context context, LinearLayout layout, String hint, String value, int inputType) {
        TextInputLayout til = new TextInputLayout(context, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        til.setHint(hint);
        TextInputEditText field = new TextInputEditText(til.getContext());
        field.setText(value == null ? "" : value);
        field.setInputType(inputType);
        til.addView(field);
        layout.addView(til, editorFieldLayoutParams(context));
        return til;
    }

    private static TextInputLayout addOutlinedAutoCompleteField(Context context, LinearLayout layout, String hint, String value) {
        TextInputLayout til = new TextInputLayout(context, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox_ExposedDropdownMenu);
        til.setHint(hint);
        MaterialAutoCompleteTextView field = new MaterialAutoCompleteTextView(til.getContext());
        field.setText(value == null ? "" : value, false);
        field.setThreshold(1);
        field.setOnClickListener(v -> field.showDropDown());
        til.addView(field);
        layout.addView(til, editorFieldLayoutParams(context));
        return til;
    }

    private static String getText(TextInputLayout til) {
        return til.getEditText() != null && til.getEditText().getText() != null
            ? til.getEditText().getText().toString().trim()
            : "";
    }

    private static LinearLayout.LayoutParams editorFieldLayoutParams(Context context) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = (int) (10 * context.getResources().getDisplayMetrics().density);
        return params;
    }
}
