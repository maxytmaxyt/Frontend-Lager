package de.smartlager.app.data.dao;

import de.smartlager.app.data.entity.Artikel;
import de.smartlager.app.data.entity.Lagerort;
import java.util.List;

/** Wurde durch PostgresRepository.fetchAllArticles() ersetzt. Nur noch als POJO. */
public class ArticleWithMhd {
    public Artikel artikel;
    public List<VarianteWithBestand> variantenWithBestand;
    public List<Lagerort> assignedLagerorte;
}
