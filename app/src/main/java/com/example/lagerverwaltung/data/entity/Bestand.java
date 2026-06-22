package com.example.lagerverwaltung.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "bestand",
    foreignKeys = @ForeignKey(
        entity = Variante.class,
        parentColumns = "id",
        childColumns = "variante_id",
        onDelete = ForeignKey.CASCADE
    ),
    indices = {
        @Index("variante_id"),
        @Index({"variante_id", "mhd"})
    }
)
public class Bestand {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "variante_id")
    public long varianteId;

    public int menge;
    public String mhd;
    public String lagerort;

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
