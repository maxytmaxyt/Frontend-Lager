package de.smartlager.app.model;

public class MhdEntry {
    public int id;
    public String variant, mhd, lagerort, barcode;
    public int menge;

    public MhdEntry(int id, String v, String m, int q) {
        this.id = id;
        this.variant = v != null && !v.trim().isEmpty() ? v.trim() : "Standard";
        this.mhd = formatMhd(m);
        this.menge = Math.max(0, q);
    }

    public MhdEntry(int id, String v, String m, int q, String o) {
        this(id, v, m, q);
        this.lagerort = o != null ? o.trim() : "";
    }

    public MhdEntry(int id, String v, String m, int q, String o, String barcode) {
        this(id, v, m, q, o);
        this.barcode = barcode != null ? barcode.trim() : "";
    }

    public static String formatMhd(String raw) {
        if (raw == null) return "";
        String m = raw.trim();
        if (m.matches("\\d{4}-\\d{2}-\\d{2}")) {
            String[] p = m.split("-");
            return p[2] + "." + p[1] + "." + p[0];
        }
        return m;
    }
}
