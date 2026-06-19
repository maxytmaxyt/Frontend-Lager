package com.example.lagerverwaltung.ui.models;

import java.util.List;

public class Article {
    public int id;
    public String name, category, imageUrl;
    public int menge;
    public List<MhdEntry> mhdEntries;
    public boolean expanded = false;

    public Article(String n, String c, String img, int q, List<MhdEntry> m) {
        name = n; category = c; imageUrl = img; menge = q; mhdEntries = m;
    }
}
