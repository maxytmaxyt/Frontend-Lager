package com.example.lagerverwaltung.data.entity;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "artikel",
    indices = {
        @Index(value = {"name"}, unique = true),
        @Index("parent_id")
    },
    foreignKeys = @ForeignKey(
        entity = Artikel.class,
        parentColumns = "id",
        childColumns = "parent_id",
        onDelete = ForeignKey.SET_NULL
    )
)
public class Artikel {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public String name;
    public int menge;
    public String kategorie;
    public String imageUrl;

    @ColumnInfo(name = "parent_id")
    public Long parentId;

    @ColumnInfo(name = "is_group")
    public boolean isGroup;

    public Artikel() {}

    @Ignore
    public Artikel(String name) {
        this.name = name;
        this.menge = 0;
        this.kategorie = "Unsortiert";
        this.isGroup = false;
    }

    @Ignore
    public Artikel(String name, String kategorie, String imageUrl) {
        this.name = name;
        this.kategorie = kategorie;
        this.imageUrl = imageUrl;
        this.menge = 0;
        this.isGroup = false;
    }
}
