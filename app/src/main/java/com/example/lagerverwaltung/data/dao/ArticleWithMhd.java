package com.example.lagerverwaltung.data.dao;

import com.example.lagerverwaltung.data.entity.Artikel;
import com.example.lagerverwaltung.data.entity.Lagerort;
import java.util.List;

/** Wurde durch PostgresRepository.fetchAllArticles() ersetzt. Nur noch als POJO. */
public class ArticleWithMhd {
    public Artikel artikel;
    public List<VarianteWithBestand> variantenWithBestand;
    public List<Lagerort> assignedLagerorte;
}
