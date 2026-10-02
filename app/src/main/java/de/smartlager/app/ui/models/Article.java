package de.smartlager.app.ui.models;

import java.util.List;

public class Article {
    public long id;
    public String name, category, imageUrl, barcode;
    public int menge;
    public int minStock = 1; // Mindestbestand – erscheint auf Einkaufsliste wenn menge <= minStock
    public List<MhdEntry> mhdEntries;
    public boolean expanded = false;
    public Long parentId;
    public boolean isGroup = false;
    public List<String> assignedLagerorte;

    public Article(long id, String n, String c, String img, int q) {
        this.id = id;
        this.name = n;
        this.category = c;
        this.imageUrl = img;
        this.menge = q;
    }

    public Article(String n, String c, String img, int q, List<MhdEntry> m) {
        name = n; category = c; imageUrl = img; menge = q; mhdEntries = m;
    }

    public Article(long id, String n, String c, String img, int q, Long parentId, boolean isGroup, List<String> assignedLagerorte) {
        this.id = id;
        this.name = n;
        this.category = c;
        this.imageUrl = img;
        this.menge = q;
        this.parentId = parentId;
        this.isGroup = isGroup;
        this.assignedLagerorte = assignedLagerorte;
    }
}

