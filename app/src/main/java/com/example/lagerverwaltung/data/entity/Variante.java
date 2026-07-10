package com.example.lagerverwaltung.data.entity;

public class Variante {
    public long id;
    public long artikelId;
    public String bezeichnung;
    public String einheit;
    public String imageUrl;

    public Variante() {}
    public Variante(long artikelId, String bezeichnung) { this.artikelId = artikelId; this.bezeichnung = bezeichnung; }
    public Variante(long artikelId, String bezeichnung, String imageUrl) {
        this.artikelId = artikelId; this.bezeichnung = bezeichnung; this.imageUrl = imageUrl;
    }
    public Variante(long id, long artikelId, String bezeichnung, String einheit) {
        this.id = id; this.artikelId = artikelId; this.bezeichnung = bezeichnung; this.einheit = einheit;
    }
}
