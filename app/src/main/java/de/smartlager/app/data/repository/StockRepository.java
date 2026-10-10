package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StockRepository {
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(String response);
        void onError(String message);
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final Callback callback) {
        executeMovement(context, mode, barcode, qty, "", "Standardlager", "Standard", callback);
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final Callback callback) {
        executeMovement(context, mode, barcode, qty, mhd, lagerort, "Standard", callback);
    }

    public static void executeMovement(final Context context, final ActionMode mode, final String barcode, final int qty, final String mhd, final String lagerort, final String variant, final Callback callback) {
        if (mode == ActionMode.REMOVE) {
            removeStock(context, barcode, qty, callback);
        } else {
            addStock(context, barcode, qty, mhd, lagerort, variant, callback);
        }
    }

    public static void addStock(Context context, String barcode, int qty, String mhd, String lagerort, String variant, Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                boolean found = false;
                for (Article a : data.articles) {
                    if (isArticleMatch(a, barcode)) {
                        if (a.barcode == null || a.barcode.isEmpty()) {
                            a.barcode = barcode;
                        }
                        a.menge += qty;
                        if (a.mhdEntries == null) a.mhdEntries = new ArrayList<>();
                        a.mhdEntries.add(new MhdEntry(a.mhdEntries.size() + 1, variant != null && !variant.trim().isEmpty() ? variant : "Standard", mhd, qty, lagerort, barcode));
                        found = true;
                        break;
                    }
                }

                if (!found) {
                    ArrayList<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, variant != null && !variant.trim().isEmpty() ? variant : "Standard", mhd, qty, lagerort, barcode));
                    Article newArt = new Article(System.currentTimeMillis(), "Artikel " + barcode, "Unsortiert", "", qty);
                    newArt.barcode = barcode;
                    newArt.mhdEntries = mhdList;
                    data.articles.add(newArt);
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                LagerFileStore.logAction(ctx, "Bestand zugefügt", "Barcode " + barcode + " (+" + qty + ")");
                mainHandler.post(() -> callback.onSuccess("Bestand erfolgreich erhöht (+ " + qty + ")"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Zufügen: " + e.getMessage()));
            }
        });
    }

    public static void removeStock(Context context, String barcode, int qty, Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                boolean removed = false;
                for (Article a : data.articles) {
                    if (isArticleMatch(a, barcode)) {
                        a.menge = Math.max(0, a.menge - qty);
                        removed = true;
                        break;
                    }
                }

                if (removed) {
                    LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                    LagerFileStore.logAction(ctx, "Bestand entnommen", "Barcode " + barcode + " (-" + qty + ")");
                    mainHandler.post(() -> callback.onSuccess("Bestand verringert (- " + qty + ")"));
                } else {
                    mainHandler.post(() -> callback.onError("Artikel für Barcode " + barcode + " nicht im Bestand!"));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Verringern: " + e.getMessage()));
            }
        });
    }

    public static void updateLatestMhd(final Context context, final String barcode, final String mhd, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                for (Article a : data.articles) {
                    if (isArticleMatch(a, barcode)) {
                        if (a.mhdEntries != null && !a.mhdEntries.isEmpty()) {
                            MhdEntry latest = a.mhdEntries.get(a.mhdEntries.size() - 1);
                            latest.mhd = mhd;
                        }
                        break;
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> callback.onSuccess("MHD aktualisiert"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Aktualisieren: " + e.getMessage()));
            }
        });
    }

    public static void updateStock(final Context context, long entryId, int menge, String mhd, String lagerort, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                for (Article a : data.articles) {
                    if (a.mhdEntries != null) {
                        for (MhdEntry m : a.mhdEntries) {
                            if (m.id == entryId) {
                                m.menge = menge;
                                m.mhd = mhd == null ? "" : mhd.trim();
                                m.lagerort = lagerort == null ? "" : lagerort.trim();
                                break;
                            }
                        }
                        int sum = 0;
                        for (MhdEntry m : a.mhdEntries) {
                            sum += m.menge;
                        }
                        a.menge = sum;
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                mainHandler.post(() -> callback.onSuccess("Bestand aktualisiert"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Aktualisieren: " + e.getMessage()));
            }
        });
    }

    public static void updateStock(final Context context, long articleId, long entryId, int menge, String variant, String barcode, String mhd, String lagerort, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                for (Article a : data.articles) {
                    if (a.id == articleId) {
                        if (a.mhdEntries != null) {
                            for (MhdEntry m : a.mhdEntries) {
                                if (m.id == entryId) {
                                    m.menge = menge;
                                    m.variant = variant == null ? "" : variant.trim();
                                    m.barcode = barcode == null ? "" : barcode.trim();
                                    m.mhd = mhd == null ? "" : mhd.trim();
                                    m.lagerort = lagerort == null ? "" : lagerort.trim();
                                    break;
                                }
                            }
                            int sum = 0;
                            for (MhdEntry m : a.mhdEntries) {
                                sum += m.menge;
                            }
                            a.menge = sum;
                        }
                        break;
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories);
                LagerFileStore.logAction(ctx, "Bestandseintrag angepasst", "Artikel-ID " + articleId);
                mainHandler.post(() -> callback.onSuccess("Bestandseintrag gespeichert"));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Fehler beim Aktualisieren: " + e.getMessage()));
            }
        });
    }

    private static boolean isArticleMatch(Article a, String barcode) {
        if (barcode == null || barcode.isEmpty()) return false;
        if (a.barcode != null && !a.barcode.isEmpty() && a.barcode.equalsIgnoreCase(barcode)) return true;
        if (a.name != null && (a.name.equalsIgnoreCase(barcode) || String.valueOf(a.id).equals(barcode))) return true;
        if (a.mhdEntries != null) {
            for (MhdEntry m : a.mhdEntries) {
                if (barcodeMatches(m.barcode, barcode)) return true;
                if (m.variant != null && m.variant.equalsIgnoreCase(barcode)) return true;
            }
        }
        return false;
    }

    private static boolean barcodeMatches(String first, String second) {
        if (first == null || second == null) return false;
        String a = first.trim().replaceAll("[\\s-]", "");
        String b = second.trim().replaceAll("[\\s-]", "");
        if (a.isEmpty() || b.isEmpty()) return false;
        return a.equalsIgnoreCase(b);
    }
}
