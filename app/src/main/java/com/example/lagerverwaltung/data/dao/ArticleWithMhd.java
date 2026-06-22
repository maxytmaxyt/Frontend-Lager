package com.example.lagerverwaltung.data.dao;

import androidx.room.Embedded;
import androidx.room.Relation;
import com.example.lagerverwaltung.data.entity.Artikel;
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
}
