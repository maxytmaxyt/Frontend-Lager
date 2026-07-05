package com.example.lagerverwaltung.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.ui.models.MhdEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ArticleAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final List<ListItem> items = new ArrayList<>();
    private final Set<String> collapsedCategories;
    private final Runnable onUpdate;

    public ArticleAdapter(Set<String> collapsed, Runnable onUpdate) {
        this.collapsedCategories = collapsed;
        this.onUpdate = onUpdate;
    }

    public void updateData(List<ListItem> newItems) {
        items.clear(); items.addAll(newItems); notifyDataSetChanged();
    }

    @Override public int getItemViewType(int pos) { return items.get(pos).type; }

    @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int type) {
        if (type == ListItem.TYPE_CATEGORY) return new CatVH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_category_header, p, false));
        return new ArtVH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_article, p, false));
    }

    @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int pos) {
        ListItem item = items.get(pos);
        if (item.type == ListItem.TYPE_CATEGORY) bindCategory((CatVH) holder, item);
        else bindArticle((ArtVH) holder, item, pos);
    }

    private void bindCategory(CatVH h, ListItem item) {
        h.tvName.setText(item.categoryName);
        h.ivChevron.setRotation(item.isCollapsed ? 0 : 180);
        h.itemView.setOnClickListener(v -> {
            if (item.isCollapsed) collapsedCategories.remove(item.categoryName);
            else collapsedCategories.add(item.categoryName);
            onUpdate.run();
        });
    }

    private void bindArticle(ArtVH h, ListItem item, int pos) {
        Article a = item.article;
        h.tvName.setText(a.name);
        h.tvQuantity.setText(String.valueOf(a.menge));
        
        h.ivImage.setColorFilter(null); // Reset tint if it was set by placeholder
        if (a.imageUrl != null && !a.imageUrl.isEmpty()) {
            Object model;
            if (a.imageUrl.startsWith("/")) {
                java.io.File f = new java.io.File(a.imageUrl);
                if (f.exists()) {
                    model = f;
                } else {
                    // Try as relative URL if it doesn't exist as local file
                    model = com.example.lagerverwaltung.config.LagerConfig.BASE_URL.replaceAll("/$", "") + a.imageUrl;
                }
            } else {
                model = a.imageUrl;
            }

            Glide.with(h.itemView)
                .load(model)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_report_image)
                .centerCrop()
                .into(h.ivImage);
        } else {
            h.ivImage.setImageResource(android.R.drawable.ic_menu_gallery);
        }

        if (a.mhdEntries != null && !a.mhdEntries.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (MhdEntry me : a.mhdEntries) sb.append("• ").append(me.variant).append(": ").append(me.menge).append("x (").append(me.mhd).append(")\n");
            h.tvStatus.setText("MHD: " + a.mhdEntries.get(0).mhd);
            h.tvMhdDetails.setText(sb.toString().trim());
        } else {
            h.tvStatus.setText("Kein MHD");
            h.tvMhdDetails.setText("-");
        }
        h.llMhd.setVisibility(a.expanded ? View.VISIBLE : View.GONE);
        h.itemView.setOnClickListener(v -> { a.expanded = !a.expanded; notifyItemChanged(pos); });
    }

    @Override public int getItemCount() { return items.size(); }

    static class CatVH extends RecyclerView.ViewHolder {
        TextView tvName; ImageView ivChevron;
        CatVH(View v) { super(v); tvName = v.findViewById(R.id.tvCategoryName); ivChevron = v.findViewById(R.id.ivCategoryChevron); }
    }

    static class ArtVH extends RecyclerView.ViewHolder {
        TextView tvName, tvQuantity, tvStatus, tvMhdDetails; LinearLayout llMhd; ImageView ivImage;
        ArtVH(View v) { super(v);
            tvName = v.findViewById(R.id.tvArticleName); tvQuantity = v.findViewById(R.id.tvArticleQuantity);
            tvStatus = v.findViewById(R.id.tvLastAdded); tvMhdDetails = v.findViewById(R.id.tvMhdDetails);
            llMhd = v.findViewById(R.id.llMhdContainer); ivImage = v.findViewById(R.id.ivArticleImage);
        }
    }
}
