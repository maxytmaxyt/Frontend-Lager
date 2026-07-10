package com.example.lagerverwaltung.data.entity;

public class Bestand {
    public long id;
    public long varianteId;
    public Long lagerortId;
    public int menge;
    public String mhd;
    /** @deprecated Wird durch lagerortId ersetzt */
    @Deprecated public String lagerort;

    public Bestand() {}
    public Bestand(long varianteId, int menge, String mhd) {
        this.varianteId = varianteId; this.menge = menge; this.mhd = mhd;
    }
    public Bestand(long id, long varianteId, int menge, String mhd, String lagerort) {
        this.id = id; this.varianteId = varianteId; this.menge = menge; this.mhd = mhd; this.lagerort = lagerort;
    }
}
