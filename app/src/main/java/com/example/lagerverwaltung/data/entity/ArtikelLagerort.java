package com.example.lagerverwaltung.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

@Entity(
    tableName = "artikel_lagerort",
    primaryKeys = {"artikel_id", "lagerort_id"},
    foreignKeys = {
        @ForeignKey(
            entity = Artikel.class,
            parentColumns = "id",
            childColumns = "artikel_id",
            onDelete = ForeignKey.CASCADE
        ),
        @ForeignKey(
            entity = Lagerort.class,
            parentColumns = "id",
            childColumns = "lagerort_id",
            onDelete = ForeignKey.CASCADE
        )
    },
    indices = {
        @Index("artikel_id"),
        @Index("lagerort_id")
    }
)
public class ArtikelLagerort {
    @ColumnInfo(name = "artikel_id")
    public long artikelId;

    @ColumnInfo(name = "lagerort_id")
    public long lagerortId;

    public ArtikelLagerort(long artikelId, long lagerortId) {
        this.artikelId = artikelId;
        this.lagerortId = lagerortId;
    }
}
