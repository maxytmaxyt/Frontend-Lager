package com.example.lagerverwaltung.ui.models;

public class MhdEntry {
    public int id;
    public String variant, mhd;
    public int menge;

    public MhdEntry(String v, String m, int q) {
        variant = v;
        if (m != null && m.contains("-")) {
            String[] p = m.split("-");
            if (p.length == 3) m = p[2] + "." + p[1] + "." + p[0];
        }
        mhd = m;
        menge = q;
    }
}
