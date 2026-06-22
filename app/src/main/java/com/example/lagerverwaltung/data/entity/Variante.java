package com.example.lagerverwaltung.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "varianten",
    foreignKeys = @ForeignKey(
        entity = Artikel.class,
        parentColumns = "id",
        childColumns = "artikel_id",
        onDelete = ForeignKey.CASCADE
    ),
    indices = {
        @Index("artikel_id"),
        @Index(value = {"artikel_id", "bezeichnung"}, unique = true)
    }
)
public class Variante {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "artikel_id")
    public long artikelId;

    public String bezeichnung;
    public String einheit;
    public String imageUrl;

    public Variante() {}

    @Ignore
    public Variante(long artikelId, String bezeichnung) {
        this.artikelId = artikelId;
        this.bezeichnung = bezeichnung;
    }

    @Ignore
    public Variante(long artikelId, String bezeichnung, String imageUrl) {
        this.artikelId = artikelId;
        this.bezeichnung = bezeichnung;
        this.imageUrl = imageUrl;
    }

    @Ignore
    public Variante(long id, long artikelId, String bezeichnung, String einheit) {
        this.id = id;
        this.artikelId = artikelId;
        this.bezeichnung = bezeichnung;
        this.einheit = einheit;
    }
}
