package com.example.armariointeligente.logic;

import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.utils.Constantes;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Pruebas unitarias puras para {@link GeneradorOutfits#combinablesCon(Prenda, List)}.
 */
public class GeneradorOutfitsTest {

    private GeneradorOutfits generador;

    @Before
    public void setUp() {
        generador = new GeneradorOutfits();
    }

    @Test
    public void combinablesCon_casoNormal_filtraComplementariasYOrdenaPorAfinidad() {
        Prenda base = crearPrenda(
                1, "Blusa salvia", Constantes.CAT_SUPERIOR, "Salvia",
                "PRIMAVERA,VERANO", "TRABAJO,FORMAL", Constantes.PRENDA_DISPONIBLE);

        Prenda mismaCategoria = crearPrenda(
                2, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "PRIMAVERA,VERANO", "TRABAJO,FORMAL", Constantes.PRENDA_DISPONIBLE);
        Prenda vestidoIncompatible = crearPrenda(
                3, "Vestido negro", Constantes.CAT_VESTIDO, "Negro",
                "TODO_EL_AÑO", "FORMAL", Constantes.PRENDA_DISPONIBLE);

        // Alta afinidad: neutro + TODO_EL_AÑO + ocasión idéntica
        Prenda pantalonIdeal = crearPrenda(
                4, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", Constantes.PRENDA_DISPONIBLE);
        // Afinidad media: neutro + temporada distinta + ocasión coincidente
        Prenda abrigoInvierno = crearPrenda(
                5, "Gabardina beige", Constantes.CAT_ABRIGO, "Beige",
                "OTOÑO,INVIERNO", "TRABAJO", Constantes.PRENDA_DISPONIBLE);
        // Afinidad baja: dos colores fuertes sin armonía + temporada distinta + ocasión lejana
        Prenda tenisChoque = crearPrenda(
                6, "Tenis rojos", Constantes.CAT_CALZADO, "Rojo",
                "INVIERNO", "DEPORTE", Constantes.PRENDA_DISPONIBLE);

        List<Prenda> catalogo = Arrays.asList(
                base, mismaCategoria, vestidoIncompatible,
                tenisChoque, abrigoInvierno, pantalonIdeal);

        List<Prenda> resultado = generador.combinablesCon(base, catalogo);

        assertNotNull(resultado);
        assertEquals(3, resultado.size());
        assertEquals(4, resultado.get(0).getId());
        assertEquals(5, resultado.get(1).getId());
        assertEquals(6, resultado.get(2).getId());
        assertTrue(generador.calcularAfinidad(base, resultado.get(0))
                > generador.calcularAfinidad(base, resultado.get(1)));
        assertTrue(generador.calcularAfinidad(base, resultado.get(1))
                > generador.calcularAfinidad(base, resultado.get(2)));
    }

    @Test
    public void combinablesCon_vestidoComoBase_descartaSuperiorEInferior() {
        Prenda vestido = crearPrenda(
                10, "Vestido beige", Constantes.CAT_VESTIDO, "Beige",
                "PRIMAVERA,VERANO", "FORMAL", Constantes.PRENDA_DISPONIBLE);

        Prenda camisa = crearPrenda(
                11, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "FORMAL", Constantes.PRENDA_DISPONIBLE);
        Prenda pantalon = crearPrenda(
                12, "Pantalón negro", Constantes.CAT_INFERIOR, "Negro",
                "TODO_EL_AÑO", "FORMAL", Constantes.PRENDA_DISPONIBLE);
        Prenda calzado = crearPrenda(
                13, "Mocasines negros", Constantes.CAT_CALZADO, "Negro",
                "TODO_EL_AÑO", "FORMAL", Constantes.PRENDA_DISPONIBLE);
        Prenda blazer = crearPrenda(
                14, "Blazer gris", Constantes.CAT_ABRIGO, "Gris",
                "TODO_EL_AÑO", "FORMAL", Constantes.PRENDA_DISPONIBLE);

        List<Prenda> resultado = generador.combinablesCon(
                vestido, Arrays.asList(vestido, camisa, pantalon, calzado, blazer));

        assertEquals(2, resultado.size());
        assertTrue(contieneId(resultado, 13));
        assertTrue(contieneId(resultado, 14));
    }

    @Test
    public void combinablesCon_prendasNoDisponibles_sonDescartadas() {
        Prenda base = crearPrenda(
                1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL,TRABAJO", Constantes.PRENDA_DISPONIBLE);

        Prenda disponible = crearPrenda(
                2, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "TRABAJO", Constantes.PRENDA_DISPONIBLE);
        Prenda enLavanderia = crearPrenda(
                3, "Jeans celeste", Constantes.CAT_INFERIOR, "Celeste",
                "TODO_EL_AÑO", "CASUAL", Constantes.PRENDA_LAVANDERIA);
        Prenda prestada = crearPrenda(
                4, "Blazer gris", Constantes.CAT_ABRIGO, "Gris",
                "TODO_EL_AÑO", "TRABAJO", Constantes.PRENDA_PRESTADA);

        List<Prenda> resultado = generador.combinablesCon(
                base, Arrays.asList(disponible, enLavanderia, prestada));

        assertNotNull(resultado);
        assertEquals(1, resultado.size());
        assertEquals(2, resultado.get(0).getId());
    }

    @Test
    public void combinablesCon_todasNoDisponibles_devuelveListaVacia() {
        Prenda base = crearPrenda(
                1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", Constantes.PRENDA_DISPONIBLE);
        Prenda lavanderia = crearPrenda(
                2, "Pantalón negro", Constantes.CAT_INFERIOR, "Negro",
                "TODO_EL_AÑO", "CASUAL", Constantes.PRENDA_LAVANDERIA);

        List<Prenda> resultado = generador.combinablesCon(base, Collections.singletonList(lavanderia));

        assertNotNull(resultado);
        assertTrue(resultado.isEmpty());
    }

    @Test
    public void combinablesCon_listaVaciaONulos_devuelveListaVacia() {
        Prenda base = crearPrenda(
                1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", Constantes.PRENDA_DISPONIBLE);

        List<Prenda> conVacia = generador.combinablesCon(base, Collections.emptyList());
        assertNotNull(conVacia);
        assertTrue(conVacia.isEmpty());

        List<Prenda> conListaNula = generador.combinablesCon(base, null);
        assertNotNull(conListaNula);
        assertTrue(conListaNula.isEmpty());

        List<Prenda> conBaseNula = generador.combinablesCon(null, Collections.singletonList(base));
        assertNotNull(conBaseNula);
        assertTrue(conBaseNula.isEmpty());
    }

    private static Prenda crearPrenda(long id, String nombre, String categoria, String color,
                                      String temporadas, String ocasiones, String estado) {
        Prenda p = new Prenda();
        p.setId(id);
        p.setNombre(nombre);
        p.setCategoria(categoria);
        p.setColor(color);
        p.setTemporadas(temporadas);
        p.setOcasiones(ocasiones);
        p.setEstado(estado);
        return p;
    }

    private static boolean contieneId(List<Prenda> prendas, long id) {
        for (Prenda p : prendas) {
            if (p.getId() == id) return true;
        }
        return false;
    }
}
