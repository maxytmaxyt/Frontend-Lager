package de.smartlager.app.ui.adapter;

import android.app.Activity;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import de.smartlager.app.R;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.MhdEntry;
import de.smartlager.app.utils.ProductCategory;

import java.io.File;
import java.util.List;

public class AdminArticleAdapter extends RecyclerView.Adapter<AdminArticleAdapter.VH> {
    private final List<Article> articles;
    private final Activity activity;
    private final Runnable onDataChanged;

    public AdminArticleAdapter(List<Article> list, Activity act) {
        this(list, act, null);
    }

    public AdminArticleAdapter(List<Article> list, Activity act, Runnable onDataChanged) {
        this.articles = list;
        this.activity = act;
        this.onDataChanged = onDataChanged;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_admin_article, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Article a = articles.get(pos);
        h.tvName.setText(a.name != null && !a.name.isEmpty() ? a.name : "Unbenannter Artikel");
        h.tvTotalMenge.setText(a.menge + "x");

        if (h.tvSku != null) {
            String bc = (a.barcode != null && !a.barcode.trim().isEmpty()) ? a.barcode.trim() : "Ohne Barcode";
            h.tvSku.setText("Barcode: " + bc + " · Min: " + a.minStock);
        }
        if (h.tvCategory != null) {
            h.tvCategory.setText(ProductCategory.display(a.category));
        }

        if (a.imageUrl != null && !a.imageUrl.isEmpty()) {
            Object model = a.imageUrl.startsWith("/") ? new File(a.imageUrl) : a.imageUrl;
            Glide.with(h.itemView)
                .load(model)
                .placeholder(R.drawable.ic_inventory)
                .error(R.drawable.ic_inventory)
                .centerCrop()
                .into(h.ivImage);
        } else {
            Glide.with(h.itemView).clear(h.ivImage);
            h.ivImage.setImageResource(R.drawable.ic_inventory);
        }

        h.llDetails.removeAllViews();
        if (a.mhdEntries != null) {
            for (MhdEntry m : a.mhdEntries) {
                TextView tv = new TextView(activity);
                StringBuilder sb = new StringBuilder("• ")
                    .append(m.variant != null && !m.variant.isEmpty() ? m.variant : "Standard")
                    .append(": ")
                    .append(m.menge)
                    .append("x");
                if (m.mhd != null && !m.mhd.trim().isEmpty()) {
                    sb.append(" · MHD ").append(m.mhd);
                }
                if (m.lagerort != null && !m.lagerort.trim().isEmpty()) {
                    sb.append(" (").append(m.lagerort).append(")");
                }
                tv.setText(sb.toString());
                tv.setTextSize(12);
                tv.setTextColor(ContextCompat.getColor(activity, R.color.text_secondary));
                tv.setPadding(0, 6, 0, 6);
                tv.setOnClickListener(v -> showEditStockDialog(a, m));
                h.llDetails.addView(tv);
            }
        }

        h.itemView.setOnClickListener(v -> showEditArticleDialog(a));
        h.btnDelete.setOnClickListener(v -> showDeleteDialog(a));
        h.itemView.setOnLongClickListener(v -> {
            showDeleteDialog(a);
            return true;
        });
    }

    private void showEditArticleDialog(Article a) {
        int p = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(p, p / 2, p, 0);

        TextInputLayout tilName = createField("Name", a.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        TextInputLayout tilCat = createAutoField("Warengruppe / Kategorie", a.category);
        TextInputLayout tilImg = createField("Bild URL / Pfad (optional)", a.imageUrl, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        TextInputLayout tilMin = createField("Mindestbestand (Einkaufsliste ab ≤ x)", String.valueOf(a.minStock), InputType.TYPE_CLASS_NUMBER);

        layout.addView(tilName, fieldParams());
        layout.addView(tilCat, fieldParams());
        layout.addView(tilImg, fieldParams());
        layout.addView(tilMin, fieldParams());

        MaterialAutoCompleteTextView etCat = (MaterialAutoCompleteTextView) tilCat.getEditText();
        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> cats) {
                if (etCat != null) {
                    etCat.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, cats));
                }
            }
            @Override public void onError(String m) {}
        });

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(layout);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
            .setTitle("Artikel bearbeiten")
            .setView(scroll)
            .setPositiveButton("Speichern", null)
            .setNeutralButton("Bild löschen", (d, w) -> deleteLocalImage(a))
            .setNegativeButton("Abbrechen", null)
            .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String newName = getText(tilName);
            if (newName.isEmpty()) {
                tilName.setError("Name erforderlich");
                return;
            }
            tilName.setError(null);
            String newCat = getText(tilCat);
            String newImg = getText(tilImg);
            int minStock = a.minStock;
            try {
                minStock = Math.max(0, Integer.parseInt(getText(tilMin)));
            } catch (NumberFormatException e) {
                tilMin.setError("Gültige Zahl eingeben");
                return;
            }
            final int finalMinStock = minStock;
            InventoryRepository.updateArticle(activity, a.id, newName, newCat, newImg, finalMinStock, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) {
                    activity.runOnUiThread(() -> {
                        dialog.dismiss();
                        a.name = newName;
                        a.category = newCat;
                        a.imageUrl = newImg;
                        a.minStock = finalMinStock;
                        int idx = articles.indexOf(a);
                        if (idx != -1) notifyItemChanged(idx);
                        if (onDataChanged != null) onDataChanged.run();
                        Toast.makeText(activity, "Aktualisiert", Toast.LENGTH_SHORT).show();
                    });
                }

                @Override public void onError(String m) {
                    activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_LONG).show());
                }
            });
        });
    }

    private void deleteLocalImage(Article a) {
        if (a.imageUrl != null && a.imageUrl.startsWith("/")) {
            File f = new File(a.imageUrl);
            if (f.exists()) f.delete();
            String old = a.imageUrl;
            a.imageUrl = "";
            int idx = articles.indexOf(a);
            if (idx != -1) notifyItemChanged(idx);
            InventoryRepository.updateArticle(activity, a.id, a.name, a.category, "", a.minStock, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) {
                    activity.runOnUiThread(() -> Toast.makeText(activity, "Bild gelöscht", Toast.LENGTH_SHORT).show());
                }
                @Override public void onError(String m) {
                    a.imageUrl = old;
                    activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_SHORT).show());
                }
            });
        } else {
            Toast.makeText(activity, "Kein lokales Bild", Toast.LENGTH_SHORT).show();
        }
    }

    private void showEditStockDialog(Article a, MhdEntry m) {
        int p = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(p, p / 2, p, 0);

        TextInputLayout tilMenge = createField("Menge (0 = entfernen)", String.valueOf(m.menge), InputType.TYPE_CLASS_NUMBER);
        TextInputLayout tilMhd = createField("MHD (TT.MM.JJJJ)", m.mhd, InputType.TYPE_CLASS_DATETIME);
        TextInputLayout tilOrt = createAutoField("Lagerort", m.lagerort);

        layout.addView(tilMenge, fieldParams());
        layout.addView(tilMhd, fieldParams());
        layout.addView(tilOrt, fieldParams());

        MaterialAutoCompleteTextView etOrt = (MaterialAutoCompleteTextView) tilOrt.getEditText();
        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> l) {
                if (etOrt != null) {
                    etOrt.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, l));
                }
            }
            @Override public void onError(String msg) {}
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
            .setTitle("Bestand bearbeiten (" + m.variant + ")")
            .setView(layout)
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int menge;
            try {
                menge = Integer.parseInt(getText(tilMenge));
                if (menge < 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                tilMenge.setError("Ungültige Menge");
                return;
            }
            String mhdStr = getText(tilMhd);
            String ort = getText(tilOrt);
            InventoryRepository.updateStock(activity, a.id, m.id, menge, m.variant, m.barcode, mhdStr, ort, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) {
                    activity.runOnUiThread(() -> {
                        dialog.dismiss();
                        if (onDataChanged != null) onDataChanged.run();
                        Toast.makeText(activity, "Aktualisiert", Toast.LENGTH_SHORT).show();
                    });
                }

                @Override public void onError(String msg) {
                    activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + msg, Toast.LENGTH_LONG).show());
                }
            });
        });
    }

    private void showDeleteDialog(Article a) {
        new MaterialAlertDialogBuilder(activity)
            .setTitle("Artikel löschen?")
            .setMessage("\"" + a.name + "\" wirklich dauerhaft löschen?")
            .setPositiveButton("Löschen", (d, w) -> InventoryRepository.deleteArticle(activity, a.id, true, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) {
                    activity.runOnUiThread(() -> {
                        int pos = articles.indexOf(a);
                        if (pos != -1) {
                            articles.remove(pos);
                            notifyItemRemoved(pos);
                        }
                        if (onDataChanged != null) onDataChanged.run();
                        Toast.makeText(activity, "Gelöscht", Toast.LENGTH_SHORT).show();
                    });
                }

                @Override public void onError(String m) {
                    activity.runOnUiThread(() -> Toast.makeText(activity, m, Toast.LENGTH_LONG).show());
                }
            }))
            .setNegativeButton("Abbrechen", null)
            .show();
    }

    @Override
    public int getItemCount() {
        return articles.size();
    }

    private TextInputLayout createField(String hint, String value, int inputType) {
        TextInputLayout til = new TextInputLayout(activity, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        til.setHint(hint);
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setText(value == null ? "" : value);
        et.setInputType(inputType);
        til.addView(et);
        return til;
    }

    private TextInputLayout createAutoField(String hint, String value) {
        TextInputLayout til = new TextInputLayout(activity, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox_ExposedDropdownMenu);
        til.setHint(hint);
        MaterialAutoCompleteTextView et = new MaterialAutoCompleteTextView(til.getContext());
        et.setText(value == null ? "" : value, false);
        et.setThreshold(1);
        et.setOnClickListener(v -> et.showDropDown());
        et.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) et.showDropDown(); });
        til.addView(et);
        return til;
    }

    private String getText(TextInputLayout til) {
        return til.getEditText() != null && til.getEditText().getText() != null
            ? til.getEditText().getText().toString().trim()
            : "";
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = (int) (10 * activity.getResources().getDisplayMetrics().density);
        return params;
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvTotalMenge, tvSku, tvCategory;
        LinearLayout llDetails;
        ImageView ivImage;
        View btnDelete;

        VH(View v) {
            super(v);
            tvName = v.findViewById(R.id.tvAdminArtName);
            tvTotalMenge = v.findViewById(R.id.tvAdminTotalMenge);
            tvSku = v.findViewById(R.id.tvAdminSku);
            tvCategory = v.findViewById(R.id.tvAdminCategory);
            llDetails = v.findViewById(R.id.llAdminDetails);
            ivImage = v.findViewById(R.id.ivAdminArtImage);
            btnDelete = v.findViewById(R.id.btnAdminDeleteArticle);
        }
    }
}
