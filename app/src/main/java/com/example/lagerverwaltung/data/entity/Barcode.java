package com.example.lagerverwaltung.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import org.jetbrains.annotations.NotNull;

@Entity(
    tableName = "barcodes",
    foreignKeys = @ForeignKey(
        entity = Variante.class,
        parentColumns = "id",
        childColumns = "variante_id",
        onDelete = ForeignKey.CASCADE
    ),
    indices = {@Index("variante_id")}
)
public class Barcode {
    @PrimaryKey
    @NotNull
    public String barcode;

    @ColumnInfo(name = "variante_id")
    public long varianteId;

    public Barcode() {}

    @Ignore
    public Barcode(@NotNull String barcode, long varianteId) {
        this.barcode = barcode;
        this.varianteId = varianteId;
    }
}
