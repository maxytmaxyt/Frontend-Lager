package com.example.lagerverwaltung.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "bestand",
    foreignKeys = {
        @ForeignKey(
            entity = Variante.class,
            parentColumns = "id",
            childColumns = "variante_id",
            onDelete = ForeignKey.CASCADE
        ),
        @ForeignKey(
            entity = Lagerort.class,
            parentColumns = "id",
            childColumns = "lagerort_id",
            onDelete = ForeignKey.SET_NULL
        )
    },
    indices = {
        @Index("variante_id"),
        @Index("lagerort_id"),
        @Index({"variante_id", "mhd"})
    }
)
public class Bestand {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "variante_id")
    public long varianteId;

    @ColumnInfo(name = "lagerort_id")
    public Long lagerortId;

    public int menge;
    public String mhd;
    public String lagerort; // Veraltet, wird durch lagerort_id ersetzt

    public Bestand() {}

    @Ignore
    public Bestand(long varianteId, int menge, String mhd) {
        this.varianteId = varianteId;
        this.menge = menge;
        this.mhd = mhd;
    }

    @Ignore
    public Bestand(long id, long varianteId, int menge, String mhd, String lagerort) {
        this.id = id;
        this.varianteId = varianteId;
        this.menge = menge;
        this.mhd = mhd;
        this.lagerort = lagerort;
    }
}
