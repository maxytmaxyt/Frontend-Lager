package com.example.lagerverwaltung.data.entity;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "artikel",
    indices = {@Index(value = {"name"}, unique = true)}
)
public class Artikel {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public String name;
    public int menge;
    public String kategorie;
    public String imageUrl;

    public Artikel() {}

    @Ignore
    public Artikel(String name) {
        this.name = name;
        this.menge = 0;
        this.kategorie = "Unsortiert";
    }

    @Ignore
    public Artikel(String name, String kategorie, String imageUrl) {
        this.name = name;
        this.kategorie = kategorie;
        this.imageUrl = imageUrl;
        this.menge = 0;
    }
}
