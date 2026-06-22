package com.example.lagerverwaltung.ui.models;

import java.util.List;

public class Article {
    public long id;
    public String name, category, imageUrl;
    public int menge;
    public List<MhdEntry> mhdEntries;
    public boolean expanded = false;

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
}
