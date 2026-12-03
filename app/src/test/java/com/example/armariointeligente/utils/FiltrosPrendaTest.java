package com.example.armariointeligente.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.example.armariointeligente.models.Prenda;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/** Pruebas de los filtros avanzados del guardarropa (Integrante 2). */
public class FiltrosPrendaTest {

    private static Prenda prenda(String cat, String color, String temporadas, int abrigo,
                                 String ocasiones, String estado, int usos) {
        Prenda p = new Prenda();
        p.setCategoria(cat);
        p.setColor(color);
        p.setTemporadas(temporadas);
        p.setNivelAbrigo(abrigo);
        p.setOcasiones(ocasiones);
        p.setEstado(estado);
        p.setVecesUsada(usos);
        return p;
    }

    private final Prenda camisa = prenda("SUPERIOR", "Blanco", "PRIMAVERA,VERANO", 1, "CASUAL,TRABAJO", "DISPONIBLE", 0);
    private final Prenda sueter = prenda("SUPERIOR", "Beige", "OTOÑO,INVIERNO", 2, "CASUAL", "LAVANDERIA", 2);
    private final Prenda gabardina = prenda("ABRIGO", "Beige", "OTOÑO,INVIERNO", 3, "TRABAJO", "DISPONIBLE", 7);
    private final Prenda tenis = prenda("CALZADO", "Blanco", "TODO_EL_AÑO", 1, "CASUAL,DEPORTE", "DISPONIBLE", 4);
    private final List<Prenda> todas = Arrays.asList(camisa, sueter, gabardina, tenis);

    @Test
    public void sinFiltrosDevuelveLaMismaLista() {
        FiltrosPrenda f = new FiltrosPrenda();
        assertTrue(f.estaVacio());
        assertSame(todas, f.aplicar(todas));
    }

    @Test
    public void categoriasSeCombinanConO() {
        FiltrosPrenda f = new FiltrosPrenda();
        f.categorias.add("ABRIGO");
        f.categorias.add("CALZADO");
        assertEquals(Arrays.asList(gabardina, tenis), f.aplicar(todas));
    }

    @Test
    public void temporadaAceptaTodoElAnioYAcentos() {
        FiltrosPrenda f = new FiltrosPrenda();
        f.temporada = FiltrosPrenda.TEMP_OTONO_INVIERNO;
        assertEquals(Arrays.asList(sueter, gabardina, tenis), f.aplicar(todas));

        f.temporada = FiltrosPrenda.TEMP_ATEMPORAL;
        assertEquals(Arrays.asList(tenis), f.aplicar(todas));
    }

    @Test
    public void rangoUsaElNivelDeAbrigo() {
        FiltrosPrenda f = new FiltrosPrenda();
        f.rango = FiltrosPrenda.RANGO_FRIO;
        assertEquals(Arrays.asList(sueter, gabardina), f.aplicar(todas));
        f.rango = FiltrosPrenda.RANGO_CALIDO;
        assertEquals(Arrays.asList(camisa, tenis), f.aplicar(todas));
    }

    @Test
    public void ocasionTrabajoIncluyeSmart() {
        Prenda smart = prenda("INFERIOR", "Gris", "TODO_EL_AÑO", 2, "SMART", "DISPONIBLE", 0);
        FiltrosPrenda f = new FiltrosPrenda();
        f.ocasiones.add("TRABAJO");
        assertTrue(f.cumple(smart));
        assertTrue(f.cumple(gabardina));
        assertFalse(f.cumple(tenis));
    }

    @Test
    public void colorIgnoraMayusculasYAcentos() {
        Prenda cafe = prenda("CALZADO", "café", "TODO_EL_AÑO", 1, "CASUAL", "DISPONIBLE", 0);
        FiltrosPrenda f = new FiltrosPrenda();
        f.colores.add("CAFE");
        assertTrue(f.cumple(cafe));
        assertFalse(f.cumple(camisa));
    }

    @Test
    public void usoYDisponibilidad() {
        FiltrosPrenda f = new FiltrosPrenda();
        f.usos.add(FiltrosPrenda.USO_NUNCA);
        f.usos.add(FiltrosPrenda.USO_MUCHO);
        assertEquals(Arrays.asList(camisa, gabardina, tenis), f.aplicar(todas));

        f.soloDisponibles = true;
        f.usos.clear();
        f.usos.add(FiltrosPrenda.USO_POCO);
        assertTrue(f.aplicar(todas).isEmpty()); // el suéter es "poco usado" pero está en lavandería
    }

    @Test
    public void seccionesSeCombinanConY() {
        FiltrosPrenda f = new FiltrosPrenda();
        f.colores.add("BEIGE");
        f.soloDisponibles = true;
        assertEquals(Arrays.asList(gabardina), f.aplicar(todas));
        assertEquals(2, f.contarActivos());
    }

    @Test
    public void copiaEsIndependiente() {
        FiltrosPrenda f = new FiltrosPrenda();
        f.colores.add("NEGRO");
        FiltrosPrenda c = f.copia();
        c.colores.clear();
        assertFalse(f.colores.isEmpty());
    }
}
