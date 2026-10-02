package de.smartlager.app.ui.models;

public class MhdEntry {
    public int id;
    public String variant, mhd, lagerort, barcode;
    public int menge;

    public MhdEntry(int id, String v, String m, int q) {
        this.id = id;
        variant = v;
        if (m != null && m.contains("-")) {
            String[] p = m.split("-");
            if (p.length == 3) m = p[2] + "." + p[1] + "." + p[0];
        }
        mhd = m;
        menge = q;
    }

    public MhdEntry(int id, String v, String m, int q, String o) {
        this(id, v, m, q);
        this.lagerort = o;
    }

    public MhdEntry(int id, String v, String m, int q, String o, String barcode) {
        this(id, v, m, q, o);
        this.barcode = barcode;
    }
}
