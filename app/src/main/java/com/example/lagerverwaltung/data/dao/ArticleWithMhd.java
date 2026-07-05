package com.example.lagerverwaltung.data.dao;

import androidx.room.Embedded;
import androidx.room.Junction;
import androidx.room.Relation;
import com.example.lagerverwaltung.data.entity.Artikel;
import com.example.lagerverwaltung.data.entity.ArtikelLagerort;
import com.example.lagerverwaltung.data.entity.Lagerort;
import com.example.lagerverwaltung.data.entity.Variante;
import java.util.List;

public class ArticleWithMhd {
    @Embedded
    public Artikel artikel;

    @Relation(
        entity = Variante.class,
        parentColumn = "id",
        entityColumn = "artikel_id"
    )
    public List<VarianteWithBestand> variantenWithBestand;

    @Relation(
        entity = Lagerort.class,
        parentColumn = "id",
        entityColumn = "id",
        associateBy = @Junction(
            value = ArtikelLagerort.class,
            parentColumn = "artikel_id",
            entityColumn = "lagerort_id"
        )
    )
    public List<Lagerort> assignedLagerorte;
}
