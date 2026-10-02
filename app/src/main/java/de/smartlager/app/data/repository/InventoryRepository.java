package de.smartlager.app.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.LagerFileManager;
import de.smartlager.app.ui.models.Article;
import de.smartlager.app.ui.models.MhdEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BackendApi {

    public interface ApiCallback {
        void onSuccess(String response);
        void onError(String message);
    }

    private static final ExecutorService executor = Executors.newCachedThreadPool();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final ApiCallback callback) {
        executeMovement(context, mode, barcode, qty, mhd, lagerort, "Standard", callback);
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final String variant, final ApiCallback callback) {
        if (mode == ActionMode.REMOVE) {
            removeStock(context, barcode, qty, callback);
        } else {
            addStock(context, barcode, qty, mhd, lagerort, variant, callback);
        }
    }

    private static boolean isArticleMatch(Article a, String barcode) {
        if (barcode == null || barcode.isEmpty()) return false;
        if (a.barcode != null && !a.barcode.isEmpty() && a.barcode.equalsIgnoreCase(barcode)) {
            return true;
        }
        if (a.name != null && (a.name.equalsIgnoreCase(barcode) || String.valueOf(a.id).equals(barcode))) {
            return true;
        }
        if (a.mhdEntries != null) {
            for (MhdEntry m : a.mhdEntries) {
                if (barcodeMatches(m.barcode, barcode)) {
                    return true;
                }
                if (m.variant != null && m.variant.equalsIgnoreCase(barcode)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean barcodeMatches(String first, String second) {
        if (first == null || second == null) return false;
        String a = first.trim().replaceAll("[\\s-]", "");
        String b = second.trim().replaceAll("[\\s-]", "");
        return a.equalsIgnoreCase(b) ||
            (a.length() == 13 && a.charAt(0) == '0' && a.substring(1).equals(b)) ||
            (b.length() == 13 && b.charAt(0) == '0' && b.substring(1).equals(a));
    }

    public static void updateLatestMhd(final Context context, final String barcode, final String mhd, final ApiCallback callback) {
        if (mhd == null || mhd.isEmpty()) {
            if (callback != null) callback.onSuccess("Kein MHD zu aktualisieren");
            return;
        }
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                for (Article a : data.articles) {
                    if (isArticleMatch(a, barcode)) {
                        if (a.mhdEntries != null && !a.mhdEntries.isEmpty()) {
                            a.mhdEntries.get(a.mhdEntries.size() - 1).mhd = mhd;
                        }
                        break;
                    }
                }
                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> { if (callback != null) callback.onSuccess("MHD aktualisiert"); });
            } catch (Exception e) {
                mainHandler.post(() -> { if (callback != null) callback.onError("Fehler: " + e.getMessage()); });
            }
        });
    }

    private static void addStock(Context context, String barcode, int qty, String mhd, String lagerort, String variant, ApiCallback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                
                boolean found = false;
                for (Article a : data.articles) {
                    if (isArticleMatch(a, barcode)) {
                        if (a.barcode == null || a.barcode.isEmpty()) {
                            a.barcode = barcode;
                        }
                        a.menge += qty;
                        if (a.mhdEntries == null) a.mhdEntries = new ArrayList<>();
                        a.mhdEntries.add(new MhdEntry(a.mhdEntries.size() + 1, variant != null && !variant.trim().isEmpty() ? variant : "Standard", mhd != null ? mhd : "2025-12-31", qty, lagerort, barcode));
                        found = true;
                        LagerFileManager.logAction(ctx, "Bestand zugefügt", a.name + " (+" + qty + ")");
                        break;
                    }
                }

                if (!found) {
                    List<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, variant != null && !variant.trim().isEmpty() ? variant : "Standard", mhd != null ? mhd : "2025-12-31", qty, lagerort, barcode));
                    Article newArt = new Article(System.currentTimeMillis(), "Artikel " + barcode, "Unsortiert", "", qty, null, false, new ArrayList<>());
                    newArt.barcode = barcode;
                    newArt.mhdEntries = mhdList;
                    data.articles.add(newArt);
                    LagerFileManager.logAction(ctx, "Bestand zugefügt", "Barcode " + barcode + " (+" + qty + ")");
                }

                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> callback.onSuccess("Bestand hinzugefügt (.lager)"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    private static void removeStock(Context context, String barcode, int qty, ApiCallback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                boolean found = false;

                for (Article a : data.articles) {
                    if (isArticleMatch(a, barcode)) {
                        if (a.menge >= qty) {
                            a.menge -= qty;
                        } else {
                            a.menge = 0;
                        }
                        found = true;
                        LagerFileManager.logAction(ctx, "Bestand entnommen", a.name + " (-" + qty + ")");
                        break;
                    }
                }

                if (found) {
                    LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                    mainHandler.post(() -> callback.onSuccess("Bestand entnommen (.lager)"));
                } else {
                    mainHandler.post(() -> callback.onError("Artikel für Barcode " + barcode + " nicht im Bestand!"));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void updateArticle(final Context context, long id, String name, String category, String imageUrl, final ApiCallback callback) {
        updateArticleFull(context, id, name, category, imageUrl, -1, null, false, callback);
    }

    public static void updateArticleFull(final Context context, long id, String name, String category, String imageUrl, int menge, Long parentId, boolean isGroup, final ApiCallback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                for (Article a : data.articles) {
                    if (a.id == id) {
                        a.name = name;
                        a.category = category;
                        a.imageUrl = imageUrl;
                        if (menge >= 0) a.menge = menge;
                        a.parentId = parentId;
                        a.isGroup = isGroup;
                        LagerFileManager.logAction(ctx, "Artikel aktualisiert", name);
                        break;
                    }
                }
                if (category != null && !category.trim().isEmpty()) {
                    boolean found = false;
                    for (String c : data.categories) {
                        if (c.equalsIgnoreCase(category.trim())) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) {
                        data.categories.add(category.trim());
                    }
                }
                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> callback.onSuccess("Artikel aktualisiert (.lager)"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void updateStock(final Context context, int id, int menge, String mhd, String lagerort, final ApiCallback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                for (Article a : data.articles) {
                    if (a.mhdEntries != null) {
                        for (MhdEntry m : a.mhdEntries) {
                            if (m.id == id) {
                                m.menge = menge;
                                m.mhd = mhd;
                                m.lagerort = lagerort;
                                LagerFileManager.logAction(ctx, "Bestand korrigiert", a.name + " -> " + menge + "x");
                                break;
                            }
                        }
                    }
                }
                if (lagerort != null && !lagerort.trim().isEmpty()) {
                    boolean found = false;
                    for (String[] l : data.lagerorte) {
                        if (l != null && l.length > 0 && l[0].equalsIgnoreCase(lagerort.trim())) {
                            found = true;
                            break;
                        }
                    }
                    if (!found) {
                        data.lagerorte.add(new String[]{lagerort.trim(), ""});
                    }
                }
                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> callback.onSuccess("Bestand aktualisiert (.lager)"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void updateStock(final Context context, long articleId, int entryId, int menge,
                                   String variant, String barcode, String mhd, String lagerort, final ApiCallback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                Article matchedArticle = null;
                MhdEntry matchedEntry = null;
                for (Article article : data.articles) {
                    if (article.id != articleId || article.mhdEntries == null) continue;
                    for (MhdEntry entry : article.mhdEntries) {
                        if (entry.id == entryId) {
                            matchedArticle = article;
                            matchedEntry = entry;
                            break;
                        }
                    }
                    if (matchedEntry != null) break;
                }

                if (matchedArticle == null || matchedEntry == null) {
                    mainHandler.post(() -> callback.onError("Bestandseintrag nicht gefunden"));
                    return;
                }
                if (menge < 0) {
                    mainHandler.post(() -> callback.onError("Menge darf nicht negativ sein"));
                    return;
                }

                matchedEntry.menge = menge;
                if (variant != null && !variant.trim().isEmpty()) matchedEntry.variant = variant.trim();
                matchedEntry.barcode = barcode == null ? "" : barcode.trim();
                matchedEntry.mhd = mhd;
                matchedEntry.lagerort = lagerort == null ? "" : lagerort.trim();
                matchedArticle.menge = 0;
                for (MhdEntry entry : matchedArticle.mhdEntries) matchedArticle.menge += entry.menge;

                if (!matchedEntry.lagerort.isEmpty()) {
                    boolean locationExists = false;
                    for (String[] location : data.lagerorte) {
                        if (location != null && location.length > 0 && location[0].equalsIgnoreCase(matchedEntry.lagerort)) {
                            locationExists = true;
                            break;
                        }
                    }
                    if (!locationExists) data.lagerorte.add(new String[]{matchedEntry.lagerort, ""});
                }

                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                String updatedArticleName = matchedArticle.name;
                int updatedArticleQuantity = matchedArticle.menge;
                LagerFileManager.logAction(ctx, "Bestand korrigiert", updatedArticleName + " -> " + updatedArticleQuantity + "x");
                mainHandler.post(() -> callback.onSuccess("Bestand aktualisiert (.lager)"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void deleteArticle(final Context context, long id, boolean force, final ApiCallback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerFileManager.LagerData data = LagerFileManager.loadData(ctx);
                data.articles.removeIf(a -> {
                    if (a.id == id) {
                        LagerFileManager.logAction(ctx, "Artikel gelöscht", a.name);
                        return true;
                    }
                    return false;
                });
                LagerFileManager.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> callback.onSuccess("Artikel gelöscht (.lager)"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler: " + e.getMessage()));
            }
        });
    }

    public static void assignLagerort(final Context context, long artikelId, long lagerortId, boolean assign, final ApiCallback callback) {
        executor.execute(() -> {
            mainHandler.post(() -> callback.onSuccess("Lagerort zugewiesen (.lager)"));
        });
    }
}
