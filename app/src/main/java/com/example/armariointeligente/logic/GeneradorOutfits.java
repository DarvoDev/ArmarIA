package com.example.armariointeligente.logic;

import com.example.armariointeligente.models.Prenda;

import java.util.ArrayList;
import java.util.List;

/**
 * Motor de generación y combinación de outfits. Dueño: Integrante 4.
 *
 * <p>Clase pura (sin {@code Context}, SQLite ni Volley) para poder probarla con
 * pruebas unitarias usando listas en memoria.
 *
 * <p>ESQUELETO DE FASE 0: fija el contrato {@link #combinablesCon(Prenda, List)}
 * que usa el Integrante 2 en {@code DetallePrendaActivity}.
 */
public class GeneradorOutfits {

    public GeneradorOutfits() {
    }

    /**
     * Contrato (lo usa 2). Devuelve las prendas de {@code prendas} que combinan con {@code base}.
     * Nunca devuelve {@code null}; devuelve lista vacía si no hay coincidencias.
     */
    public List<Prenda> combinablesCon(Prenda base, List<Prenda> prendas) {
        // TODO(4): filtrar prendas compatibles por categoría complementaria, color y temporada
        return new ArrayList<>();
    }
}
