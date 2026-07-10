package com.example.lagerverwaltung.data.entity;

public class Lagerort {
    public long id;
    public String name;
    public String barcode;

    public Lagerort() {}
    public Lagerort(String name, String barcode) { this.name = name; this.barcode = barcode; }
}
