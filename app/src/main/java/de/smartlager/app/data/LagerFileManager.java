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
    private static final int FORMAT_VERSION = 2;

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
                dos.writeBoolean(a.parentId != null);
                if (a.parentId != null) dos.writeLong(a.parentId);
                dos.writeBoolean(a.isGroup);
                dos.writeInt(a.menge);

                List<MhdEntry> entries = a.mhdEntries != null ? a.mhdEntries : new ArrayList<>();
                dos.writeInt(entries.size());
                for (MhdEntry m : entries) {
                    dos.writeLong(m.id);
                    dos.writeUTF(m.variant != null ? m.variant : "");
                    dos.writeInt(m.menge);
                    dos.writeUTF(m.mhd != null ? m.mhd : "");
                    dos.writeUTF(m.lagerort != null ? m.lagerort : "");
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

    public static synchronized LagerData loadData(Context context) {
        File file = getFile(context);
        LagerData data = new LagerData();
        if (!file.exists()) return data;

        AtomicFile atomicFile = new AtomicFile(file);
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(atomicFile.openRead()))) {
            int magic = dis.readInt();
            if (magic != MAGIC_HEADER) return data;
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
                boolean hasParent = dis.readBoolean();
                Long parentId = hasParent ? dis.readLong() : null;
                boolean isGroup = dis.readBoolean();
                int menge = dis.readInt();

                List<MhdEntry> mhdEntries = new ArrayList<>();
                int mhdCount = dis.readInt();
                for (int j = 0; j < mhdCount; j++) {
                    long mId = dis.readLong();
                    String variant = dis.readUTF();
                    int mMenge = dis.readInt();
                    String mhd = dis.readUTF();
                    String lagerort = dis.readUTF();
                    mhdEntries.add(new MhdEntry((int)mId, variant, mhd, mMenge, lagerort));
                }

                Article a = new Article(id, name, category, imageUrl, menge, parentId, isGroup, new ArrayList<>());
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
        } catch (Exception e) {
            Log.e(TAG, "Error loading .lager file", e);
        }
        return data;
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
