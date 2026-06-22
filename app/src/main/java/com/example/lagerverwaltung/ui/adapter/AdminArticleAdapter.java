package com.example.lagerverwaltung.ui.adapter;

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
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.network.BackendApi;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.ui.models.MhdEntry;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.File;
import java.util.List;

public class AdminArticleAdapter extends RecyclerView.Adapter<AdminArticleAdapter.VH> {
    private final List<Article> articles;
    private final Activity activity;

    public AdminArticleAdapter(List<Article> list, Activity act) { this.articles = list; this.activity = act; }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_admin_article, p, false));
    }

    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        Article a = articles.get(pos);
        h.tvName.setText(a.name);
        h.tvTotalMenge.setText(String.valueOf(a.menge));

        if (a.imageUrl != null && !a.imageUrl.isEmpty()) {
            Object model = a.imageUrl.startsWith("/") ? new java.io.File(a.imageUrl) : a.imageUrl;
            com.bumptech.glide.Glide.with(h.itemView)
                .load(model)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .centerCrop()
                .into(h.ivImage);
        } else {
            h.ivImage.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        h.llDetails.removeAllViews();
        for (MhdEntry m : a.mhdEntries) {
            TextView tv = new TextView(activity);
            tv.setText("• " + m.variant + ": " + m.menge + " (MHD: " + m.mhd + ")");
            tv.setTextSize(13);
            tv.setTextColor(androidx.core.content.ContextCompat.getColor(activity, R.color.text_secondary));
            tv.setPadding(0, 4, 0, 4);
            tv.setOnClickListener(v -> showEditStockDialog(m));
            h.llDetails.addView(tv);
        }
        h.itemView.setOnClickListener(v -> showEditArticleDialog(a));
        h.btnDelete.setOnClickListener(v -> showDeleteDialog(a));
        h.itemView.setOnLongClickListener(v -> { showDeleteDialog(a); return true; });
    }

    private void showEditArticleDialog(Article a) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        EditText etName = new EditText(activity);
        etName.setHint("Name");
        etName.setText(a.name);
        layout.addView(etName);

        EditText etCategory = new EditText(activity);
        etCategory.setHint("Kategorie");
        etCategory.setText(a.category);
        layout.addView(etCategory);

        EditText etImageUrl = new EditText(activity);
        etImageUrl.setHint("Bild URL / Pfad");
        etImageUrl.setText(a.imageUrl);
        layout.addView(etImageUrl);

        EditText etMenge = new EditText(activity);
        etMenge.setHint("Gesamtmenge (Wird autom. berechnet)");
        etMenge.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMenge.setText(String.valueOf(a.menge));
        layout.addView(etMenge);

        new MaterialAlertDialogBuilder(activity).setTitle("Artikel bearbeiten")
                .setView(layout)
                .setPositiveButton("Speichern", (d, w) -> {
                    try {
                        int menge = Integer.parseInt(etMenge.getText().toString());
                        BackendApi.updateArticleFull(activity, a.id,
                                etName.getText().toString(),
                                etCategory.getText().toString(),
                                etImageUrl.getText().toString(),
                                menge,
                                apiCb());
                    } catch (NumberFormatException e) {
                        BackendApi.updateArticle(activity, a.id,
                                etName.getText().toString(),
                                etCategory.getText().toString(),
                                etImageUrl.getText().toString(),
                                apiCb());
                    }
                })
                .setNeutralButton("Bild löschen", (d, w) -> deleteLocalImage(a))
                .setNegativeButton("Abbrechen", null).show();
    }

    private void deleteLocalImage(Article a) {
        if (a.imageUrl != null && a.imageUrl.startsWith("/")) {
            File f = new File(a.imageUrl);
            if (f.exists() && f.delete()) Toast.makeText(activity, "Bild gelöscht", Toast.LENGTH_SHORT).show();
        } else { Toast.makeText(activity, "Kein lokales Bild", Toast.LENGTH_SHORT).show(); }
    }

    private void showEditStockDialog(MhdEntry m) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (16 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(p, p, p, 0);

        EditText etMenge = new EditText(activity);
        etMenge.setHint("Menge");
        etMenge.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMenge.setText(String.valueOf(m.menge));
        layout.addView(etMenge);

        EditText etMhd = new EditText(activity);
        etMhd.setHint("MHD (YYYY-MM-DD)");
        etMhd.setText(m.mhd);
        layout.addView(etMhd);

        EditText etLagerort = new EditText(activity);
        etLagerort.setHint("Lagerort");
        if (m.lagerort != null) etLagerort.setText(m.lagerort);
        layout.addView(etLagerort);

        new MaterialAlertDialogBuilder(activity).setTitle("Bestand bearbeiten (" + m.variant + ")")
                .setView(layout)
                .setPositiveButton("Speichern", (d, w) -> {
                    try {
                        int menge = Integer.parseInt(etMenge.getText().toString());
                        String mhd = etMhd.getText().toString();
                        if (mhd.isEmpty()) mhd = null;
                        String ort = etLagerort.getText().toString();
                        BackendApi.updateStock(activity, m.id, menge, mhd, ort, apiCb());
                    } catch (NumberFormatException e) {
                        Toast.makeText(activity, "Ungültige Menge", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Abbrechen", null).show();
    }

    private void showDeleteDialog(Article a) {
        new MaterialAlertDialogBuilder(activity).setTitle("Löschen?")
                .setMessage(a.name + " wirklich löschen?")
                .setPositiveButton("Ja", (d, w) -> BackendApi.deleteArticle(activity, a.id, true, new BackendApi.ApiCallback() {
                    @Override
                    public void onSuccess(String r) {
                        activity.runOnUiThread(() -> {
                            int pos = articles.indexOf(a);
                            if (pos != -1) {
                                articles.remove(pos);
                                notifyItemRemoved(pos);
                            }
                            Toast.makeText(activity, "Artikel gelöscht", Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onError(String m) {
                        activity.runOnUiThread(() -> Toast.makeText(activity, m, Toast.LENGTH_LONG).show());
                    }
                })).show();
    }

    private BackendApi.ApiCallback apiCb() {
        return new BackendApi.ApiCallback() {
            @Override public void onSuccess(String r) { activity.runOnUiThread(() -> Toast.makeText(activity, "Erfolg", Toast.LENGTH_SHORT).show()); }
            @Override public void onError(String m) { activity.runOnUiThread(() -> Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()); }
        };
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
