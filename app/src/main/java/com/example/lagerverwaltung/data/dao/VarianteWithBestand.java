package com.example.lagerverwaltung.data.dao;

import androidx.room.Embedded;
import androidx.room.Relation;
import com.example.lagerverwaltung.data.entity.Bestand;
import com.example.lagerverwaltung.data.entity.Variante;
import java.util.List;

public class VarianteWithBestand {
    @Embedded
    public Variante variante;

    @Relation(
        entity = Bestand.class,
        parentColumn = "id",
        entityColumn = "variante_id"
    )
    public List<Bestand> bestand;
}
