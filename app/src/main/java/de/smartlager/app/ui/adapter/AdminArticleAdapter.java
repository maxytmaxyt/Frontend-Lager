package de.smartlager.app.ui.adapter;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import de.smartlager.app.R;
import de.smartlager.app.data.repository.LagerRepository;
import de.smartlager.app.data.repository.InventoryRepository;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.MhdEntry;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.File;
import java.util.List;

public class AdminArticleAdapter extends RecyclerView.Adapter<AdminArticleAdapter.VH> {
    private final List<Article> articles;
    private final Activity activity;

    public AdminArticleAdapter(List<Article> list, Activity act) { articles = list; activity = act; }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_admin_article, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Article a = articles.get(pos);
        h.tvName.setText(a.name);
        h.tvTotalMenge.setText(String.valueOf(a.menge));

        if (a.imageUrl != null && !a.imageUrl.isEmpty()) {
            Object model = a.imageUrl.startsWith("/") ? new File(a.imageUrl) : a.imageUrl;
            com.bumptech.glide.Glide.with(h.itemView)
                .load(model)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_report_image)
                .centerCrop()
                .into(h.ivImage);
        } else {
            h.ivImage.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        h.llDetails.removeAllViews();
        if (a.mhdEntries != null) {
            for (MhdEntry m : a.mhdEntries) {
                TextView tv = new TextView(activity);
                tv.setText("• " + m.variant + ": " + m.menge + " (MHD: " + m.mhd + ")");
                tv.setTextSize(13);
                tv.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.text_secondary));
                tv.setPadding(0, 4, 0, 4);
                tv.setOnClickListener(v -> showEditStockDialog(m));
                h.llDetails.addView(tv);
            }
        }

        h.itemView.setOnClickListener(v -> showEditArticleDialog(a));
        h.btnDelete.setOnClickListener(v -> showDeleteDialog(a));
        h.itemView.setOnLongClickListener(v -> { showDeleteDialog(a); return true; });
    }

    private void showEditArticleDialog(Article a) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(16 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        EditText etName = new EditText(activity); etName.setHint("Name"); etName.setText(a.name); layout.addView(etName);
        com.google.android.material.textfield.MaterialAutoCompleteTextView etCat =
            new com.google.android.material.textfield.MaterialAutoCompleteTextView(activity);
        etCat.setHint("Warengruppe"); etCat.setText(a.category); etCat.setThreshold(1);
        etCat.setOnClickListener(v -> etCat.showDropDown());
        etCat.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etCat.showDropDown(); });
        layout.addView(etCat);
        EditText etImg = new EditText(activity); etImg.setHint("Bild URL / Pfad"); etImg.setText(a.imageUrl); layout.addView(etImg);
        EditText etMin = new EditText(activity);
        etMin.setHint("Mindestbestand (Einkaufsliste ab ≤ x)");
        etMin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMin.setText(String.valueOf(a.minStock));
        layout.addView(etMin);

        LagerRepository.fetchCategories(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> cats) {
                etCat.setAdapter(new android.widget.ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, cats));
            }
            @Override public void onError(String m) {}
        });

        new MaterialAlertDialogBuilder(activity).setTitle("Artikel bearbeiten").setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                String newName = etName.getText().toString().trim();
                String newCat  = etCat.getText().toString().trim();
                String newImg  = etImg.getText().toString().trim();
                try { a.minStock = Math.max(0, Integer.parseInt(etMin.getText().toString().trim())); } catch (NumberFormatException ignored) {}
                InventoryRepository.updateArticle(activity, a.id, newName, newCat, newImg, new InventoryRepository.ApiCallback() {
                    @Override public void onSuccess(String r) {
                        activity.runOnUiThread(() -> {
                            a.name = newName; a.category = newCat; a.imageUrl = newImg;
                            int idx = articles.indexOf(a);
                            if (idx != -1) notifyItemChanged(idx);
                            Toast.makeText(activity, "Aktualisiert", Toast.LENGTH_SHORT).show();
                        });
                    }
                    @Override public void onError(String m) {
                        activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_LONG).show());
                    }
                });
            })
            .setNeutralButton("Bild löschen", (d, w) -> deleteLocalImage(a))
            .setNegativeButton("Abbrechen", null).show();
    }

    private void deleteLocalImage(Article a) {
        if (a.imageUrl != null && a.imageUrl.startsWith("/")) {
            File f = new File(a.imageUrl);
            if (f.exists()) f.delete();
            String old = a.imageUrl; a.imageUrl = "";
            int idx = articles.indexOf(a);
            if (idx != -1) notifyItemChanged(idx);
            InventoryRepository.updateArticle(activity, a.id, a.name, a.category, "", new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) { activity.runOnUiThread(() -> Toast.makeText(activity, "Bild gelöscht", Toast.LENGTH_SHORT).show()); }
                @Override public void onError(String m)  { a.imageUrl = old; activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + m, Toast.LENGTH_SHORT).show()); }
            });
        } else Toast.makeText(activity, "Kein lokales Bild", Toast.LENGTH_SHORT).show();
    }

    private void showEditStockDialog(MhdEntry m) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(16 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        EditText etMenge = new EditText(activity);
        etMenge.setHint("Menge"); etMenge.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMenge.setText(String.valueOf(m.menge)); layout.addView(etMenge);

        EditText etMhd = new EditText(activity);
        etMhd.setHint("MHD (YYYY-MM-DD)"); etMhd.setText(m.mhd); layout.addView(etMhd);

        com.google.android.material.textfield.MaterialAutoCompleteTextView etOrt =
            new com.google.android.material.textfield.MaterialAutoCompleteTextView(activity);
        etOrt.setHint("Lagerort"); if (m.lagerort != null) etOrt.setText(m.lagerort); etOrt.setThreshold(1);
        etOrt.setOnClickListener(v -> etOrt.showDropDown());
        etOrt.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etOrt.showDropDown(); });
        layout.addView(etOrt);

        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> l) {
                etOrt.setAdapter(new android.widget.ArrayAdapter<>(activity, android.R.layout.simple_dropdown_item_1line, l));
            }
            @Override public void onError(String msg) {}
        });

        new MaterialAlertDialogBuilder(activity).setTitle("Bestand bearbeiten (" + m.variant + ")").setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                try {
                    int menge = Integer.parseInt(etMenge.getText().toString());
                    String mhdStr = etMhd.getText().toString().trim();
                    String mhd = mhdStr.isEmpty() ? null : mhdStr;
                    String ort = etOrt.getText().toString().trim();
                    InventoryRepository.updateStock(activity, m.id, menge, mhd, ort, new InventoryRepository.ApiCallback() {
                        @Override public void onSuccess(String r) {
                            activity.runOnUiThread(() -> { m.menge = menge; m.mhd = mhd; m.lagerort = ort; notifyDataSetChanged(); Toast.makeText(activity, "Aktualisiert", Toast.LENGTH_SHORT).show(); });
                        }
                        @Override public void onError(String msg) {
                            activity.runOnUiThread(() -> Toast.makeText(activity, "Fehler: " + msg, Toast.LENGTH_LONG).show());
                        }
                    });
                } catch (NumberFormatException e) { Toast.makeText(activity, "Ungültige Menge", Toast.LENGTH_SHORT).show(); }
            })
            .setNegativeButton("Abbrechen", null).show();
    }

    private void showDeleteDialog(Article a) {
        new MaterialAlertDialogBuilder(activity).setTitle("Löschen?").setMessage(a.name + " wirklich löschen?")
            .setPositiveButton("Ja", (d, w) -> InventoryRepository.deleteArticle(activity, a.id, true, new InventoryRepository.ApiCallback() {
                @Override public void onSuccess(String r) {
                    activity.runOnUiThread(() -> { int pos = articles.indexOf(a); if (pos != -1) { articles.remove(pos); notifyItemRemoved(pos); } Toast.makeText(activity, "Gelöscht", Toast.LENGTH_SHORT).show(); });
                }
                @Override public void onError(String m) { activity.runOnUiThread(() -> Toast.makeText(activity, m, Toast.LENGTH_LONG).show()); }
            })).setNegativeButton("Abbrechen", null).show();
    }

    @Override public int getItemCount() { return articles.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvTotalMenge; LinearLayout llDetails; ImageView ivImage; View btnDelete;
        VH(View v) {
            super(v);
            tvName = v.findViewById(R.id.tvAdminArtName);
            tvTotalMenge = v.findViewById(R.id.tvAdminTotalMenge);
            llDetails = v.findViewById(R.id.llAdminDetails);
            ivImage = v.findViewById(R.id.ivAdminArtImage);
            btnDelete = v.findViewById(R.id.btnAdminDeleteArticle);
        }
    }
}
