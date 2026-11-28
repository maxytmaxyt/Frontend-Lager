package de.smartlager.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import de.smartlager.app.core.ActionMode;
import de.smartlager.app.data.storage.LagerFileStore;
import de.smartlager.app.model.Article;
import de.smartlager.app.model.LagerData;
import de.smartlager.app.model.MhdEntry;
import de.smartlager.app.utils.BarcodeUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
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
                if (qty <= 0) {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Menge muss mindestens 1 sein");
                    });
                    return;
                }
                String cleanBarcode = BarcodeUtils.normalize(barcode);
                if (cleanBarcode.isEmpty()) {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Ungültiger Barcode");
                    });
                    return;
                }

                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                String cleanVariant = variant != null && !variant.trim().isEmpty() ? variant.trim() : "Standard";
                String cleanMhd = MhdEntry.formatMhd(mhd);
                String cleanLagerort = lagerort != null ? lagerort.trim() : "";

                Article target = null;
                for (Article a : data.articles) {
                    if (isArticleMatch(a, cleanBarcode)) {
                        target = a;
                        break;
                    }
                }

                String logName;
                if (target != null) {
                    if (target.barcode == null || target.barcode.trim().isEmpty()) {
                        target.barcode = cleanBarcode;
                    }
                    if (target.mhdEntries == null) target.mhdEntries = new ArrayList<>();

                    MhdEntry mergeCandidate = null;
                    for (MhdEntry entry : target.mhdEntries) {
                        if (safeEqualsIgnoreCase(entry.variant, cleanVariant)
                                && safeEqualsIgnoreCase(entry.mhd, cleanMhd)
                                && safeEqualsIgnoreCase(entry.lagerort, cleanLagerort)) {
                            mergeCandidate = entry;
                            break;
                        }
                    }

                    if (mergeCandidate != null) {
                        mergeCandidate.menge += qty;
                    } else {
                        target.mhdEntries.add(new MhdEntry(
                            LagerFileStore.nextMhdEntryId(target),
                            cleanVariant,
                            cleanMhd,
                            qty,
                            cleanLagerort,
                            cleanBarcode
                        ));
                    }
                    recalculateTotal(target);
                    logName = target.name;
                } else {
                    ArrayList<MhdEntry> mhdList = new ArrayList<>();
                    mhdList.add(new MhdEntry(1, cleanVariant, cleanMhd, qty, cleanLagerort, cleanBarcode));
                    Article newArt = new Article(
                        LagerFileStore.nextArticleId(data),
                        "Artikel " + cleanBarcode,
                        "Unsortiert",
                        "",
                        qty
                    );
                    newArt.barcode = cleanBarcode;
                    newArt.mhdEntries = mhdList;
                    data.articles.add(newArt);
                    logName = newArt.name;
                }

                if (!cleanLagerort.isEmpty()) {
                    boolean loFound = false;
                    for (String[] l : data.lagerorte) {
                        if (l != null && l.length > 0 && l[0].equalsIgnoreCase(cleanLagerort)) {
                            loFound = true;
                            break;
                        }
                    }
                    if (!loFound) {
                        data.lagerorte.add(new String[]{cleanLagerort, ""});
                    }
                }

                LagerFileStore.saveDataWithLog(ctx, data, "Bestand zugefügt", logName + " (+" + qty + ")");
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("Bestand erfolgreich erhöht (+" + qty + ")");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Zufügen: " + e.getMessage());
                });
            }
        });
    }

    public static void removeStock(Context context, String barcode, int qty, Callback callback) {
        executor.execute(() -> {
            try {
                if (qty <= 0) {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Menge muss mindestens 1 sein");
                    });
                    return;
                }
                String cleanBarcode = BarcodeUtils.normalize(barcode);
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                Article target = null;
                for (Article a : data.articles) {
                    if (isArticleMatch(a, cleanBarcode) || isArticleMatch(a, barcode)) {
                        target = a;
                        break;
                    }
                }

                if (target == null) {
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Artikel für Barcode " + barcode + " nicht im Bestand!");
                    });
                    return;
                }

                if (target.menge <= 0) {
                    final String targetName = target.name != null ? target.name : barcode;
                    mainHandler.post(() -> {
                        if (callback != null) callback.onError("Kein Bestand von \"" + targetName + "\" mehr vorhanden.");
                    });
                    return;
                }

                int actualRemoved = Math.min(target.menge, qty);
                if (target.mhdEntries != null && !target.mhdEntries.isEmpty()) {
                    // FEFO: earliest expiring entries are deducted first; entries without MHD come last
                    List<MhdEntry> ordered = new ArrayList<>(target.mhdEntries);
                    ordered.sort(Comparator.comparingLong(StockRepository::mhdSortKey));

                    int remaining = actualRemoved;
                    for (MhdEntry entry : ordered) {
                        if (remaining <= 0) break;
                        if (entry.menge <= 0) continue;
                        int deduct = Math.min(entry.menge, remaining);
                        entry.menge -= deduct;
                        remaining -= deduct;
                    }

                    Iterator<MhdEntry> it = target.mhdEntries.iterator();
                    while (it.hasNext()) {
                        if (it.next().menge <= 0) {
                            it.remove();
                        }
                    }
                    recalculateTotal(target);
                } else {
                    target.menge = Math.max(0, target.menge - actualRemoved);
                }

                LagerFileStore.saveDataWithLog(ctx, data, "Bestand entnommen", target.name + " (-" + actualRemoved + ")");
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("Bestand verringert (-" + actualRemoved + ")");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Verringern: " + e.getMessage());
                });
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
                            latest.mhd = MhdEntry.formatMhd(mhd);
                        }
                        break;
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories, data.history);
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("MHD aktualisiert");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Aktualisieren: " + e.getMessage());
                });
            }
        });
    }

    public static void updateStock(final Context context, long entryId, int menge, String mhd, String lagerort, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                boolean updated = false;
                for (Article a : data.articles) {
                    if (a.mhdEntries != null) {
                        for (MhdEntry m : a.mhdEntries) {
                            if (m.id == entryId) {
                                m.menge = Math.max(0, menge);
                                m.mhd = MhdEntry.formatMhd(mhd);
                                m.lagerort = lagerort == null ? "" : lagerort.trim();
                                updated = true;
                                break;
                            }
                        }
                        if (updated) {
                            a.mhdEntries.removeIf(item -> item.menge <= 0);
                            recalculateTotal(a);
                            break;
                        }
                    }
                }

                LagerFileStore.saveData(ctx, data.articles, data.lagerorte, data.categories, data.history);
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("Bestand aktualisiert");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Aktualisieren: " + e.getMessage());
                });
            }
        });
    }

    public static void updateStock(final Context context, long articleId, long entryId, int menge, String variant, String barcode, String mhd, String lagerort, final Callback callback) {
        executor.execute(() -> {
            try {
                Context ctx = context.getApplicationContext();
                LagerData data = LagerFileStore.loadData(ctx);

                String articleName = "Artikel-ID " + articleId;
                for (Article a : data.articles) {
                    if (a.id == articleId) {
                        articleName = a.name != null ? a.name : articleName;
                        if (a.mhdEntries != null) {
                            for (MhdEntry m : a.mhdEntries) {
                                if (m.id == entryId) {
                                    m.menge = Math.max(0, menge);
                                    m.variant = variant == null || variant.trim().isEmpty() ? "Standard" : variant.trim();
                                    m.barcode = BarcodeUtils.normalize(barcode);
                                    m.mhd = MhdEntry.formatMhd(mhd);
                                    m.lagerort = lagerort == null ? "" : lagerort.trim();
                                    break;
                                }
                            }
                            a.mhdEntries.removeIf(item -> item.menge <= 0);
                            recalculateTotal(a);
                        }
                        break;
                    }
                }

                LagerFileStore.saveDataWithLog(ctx, data, "Bestandseintrag angepasst", articleName);
                mainHandler.post(() -> {
                    if (callback != null) callback.onSuccess("Bestandseintrag gespeichert");
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError("Fehler beim Aktualisieren: " + e.getMessage());
                });
            }
        });
    }

    private static void recalculateTotal(Article article) {
        int sum = 0;
        if (article.mhdEntries != null) {
            for (MhdEntry m : article.mhdEntries) {
                sum += Math.max(0, m.menge);
            }
        }
        article.menge = sum;
    }

    private static long mhdSortKey(MhdEntry entry) {
        if (entry == null || entry.mhd == null || entry.mhd.trim().isEmpty()) {
            return Long.MAX_VALUE;
        }
        String raw = entry.mhd.trim();
        for (String fmt : new String[]{"dd.MM.yyyy", "yyyy-MM-dd"}) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(fmt, Locale.ROOT);
                sdf.setLenient(false);
                Date d = sdf.parse(raw);
                if (d != null) return d.getTime();
            } catch (Exception ignored) {}
        }
        return Long.MAX_VALUE - 1;
    }

    private static boolean safeEqualsIgnoreCase(String a, String b) {
        String s1 = a == null ? "" : a.trim();
        String s2 = b == null ? "" : b.trim();
        return s1.equalsIgnoreCase(s2);
    }

    private static boolean isArticleMatch(Article a, String barcode) {
        if (barcode == null || barcode.trim().isEmpty()) return false;
        String clean = BarcodeUtils.normalize(barcode);
        if (BarcodeUtils.matches(a.barcode, clean)) return true;
        if (a.name != null && (a.name.equalsIgnoreCase(barcode.trim()) || String.valueOf(a.id).equals(clean))) return true;
        if (a.mhdEntries != null) {
            for (MhdEntry m : a.mhdEntries) {
                if (BarcodeUtils.matches(m.barcode, clean)) return true;
                if (m.variant != null && m.variant.equalsIgnoreCase(barcode.trim())) return true;
            }
        }
        return false;
    }
}
