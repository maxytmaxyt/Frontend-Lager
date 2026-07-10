package com.example.lagerverwaltung.data.entity;

public class Artikel {
    public long id;
    public String name;
    public int menge;
    public String kategorie;
    public String imageUrl;
    public Long parentId;
    public boolean isGroup;

    public Artikel() {}
    public Artikel(String name) { this.name = name; this.menge = 0; this.kategorie = "Unsortiert"; }
    public Artikel(String name, String kategorie, String imageUrl) {
        this.name = name; this.kategorie = kategorie; this.imageUrl = imageUrl; this.menge = 0;
    }
}
