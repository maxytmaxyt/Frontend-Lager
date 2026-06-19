package com.example.lagerverwaltung.ui.adapter;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
        h.itemView.setOnLongClickListener(v -> { showDeleteDialog(a); return true; });
    }

    private void showEditArticleDialog(Article a) {
        new MaterialAlertDialogBuilder(activity).setTitle(a.name)
                .setItems(new String[]{"Name ändern", "Lokales Bild löschen"}, (d, i) -> {
                    if (i == 0) showRenameDialog(a);
                    else deleteLocalImage(a);
                }).show();
    }

    private void showRenameDialog(Article a) {
        EditText et = new EditText(activity); et.setText(a.name);
        new MaterialAlertDialogBuilder(activity).setTitle("Name").setView(et)
                .setPositiveButton("Speichern", (d, w) -> BackendApi.updateArticle(a.id, et.getText().toString(), apiCb())).show();
    }

    private void deleteLocalImage(Article a) {
        if (a.imageUrl != null && a.imageUrl.startsWith("/")) {
            File f = new File(a.imageUrl);
            if (f.exists() && f.delete()) Toast.makeText(activity, "Bild gelöscht", Toast.LENGTH_SHORT).show();
        } else { Toast.makeText(activity, "Kein lokales Bild", Toast.LENGTH_SHORT).show(); }
    }

    private void showEditStockDialog(MhdEntry m) {
        EditText et = new EditText(activity); et.setText(String.valueOf(m.menge));
        new MaterialAlertDialogBuilder(activity).setTitle("Menge korrigieren").setView(et)
                .setPositiveButton("Speichern", (d, w) -> BackendApi.updateStock(m.id, Integer.parseInt(et.getText().toString()), null, null, apiCb())).show();
    }

    private void showDeleteDialog(Article a) {
        new MaterialAlertDialogBuilder(activity).setTitle("Löschen?")
                .setMessage(a.name + " wirklich löschen?").setPositiveButton("Ja", (d, w) -> BackendApi.deleteArticle(a.id, true, apiCb())).show();
    }

    private BackendApi.ApiCallback apiCb() {
        return new BackendApi.ApiCallback() {
            @Override public void onSuccess(String r) { activity.runOnUiThread(() -> Toast.makeText(activity, "Erfolg", Toast.LENGTH_SHORT).show()); }
            @Override public void onError(String m) { activity.runOnUiThread(() -> Toast.makeText(activity, m, Toast.LENGTH_SHORT).show()); }
        };
    }

    @Override public int getItemCount() { return articles.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvTotalMenge; LinearLayout llDetails;
        VH(View v) { 
            super(v); 
            tvName = v.findViewById(R.id.tvAdminArtName); 
            tvTotalMenge = v.findViewById(R.id.tvAdminTotalMenge);
            llDetails = v.findViewById(R.id.llAdminDetails); 
        }
    }
}
