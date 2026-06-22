package com.example.lagerverwaltung.data.entity;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "lagerorte")
public class Lagerort {
    @PrimaryKey(autoGenerate = true)
    public long id;
    
    public String name;
    public String barcode;

    public Lagerort() {}

    @Ignore
    public Lagerort(String name, String barcode) {
        this.name = name;
        this.barcode = barcode;
    }
}
