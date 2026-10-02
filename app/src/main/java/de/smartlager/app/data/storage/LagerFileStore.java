package de.smartlager.app.data;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;
import de.smartlager.app.ui.models.Article;
import de.smartlager.app.ui.models.MhdEntry;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Custom .lager binary file storage manager with audit history log and atomic file operations.
 */
public class LagerFileManager {
    private static final String TAG = "LagerFileManager";
    private static final String FILE_NAME = "app_data.lager";
    private static final int MAGIC_HEADER = 0x4C475245; // "LGRE"
    private static final int FORMAT_VERSION = 5;

    public static synchronized File getFile(Context context) {
        return new File(context.getFilesDir(), FILE_NAME);
    }

    public static synchronized void logAction(Context context, String action, String details) {
        try {
            LagerData data = loadData(context);
            String time = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(new Date());
            data.history.add(0, new HistoryEntry(time, action, details));
            if (data.history.size() > 100) {
                data.history = data.history.subList(0, 100);
            }
            saveData(context, data.articles, data.lagerorte, data.categories, data.history);
        } catch (Exception e) {
            Log.e(TAG, "Error logging action", e);
        }
    }

    public static synchronized void saveData(Context context, List<Article> articlesList, List<String[]> lagerorteList, List<String> categoriesList) {
        LagerData existing = loadData(context);
        saveData(context, articlesList, lagerorteList, categoriesList, existing.history);
    }

    public static synchronized void saveData(Context context, List<Article> articlesList, List<String[]> lagerorteList, List<String> categoriesList, List<HistoryEntry> historyList) {
        File file = getFile(context);
        AtomicFile atomicFile = new AtomicFile(file);
        FileOutputStream fos = null;

        try {
            fos = atomicFile.startWrite();
            DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(fos));

            // Header
            dos.writeInt(MAGIC_HEADER);
            dos.writeInt(FORMAT_VERSION);

            // 1. Lagerorte
            List<String[]> lOrte = lagerorteList != null ? lagerorteList : new ArrayList<>();
            dos.writeInt(lOrte.size());
            for (String[] l : lOrte) {
                dos.writeUTF(l[0] != null ? l[0] : "");
                dos.writeUTF(l[1] != null ? l[1] : "");
            }

            // 2. Categories
            List<String> cats = categoriesList != null ? categoriesList : new ArrayList<>();
            dos.writeInt(cats.size());
            for (String cat : cats) {
                dos.writeUTF(cat != null ? cat : "");
            }

            // 3. Articles & Stock
            List<Article> arts = articlesList != null ? articlesList : new ArrayList<>();
            dos.writeInt(arts.size());
            for (Article a : arts) {
                dos.writeLong(a.id);
                dos.writeUTF(a.name != null ? a.name : "");
                dos.writeUTF(a.category != null ? a.category : "");
                dos.writeUTF(a.imageUrl != null ? a.imageUrl : "");
                dos.writeUTF(a.barcode != null ? a.barcode : "");
                dos.writeBoolean(a.parentId != null);
                if (a.parentId != null) dos.writeLong(a.parentId);
                dos.writeBoolean(a.isGroup);
                dos.writeInt(a.menge);
                dos.writeInt(a.minStock);

                List<MhdEntry> entries = a.mhdEntries != null ? a.mhdEntries : new ArrayList<>();
                dos.writeInt(entries.size());
                for (MhdEntry m : entries) {
                    dos.writeLong(m.id);
                    dos.writeUTF(m.variant != null ? m.variant : "");
                    dos.writeInt(m.menge);
                    dos.writeUTF(m.mhd != null ? m.mhd : "");
                    dos.writeUTF(m.lagerort != null ? m.lagerort : "");
                    dos.writeUTF(m.barcode != null ? m.barcode : "");
                }
            }

            // 4. History Log
            List<HistoryEntry> history = historyList != null ? historyList : new ArrayList<>();
            dos.writeInt(history.size());
            for (HistoryEntry h : history) {
                dos.writeUTF(h.timestamp != null ? h.timestamp : "");
                dos.writeUTF(h.action != null ? h.action : "");
                dos.writeUTF(h.details != null ? h.details : "");
            }

            dos.flush();
            atomicFile.finishWrite(fos);
            // Externes Backup aktualisieren – schützt Daten vor Neuinstallation
            DataBackupManager.backup(context);
        } catch (Exception e) {
            if (fos != null) {
                atomicFile.failWrite(fos);
            }
            Log.e(TAG, "Error saving .lager file", e);
        }
    }

    public static final List<String> DEFAULT_CATEGORIES = Arrays.asList(
        "Lebensmittel (Grundnahrungsmittel)",
        "Süßigkeiten & Snacks",
        "Getränke",
        "Tiefkühlkost",
        "Drogerie & Kosmetik",
        "Haushalt & Reinigung",
        "Elektronik & Technik",
        "Kleidung & Textilien"
    );

    public static final List<String[]> DEFAULT_LAGERORTE = Arrays.asList(
        new String[]{"Vorratsschrank", ""},
        new String[]{"Kühlschrank", ""},
        new String[]{"Gefrierschrank", ""},
        new String[]{"Keller / Lager", ""},
        new String[]{"Regal A", ""},
        new String[]{"Box 1", ""}
    );

    private static boolean ensureDefaults(LagerData data) {
        boolean modified = false;

        for (String defaultCat : DEFAULT_CATEGORIES) {
            boolean found = false;
            for (String cat : data.categories) {
                if (cat != null && cat.equalsIgnoreCase(defaultCat)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                data.categories.add(defaultCat);
                modified = true;
            }
        }

        for (String[] defaultOrt : DEFAULT_LAGERORTE) {
            boolean found = false;
            for (String[] ort : data.lagerorte) {
                if (ort != null && ort.length > 0 && ort[0] != null && ort[0].equalsIgnoreCase(defaultOrt[0])) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                data.lagerorte.add(new String[]{defaultOrt[0], defaultOrt[1]});
                modified = true;
            }
        }

        return modified;
    }

    public static synchronized LagerData loadData(Context context) {
        File file = getFile(context);
        LagerData data = new LagerData();
        if (!file.exists()) {
            ensureDefaults(data);
            if (context != null) {
                saveData(context, data.articles, data.lagerorte, data.categories, data.history);
            }
            return data;
        }

        AtomicFile atomicFile = new AtomicFile(file);
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(atomicFile.openRead()))) {
            int magic = dis.readInt();
            if (magic != MAGIC_HEADER) {
                ensureDefaults(data);
                return data;
            }
            int version = dis.readInt();

            // 1. Lagerorte
            int lagerCount = dis.readInt();
            for (int i = 0; i < lagerCount; i++) {
                data.lagerorte.add(new String[]{dis.readUTF(), dis.readUTF()});
            }

            // 2. Categories
            int catCount = dis.readInt();
            for (int i = 0; i < catCount; i++) {
                data.categories.add(dis.readUTF());
            }

            // 3. Articles
            int artCount = dis.readInt();
            for (int i = 0; i < artCount; i++) {
                long id = dis.readLong();
                String name = dis.readUTF();
                String category = dis.readUTF();
                String imageUrl = dis.readUTF();
                String barcode = version >= 3 ? dis.readUTF() : "";
                boolean hasParent = dis.readBoolean();
                Long parentId = hasParent ? dis.readLong() : null;
                boolean isGroup = dis.readBoolean();
                int menge = dis.readInt();
                int minStock = (version >= 5) ? dis.readInt() : 1;

                List<MhdEntry> mhdEntries = new ArrayList<>();
                int mhdCount = dis.readInt();
                for (int j = 0; j < mhdCount; j++) {
                    long mId = dis.readLong();
                    String variant = dis.readUTF();
                    int mMenge = dis.readInt();
                    String mhd = dis.readUTF();
                    String lagerort = dis.readUTF();
                    String entryBarcode = version >= 4 ? dis.readUTF() : "";
                    mhdEntries.add(new MhdEntry((int)mId, variant, mhd, mMenge, lagerort, entryBarcode));
                }

                Article a = new Article(id, name, category, imageUrl, menge, parentId, isGroup, new ArrayList<>());
                a.barcode = barcode;
                a.minStock = minStock;
                a.mhdEntries = mhdEntries;
                data.articles.add(a);
            }

            // 4. History Log (if version >= 2)
            if (version >= 2) {
                int histCount = dis.readInt();
                for (int i = 0; i < histCount; i++) {
                    data.history.add(new HistoryEntry(dis.readUTF(), dis.readUTF(), dis.readUTF()));
                }
            }

            cleanupDuplicateArticles(data);
            if (ensureDefaults(data) && context != null) {
                saveData(context, data.articles, data.lagerorte, data.categories, data.history);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading .lager file", e);
            ensureDefaults(data);
        }
        return data;
    }

    private static void cleanupDuplicateArticles(LagerData data) {
        if (data == null || data.articles == null || data.articles.size() <= 1) return;
        List<Article> toRemove = new ArrayList<>();
        for (Article fallback : data.articles) {
            if (fallback.name != null && fallback.name.startsWith("Artikel ")) {
                String bc = fallback.name.substring(8).trim();
                if (!bc.isEmpty()) {
                    for (Article real : data.articles) {
                        if (real != fallback && real.name != null && !real.name.startsWith("Artikel ")) {
                            if ((real.barcode != null && real.barcode.equals(bc)) || bc.equals(String.valueOf(real.id))) {
                                toRemove.add(fallback);
                                break;
                            }
                        }
                    }
                }
            }
        }
        if (!toRemove.isEmpty()) {
            data.articles.removeAll(toRemove);
        }
    }

    public static class HistoryEntry {
        public String timestamp;
        public String action;
        public String details;

        public HistoryEntry(String t, String a, String d) {
            timestamp = t; action = a; details = d;
        }
    }

    public static class LagerData {
        public List<Article> articles = new ArrayList<>();
        public List<String[]> lagerorte = new ArrayList<>();
        public List<String> categories = new ArrayList<>();
        public List<HistoryEntry> history = new ArrayList<>();
    }
}

