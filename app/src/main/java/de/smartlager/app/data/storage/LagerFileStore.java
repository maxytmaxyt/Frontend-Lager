package de.smartlager.app.data.storage;

import android.content.Context;
import android.util.Log;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.HistoryEntry;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;

import java.io.*;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Custom .lager binary file storage manager with audit history log and atomic file operations.
 */
public class LagerFileStore {
    private static final String TAG = "LagerFileStore";
    private static final String FILE_NAME = "app_data.lager";
    private static final int MAGIC_HEADER = 0x4C475245; // "LGRE"
    private static final int FORMAT_VERSION = 6;

    public static synchronized File getFile(Context context) {
        return new File(context.getFilesDir(), FILE_NAME);
    }

    public static synchronized long nextArticleId(de.smartlager.app.model.LagerData data) {
        long maxId = System.currentTimeMillis();
        if (data != null && data.articles != null) {
            for (Article a : data.articles) {
                if (a != null && a.id >= maxId) {
                    maxId = a.id + 1;
                }
            }
        }
        return maxId;
    }

    public static synchronized int nextMhdEntryId(Article article) {
        int maxId = 0;
        if (article != null && article.mhdEntries != null) {
            for (MhdEntry m : article.mhdEntries) {
                if (m != null && m.id > maxId) {
                    maxId = m.id;
                }
            }
        }
        return maxId + 1;
    }

    public static synchronized void appendHistory(de.smartlager.app.model.LagerData data, String action, String details) {
        if (data == null) return;
        if (data.history == null) data.history = new ArrayList<>();
        String time = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(new Date());
        data.history.add(0, new de.smartlager.app.model.HistoryEntry(time, action, details));
        if (data.history.size() > 100) {
            data.history = new ArrayList<>(data.history.subList(0, 100));
        }
    }

    public static synchronized void saveDataWithLog(Context context, de.smartlager.app.model.LagerData data, String action, String details) {
        if (data == null) return;
        appendHistory(data, action, details);
        saveData(context, data.articles, data.lagerorte, data.categories, data.history);
    }

    public static synchronized void logAction(Context context, String action, String details) {
        try {
            de.smartlager.app.model.LagerData data = loadData(context);
            appendHistory(data, action, details);
            saveData(context, data.articles, data.lagerorte, data.categories, data.history);
        } catch (Exception e) {
            Log.e(TAG, "Error logging action", e);
        }
    }

    public static synchronized void saveData(Context context, List<Article> articlesList, List<String[]> lagerorteList, List<String> categoriesList) {
        de.smartlager.app.model.LagerData existing = loadData(context);
        saveData(context, articlesList, lagerorteList, categoriesList, existing.history);
    }

    public static synchronized void saveData(Context context, List<Article> articlesList, List<String[]> lagerorteList, List<String> categoriesList, List<de.smartlager.app.model.HistoryEntry> historyList) {
        File file = getFile(context);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        File tempFile = new File(parent, FILE_NAME + ".tmp");

        try {
            try (FileOutputStream fos = new FileOutputStream(tempFile);
                 DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(fos))) {

                // Header
                dos.writeInt(MAGIC_HEADER);
                dos.writeInt(FORMAT_VERSION);

                // 1. Lagerorte
                List<String[]> lOrte = lagerorteList != null ? lagerorteList : new ArrayList<>();
                dos.writeInt(lOrte.size());
                for (String[] l : lOrte) {
                    dos.writeUTF(l != null && l.length > 0 && l[0] != null ? l[0] : "");
                    dos.writeUTF(l != null && l.length > 1 && l[1] != null ? l[1] : "");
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
                    dos.writeInt(Math.max(0, a.menge));
                    dos.writeUTF(a.barcode != null ? a.barcode : "");
                    dos.writeInt(Math.max(0, a.minStock));

                    List<MhdEntry> mhds = a.mhdEntries != null ? a.mhdEntries : new ArrayList<>();
                    dos.writeInt(mhds.size());
                    for (MhdEntry m : mhds) {
                        dos.writeLong(m.id);
                        dos.writeUTF(m.variant != null ? m.variant : "");
                        dos.writeUTF(m.mhd != null ? m.mhd : "");
                        dos.writeInt(Math.max(0, m.menge));
                        dos.writeUTF(m.lagerort != null ? m.lagerort : "");
                        dos.writeUTF(m.barcode != null ? m.barcode : "");
                    }
                }

                // 4. Audit History
                List<de.smartlager.app.model.HistoryEntry> hist = historyList != null ? historyList : new ArrayList<>();
                dos.writeInt(hist.size());
                for (de.smartlager.app.model.HistoryEntry h : hist) {
                    dos.writeUTF(h.timestamp != null ? h.timestamp : "");
                    dos.writeUTF(h.action != null ? h.action : "");
                    dos.writeUTF(h.details != null ? h.details : "");
                }

                dos.flush();
                fos.getFD().sync();
            }

            try {
                Files.move(
                    tempFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            LagerBackupManager.backup(context);
            de.smartlager.app.widget.SmartLagerWidgetUpdater.notifyDataChanged(context);
            Log.d(TAG, "Successfully saved .lager file (Version " + FORMAT_VERSION + ")");
        } catch (Exception e) {
            Log.e(TAG, "Error saving .lager file", e);
            if (tempFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tempFile.delete();
            }
        }
    }

    public static synchronized de.smartlager.app.model.LagerData loadData(Context context) {
        de.smartlager.app.model.LagerData data = new de.smartlager.app.model.LagerData();
        File file = getFile(context);

        if (!file.exists()) {
            ensureDefaults(data);
            saveData(context, data.articles, data.lagerorte, data.categories, data.history);
            return data;
        }

        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            int header = dis.readInt();
            if (header != MAGIC_HEADER) {
                Log.e(TAG, "Invalid magic header in .lager file: " + Integer.toHexString(header));
                ensureDefaults(data);
                return data;
            }

            int version = dis.readInt();
            if (version > FORMAT_VERSION) {
                Log.w(TAG, "File format version " + version + " is newer than supported " + FORMAT_VERSION);
            }

            // 1. Lagerorte
            int lSize = dis.readInt();
            for (int i = 0; i < lSize; i++) {
                String name = dis.readUTF();
                String barcode = version >= 2 ? dis.readUTF() : "";
                data.lagerorte.add(new String[]{name, barcode});
            }

            // 2. Categories
            int cSize = dis.readInt();
            for (int i = 0; i < cSize; i++) {
                data.categories.add(dis.readUTF());
            }

            // 3. Articles & Stock
            int aSize = dis.readInt();
            for (int i = 0; i < aSize; i++) {
                long id = dis.readLong();
                String name = dis.readUTF();
                String cat = dis.readUTF();
                String img = dis.readUTF();
                int menge = dis.readInt();
                String barcode = version >= 3 ? dis.readUTF() : "";
                int minStock = version >= 6 ? dis.readInt() : 1;

                List<MhdEntry> mhdEntries = new ArrayList<>();
                int mSize = dis.readInt();
                for (int j = 0; j < mSize; j++) {
                    long mId = dis.readLong();
                    String variant = dis.readUTF();
                    String mhd = dis.readUTF();
                    int mMenge = dis.readInt();
                    String lagerort = dis.readUTF();
                    String entryBarcode = version >= 4 ? dis.readUTF() : "";
                    mhdEntries.add(new MhdEntry((int) mId, variant, mhd, mMenge, lagerort, entryBarcode));
                }

                Article a = new Article(id, name, cat, img, menge);
                a.barcode = barcode;
                a.minStock = Math.max(0, minStock);
                a.mhdEntries = mhdEntries;
                data.articles.add(a);
            }

            // 4. Audit History
            if (version >= 5) {
                int hSize = dis.readInt();
                for (int i = 0; i < hSize; i++) {
                    String time = dis.readUTF();
                    String action = dis.readUTF();
                    String details = dis.readUTF();
                    data.history.add(new de.smartlager.app.model.HistoryEntry(time, action, details));
                }
            }

            cleanupDuplicateArticles(data);

            if (data.categories.isEmpty() || data.lagerorte.isEmpty()) {
                ensureDefaults(data);
                saveData(context, data.articles, data.lagerorte, data.categories, data.history);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading .lager file", e);
            ensureDefaults(data);
        }
        return data;
    }

    private static void ensureDefaults(de.smartlager.app.model.LagerData data) {
        if (data.categories.isEmpty()) {
            data.categories.addAll(Arrays.asList(
                "Nudeln", "Süßigkeiten & Snacks", "Getränke", "Tiefkühlkost",
                "Drogerie & Kosmetik", "Haushalt & Reinigung", "Elektronik & Technik",
                "Kleidung & Textilien", "Lebensmittel (Grundnahrungsmittel)", "Unsortiert"
            ));
        }
        if (data.lagerorte.isEmpty()) {
            data.lagerorte.add(new String[]{"Standardlager", ""});
            data.lagerorte.add(new String[]{"Kühlschrank", ""});
            data.lagerorte.add(new String[]{"Vorratskammer", ""});
        }
    }

    private static void cleanupDuplicateArticles(de.smartlager.app.model.LagerData data) {
        if (data == null || data.articles == null || data.articles.size() <= 1) return;
        List<Article> toRemove = new ArrayList<>();
        for (Article fallback : data.articles) {
            if (fallback.name != null && fallback.name.startsWith("Artikel ")) {
                String bc = fallback.name.substring(8).trim();
                if (!bc.isEmpty()) {
                    for (Article real : data.articles) {
                        if (real != fallback && real.name != null && !real.name.startsWith("Artikel ")) {
                            if ((real.barcode != null && de.smartlager.app.utils.BarcodeUtils.matches(real.barcode, bc))
                                    || bc.equals(String.valueOf(real.id))) {
                                if (fallback.menge > 0) {
                                    real.menge += fallback.menge;
                                }
                                if (fallback.mhdEntries != null && !fallback.mhdEntries.isEmpty()) {
                                    if (real.mhdEntries == null) real.mhdEntries = new ArrayList<>();
                                    for (MhdEntry entry : fallback.mhdEntries) {
                                        entry.id = nextMhdEntryId(real);
                                        real.mhdEntries.add(entry);
                                    }
                                }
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

    public static class HistoryEntry extends de.smartlager.app.model.HistoryEntry {
        public HistoryEntry(String t, String a, String d) {
            super(t, a, d);
        }
    }

    public static class LagerData extends de.smartlager.app.model.LagerData {}
}
