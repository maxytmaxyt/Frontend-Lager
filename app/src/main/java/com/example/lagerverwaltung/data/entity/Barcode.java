package com.example.lagerverwaltung.data.entity;

public class Barcode {
    public String barcode;
    public long varianteId;

    public Barcode() {}
    public Barcode(String barcode, long varianteId) { this.barcode = barcode; this.varianteId = varianteId; }
}
