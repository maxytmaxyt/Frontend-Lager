package com.example.lagerverwaltung.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;
import com.example.lagerverwaltung.data.entity.Artikel;
import com.example.lagerverwaltung.data.entity.Barcode;
import com.example.lagerverwaltung.data.entity.Bestand;
import com.example.lagerverwaltung.data.entity.Lagerort;
import com.example.lagerverwaltung.data.entity.Variante;
import java.util.List;

@Dao
public interface LagerDao {
    @Query("SELECT * FROM artikel")
    List<Artikel> getAllArtikel();

    @Query("SELECT * FROM lagerorte")
    List<Lagerort> getAllLagerorte();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertLagerort(Lagerort lagerort);

    @Query("SELECT * FROM lagerorte WHERE barcode = :barcode LIMIT 1")
    Lagerort getLagerortByBarcode(String barcode);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long insertArtikel(Artikel artikel);

    @Query("SELECT * FROM varianten WHERE artikel_id = :artikelId")
    List<Variante> getVariantenForArtikel(long artikelId);

    @Query("SELECT variante_id FROM barcodes WHERE barcode = :barcode LIMIT 1")
    Long getVarianteIdByBarcode(String barcode);

    @Transaction
    default void createComplete(String barcode, String name, String variant, String category, String imageUrl) {
        List<Artikel> all = getAllArtikel();
        Artikel artikel = null;
        for (Artikel a : all) {
            if (a.name.equals(name)) {
                artikel = a;
                break;
            }
        }
        
        long artikelId;
        if (artikel == null) {
            artikelId = insertArtikel(new Artikel(name, category, imageUrl));
        } else {
            artikelId = artikel.id;
        }

        List<Variante> varianten = getVariantenForArtikel(artikelId);
        Variante v = null;
        for (Variante var : varianten) {
            if (var.bezeichnung.equals(variant)) {
                v = var;
                break;
            }
        }

        long varianteId;
        if (v == null) {
            varianteId = insertVariante(new Variante(artikelId, variant, imageUrl));
        } else {
            varianteId = v.id;
        }

        insertBarcode(new Barcode(barcode, varianteId));
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertVariante(Variante variante);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertBarcode(Barcode barcode);

    @Query("SELECT * FROM bestand WHERE variante_id = :varianteId ORDER BY CASE WHEN mhd IS NULL THEN 1 ELSE 0 END, mhd ASC")
    List<Bestand> getBestandForVariante(long varianteId);

    @Transaction
    default void addStock(String barcode, int menge, String mhd, String lagerort) {
        Long vId = getVarianteIdByBarcode(barcode);
        if (vId == null) return;
        
        List<Bestand> stocks = getBestandForVariante(vId);
        Bestand existing = null;
        for (Bestand b : stocks) {
            boolean mhdMatch = (b.mhd == null && mhd == null) || (b.mhd != null && b.mhd.equals(mhd));
            boolean ortMatch = (b.lagerort == null && lagerort == null) || (b.lagerort != null && b.lagerort.equals(lagerort));
            if (mhdMatch && ortMatch) {
                existing = b;
                break;
            }
        }

        if (existing != null) {
            updateBestandMenge(existing.id, existing.menge + menge);
        } else {
            Bestand nb = new Bestand(vId, menge, mhd);
            nb.lagerort = lagerort;
            insertBestand(nb);
        }
        updateArtikelGesamtmengeForVariante(vId);
    }

    @Query("SELECT a.name as productName, v.bezeichnung as variantName, a.kategorie as category, v.imageUrl as imageUrl, a.menge as totalQuantity FROM barcodes b JOIN varianten v ON b.variante_id = v.id JOIN artikel a ON v.artikel_id = a.id WHERE b.barcode = :barcode")
    ArticleVariantDetails getArticleDetailsByBarcode(String barcode);

    @Transaction
    default void removeStock(String barcode, int menge) {
        Long vId = getVarianteIdByBarcode(barcode);
        if (vId == null) return;
        
        int remainingToRemove = menge;
        List<Bestand> stocks = getBestandForVariante(vId);
        
        for (Bestand stock : stocks) {
            if (remainingToRemove <= 0) break;
            int toRemoveFromThisPosten = Math.min(stock.menge, remainingToRemove);
            int newMenge = stock.menge - toRemoveFromThisPosten;
            if (newMenge <= 0) {
                deleteBestand(stock.id);
            } else {
                updateBestandMenge(stock.id, newMenge);
            }
            remainingToRemove -= toRemoveFromThisPosten;
        }
        updateArtikelGesamtmengeForVariante(vId);
    }

    @Query("DELETE FROM bestand WHERE id = :id")
    void deleteBestand(long id);

    @Query("DELETE FROM artikel WHERE id = :id")
    void deleteArticle(long id);

    @Query("UPDATE bestand SET menge = :menge WHERE id = :id")
    void updateBestandMenge(long id, int menge);

    @Query("UPDATE artikel SET name = :name, kategorie = :category, imageUrl = :imageUrl, menge = :menge WHERE id = :id")
    void updateArticleFull(long id, String name, String category, String imageUrl, int menge);

    @Query("UPDATE artikel SET name = :name, kategorie = :category, imageUrl = :imageUrl WHERE id = :id")
    void updateArticle(long id, String name, String category, String imageUrl);

    @Query("UPDATE bestand SET menge = :menge, mhd = :mhd, lagerort = :lagerort WHERE id = :id")
    void updateStock(long id, int menge, String mhd, String lagerort);

    @Query("UPDATE bestand SET menge = :menge, mhd = :mhd WHERE id = :id")
    void updateStock(long id, int menge, String mhd);

    @Insert
    void insertBestand(Bestand bestand);

    @Query("UPDATE artikel SET menge = (SELECT SUM(b.menge) FROM bestand b JOIN varianten v ON b.variante_id = v.id WHERE v.artikel_id = artikel.id) WHERE id = (SELECT artikel_id FROM varianten WHERE id = :varianteId)")
    void updateArtikelGesamtmengeForVariante(long varianteId);

    @Transaction
    @Query("SELECT * FROM artikel")
    List<ArticleWithMhd> getFullArticlesWithMhd();
}
