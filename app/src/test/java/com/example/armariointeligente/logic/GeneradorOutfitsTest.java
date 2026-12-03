package com.example.armariointeligente.logic;

import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.models.Outfit;
import com.example.armariointeligente.models.PiezaOutfit;
import com.example.armariointeligente.models.Preferencia;
import com.example.armariointeligente.models.Prenda;
import com.example.armariointeligente.models.Usuario;
import com.example.armariointeligente.utils.Constantes;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Pruebas unitarias puras para {@link GeneradorOutfits}:
 * {@code combinablesCon}, {@code generar} y {@code alternativas}.
 */
public class GeneradorOutfitsTest {

    private GeneradorOutfits generador;

    @Before
    public void setUp() {
        generador = new GeneradorOutfits();
    }

    // =====================================================================
    // Pruebas de combinablesCon
    // =====================================================================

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

        Prenda pantalonIdeal = crearPrenda(
                4, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", Constantes.PRENDA_DISPONIBLE);
        Prenda abrigoInvierno = crearPrenda(
                5, "Gabardina beige", Constantes.CAT_ABRIGO, "Beige",
                "OTOÑO,INVIERNO", "TRABAJO", Constantes.PRENDA_DISPONIBLE);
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

    // =====================================================================
    // Pruebas de generar(...)
    // =====================================================================

    @Test
    public void generar_climaTempladoYEvento_devuelveHastaTresOutfitsSinRepetirSuperior() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);
        Clima templado = crearClima(10, 19.0, 0.2);

        Evento cenaCasual = crearEvento(1, "Cena con amigos", Constantes.CODIGO_CASUAL, false);
        Evento juntaSmart = crearEvento(2, "Junta con cliente", Constantes.CODIGO_SMART, false);

        Prenda sup1 = crearPrendaCompleta(1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL,TRABAJO", 1, false);
        Prenda sup2 = crearPrendaCompleta(2, "Blusa salvia", Constantes.CAT_SUPERIOR, "Salvia",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", 1, false);
        Prenda sup3 = crearPrendaCompleta(3, "Suéter beige", Constantes.CAT_SUPERIOR, "Beige",
                "TODO_EL_AÑO", "CASUAL,TRABAJO", 2, false);
        Prenda supDescartada = crearPrendaCompleta(4, "Sudadera deportiva", Constantes.CAT_SUPERIOR, "Gris",
                "TODO_EL_AÑO", "DEPORTE", 2, false);
        Prenda supEvitada = crearPrendaCompleta(5, "Blusa estampado animal", Constantes.CAT_SUPERIOR, "Beige",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", 1, false);

        Prenda inf1 = crearPrendaCompleta(6, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", 2, false);
        Prenda inf2 = crearPrendaCompleta(7, "Pantalón beige", Constantes.CAT_INFERIOR, "Beige",
                "TODO_EL_AÑO", "TRABAJO,CASUAL", 1, false);

        Prenda blazer = crearPrendaCompleta(8, "Blazer gris", Constantes.CAT_ABRIGO, "Gris",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", 2, false);
        Prenda mocasines = crearPrendaCompleta(9, "Mocasines negros", Constantes.CAT_CALZADO, "Negro",
                "TODO_EL_AÑO", "TRABAJO,FORMAL", 1, false);

        List<Preferencia> prefs = Arrays.asList(
                new Preferencia(1, Constantes.PREF_COLOR_FAV, "Salvia"),
                new Preferencia(1, Constantes.PREF_EVITAR, "Estampado animal"));

        List<Outfit> outfits = generador.generar(
                Arrays.asList(sup1, sup2, sup3, supDescartada, supEvitada, inf1, inf2, blazer, mocasines),
                templado,
                Arrays.asList(cenaCasual, juntaSmart),
                prefs,
                usuario);

        assertNotNull(outfits);
        assertEquals(3, outfits.size());

        Set<Long> superioresUsadas = new HashSet<>();
        double puntuacionAnterior = 101.0;
        for (Outfit o : outfits) {
            assertEquals(Constantes.OUTFIT_PROPUESTO, o.getEstado());
            assertEquals(Constantes.ORIGEN_IA, o.getOrigen());
            assertEquals(10, o.getClimaId());
            assertEquals(2, o.getEventoId()); // SMART tiene prioridad sobre CASUAL
            assertTrue(o.getPuntuacion() >= 0.0 && o.getPuntuacion() <= 100.0);
            assertTrue(o.getPuntuacion() <= puntuacionAnterior);
            puntuacionAnterior = o.getPuntuacion();

            PiezaOutfit sup = o.getPieza(Constantes.ROL_SUPERIOR);
            assertNotNull(sup);
            assertNotNull(o.getPieza(Constantes.ROL_INFERIOR));
            assertNotNull(o.getPieza(Constantes.ROL_CALZADO));
            assertTrue("No debe repetir la prenda superior", superioresUsadas.add(sup.getPrendaId()));
            assertNotEquals(4, sup.getPrendaId()); // descartada por ocasión
            assertNotEquals(5, sup.getPrendaId()); // descartada por regla EVITAR

            assertNotNull(o.getRazon());
            assertFalse(o.getRazon().trim().isEmpty());
            assertTrue(o.getRazon().toLowerCase(Locale.ROOT).contains("smart"));
        }
    }

    @Test
    public void generar_climaFrioYLluvia_exigeCapaAbrigoAltoYCalzadoImpermeable() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);
        Clima frioLluvia = crearClima(20, 12.0, 0.75);

        Prenda playeraLigera = crearPrendaCompleta(1, "Playera ligera", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda sueterAbrigo = crearPrendaCompleta(2, "Suéter de lana", Constantes.CAT_SUPERIOR, "Beige",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda pantalonGrueso = crearPrendaCompleta(3, "Pantalón grueso", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda abrigoNoLluvia = crearPrendaCompleta(4, "Abrigo de paño", Constantes.CAT_ABRIGO, "Gris",
                "TODO_EL_AÑO", "CASUAL", 3, false);
        Prenda gabardinaLluvia = crearPrendaCompleta(5, "Gabardina impermeable", Constantes.CAT_ABRIGO, "Beige",
                "TODO_EL_AÑO", "CASUAL", 3, true);
        Prenda tenisNoLluvia = crearPrendaCompleta(6, "Tenis de tela", Constantes.CAT_CALZADO, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda botinesLluvia = crearPrendaCompleta(7, "Botines impermeables", Constantes.CAT_CALZADO, "Negro",
                "TODO_EL_AÑO", "CASUAL", 2, true);

        List<Outfit> outfits = generador.generar(
                Arrays.asList(playeraLigera, sueterAbrigo, pantalonGrueso,
                        abrigoNoLluvia, gabardinaLluvia, tenisNoLluvia, botinesLluvia),
                frioLluvia,
                Collections.emptyList(),
                Collections.emptyList(),
                usuario);

        assertFalse(outfits.isEmpty());
        for (Outfit o : outfits) {
            PiezaOutfit sup = o.getPieza(Constantes.ROL_SUPERIOR);
            PiezaOutfit capa = o.getPieza(Constantes.ROL_CAPA);
            PiezaOutfit calzado = o.getPieza(Constantes.ROL_CALZADO);

            assertNotNull("En frío y lluvia la capa es obligatoria", capa);
            assertEquals(2, sup.getPrendaId());      // abrigo >= 2
            assertEquals(5, capa.getPrendaId());     // abrigo apto para lluvia
            assertEquals(7, calzado.getPrendaId());  // calzado apto para lluvia
            assertTrue(o.getRazon().toLowerCase(Locale.ROOT).contains("lluvia"));
        }
    }

    @Test
    public void generar_sinClima_generaPorTemporadaYLoAclaraEnRazon() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);

        Prenda sup = crearPrendaCompleta(1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda inf = crearPrendaCompleta(2, "Jeans azul", Constantes.CAT_INFERIOR, "Celeste",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda cal = crearPrendaCompleta(3, "Tenis blancos", Constantes.CAT_CALZADO, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);

        List<Outfit> outfits = generador.generar(
                Arrays.asList(sup, inf, cal),
                null,
                Collections.emptyList(),
                Collections.emptyList(),
                usuario);

        assertEquals(1, outfits.size());
        Outfit outfit = outfits.get(0);
        assertEquals(0, outfit.getClimaId());
        assertNotNull(outfit.getRazon());
        String razonLower = outfit.getRazon().toLowerCase(Locale.ROOT);
        assertTrue("Debe avisar que se generó sin datos de clima",
                razonLower.contains("sin datos de clima"));
        assertTrue("Debe aclarar que usa la temporada actual",
                razonLower.contains("temporada"));
    }

    @Test
    public void generar_conPrendaFijaYClimaCaluroso_incluyePrendaFijaYSinCapa() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);
        Clima calor = crearClima(30, 28.0, 0.0);

        Prenda fija = crearPrendaCompleta(1, "Camisa lino salvia", Constantes.CAT_SUPERIOR, "Salvia",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda otraSup = crearPrendaCompleta(2, "Playera blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda infLigero = crearPrendaCompleta(3, "Pantalón lino beige", Constantes.CAT_INFERIOR, "Beige",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda abrigo = crearPrendaCompleta(4, "Chaqueta ligera", Constantes.CAT_ABRIGO, "Gris",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda calzado = crearPrendaCompleta(5, "Tenis blancos", Constantes.CAT_CALZADO, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);

        List<Outfit> outfits = generador.generar(
                Arrays.asList(fija, otraSup, infLigero, abrigo, calzado),
                calor,
                Collections.emptyList(),
                Collections.emptyList(),
                usuario,
                fija);

        assertEquals(1, outfits.size());
        assertEquals(1, outfits.get(0).getPieza(Constantes.ROL_SUPERIOR).getPrendaId());
        assertNull("Con más de 22 °C y sin lluvia no debe llevar capa",
                outfits.get(0).getPieza(Constantes.ROL_CAPA));
    }

    @Test
    public void generar_empatePuntuacion_priorizaPrendaMasReciente() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);
        Clima templado = crearClima(1, 19.0, 0.0);

        Prenda supVieja = crearPrendaCompleta(1, "Camisa blanca vieja", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        supVieja.setFechaRegistro(1_000L);

        Prenda supNueva = crearPrendaCompleta(20, "Camisa blanca nueva", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        supNueva.setFechaRegistro(5_000L);

        Prenda inf = crearPrendaCompleta(2, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda cal = crearPrendaCompleta(3, "Tenis blancos", Constantes.CAT_CALZADO, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);

        List<Outfit> outfits = generador.generar(
                Arrays.asList(supVieja, supNueva, inf, cal),
                templado,
                Collections.emptyList(),
                Collections.emptyList(),
                usuario);

        assertEquals(2, outfits.size());
        assertEquals("En empate debe priorizar la prenda más reciente",
                20, outfits.get(0).getPieza(Constantes.ROL_SUPERIOR).getPrendaId());
    }

    @Test
    public void esCompatibleConContexto_validaFiltrosDuros() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);
        Clima lluvia = crearClima(1, 18.0, 0.8);
        Evento formal = crearEvento(1, "Presentación", Constantes.CODIGO_FORMAL, false);
        List<Preferencia> prefs = Collections.singletonList(
                new Preferencia(1, Constantes.PREF_EVITAR, "Estampado animal"));

        Prenda valida = crearPrendaCompleta(1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "FORMAL", 1, false);
        Prenda deportiva = crearPrendaCompleta(2, "Playera deportiva", Constantes.CAT_SUPERIOR, "Negro",
                "TODO_EL_AÑO", "DEPORTE", 1, false);
        Prenda calzadoNoLluvia = crearPrendaCompleta(3, "Mocasines gamuza", Constantes.CAT_CALZADO, "Café",
                "TODO_EL_AÑO", "FORMAL", 1, false);
        Prenda evitada = crearPrendaCompleta(4, "Blusa estampado animal", Constantes.CAT_SUPERIOR, "Beige",
                "TODO_EL_AÑO", "FORMAL", 1, false);

        assertTrue(generador.esCompatibleConContexto(valida, lluvia, Collections.singletonList(formal), prefs, usuario));
        assertFalse(generador.esCompatibleConContexto(deportiva, lluvia, Collections.singletonList(formal), prefs, usuario));
        assertFalse(generador.esCompatibleConContexto(calzadoNoLluvia, lluvia, Collections.singletonList(formal), prefs, usuario));
        assertFalse(generador.esCompatibleConContexto(evitada, lluvia, Collections.singletonList(formal), prefs, usuario));
    }

    @Test
    public void generar_calorEnInvierno_usaTemporadaCalidaYRespaldoSiNoHayInferiorLigero() {
        Usuario usuario = crearUsuario(1, Constantes.SENS_NORMAL);
        Clima calor = crearClima(1, 24.0, 0.0);
        Evento formal = crearEvento(1, "Presentación", Constantes.CODIGO_FORMAL, false);

        java.util.Calendar dic = java.util.Calendar.getInstance();
        dic.set(2026, java.util.Calendar.DECEMBER, 3, 14, 0, 0);
        long fechaDiciembre = dic.getTimeInMillis();

        Prenda camisa = crearPrendaCompleta(1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "PRIMAVERA,VERANO", "CASUAL,FORMAL", 1, false);
        Prenda pantalonVestir = crearPrendaCompleta(2, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "FORMAL", 2, false);
        Prenda mocasines = crearPrendaCompleta(3, "Mocasines cafés", Constantes.CAT_CALZADO, "Café",
                "TODO_EL_AÑO", "FORMAL", 1, false);

        List<Outfit> outfits = generador.generar(
                Arrays.asList(camisa, pantalonVestir, mocasines),
                calor,
                Collections.singletonList(formal),
                Collections.emptyList(),
                usuario,
                null,
                fechaDiciembre);

        assertFalse("Debe generar outfits aun en tarde calurosa de diciembre con pantalón abrigo 2",
                outfits.isEmpty());
        assertEquals(2, outfits.get(0).getPieza(Constantes.ROL_INFERIOR).getPrendaId());
        assertTrue(outfits.get(0).getRazon().toLowerCase(Locale.ROOT).contains("flexibilizó"));
    }

    @Test
    public void seleccionarEventoPrincipal_ignoraPasadosYEligeActualOProximo() {
        long hora = 60L * 60 * 1000;
        long base = 1_700_000_000_000L; // 00:00 relativo
        long ahora = base + 15 * hora;  // 15:00

        Evento pasadoFormal = crearEvento(1, "Junta pasada", Constantes.CODIGO_FORMAL, false);
        pasadoFormal.setInicio(base + 10 * hora);
        pasadoFormal.setFin(base + 11 * hora);

        Evento enCursoCasual = crearEvento(2, "Comida en curso", Constantes.CODIGO_CASUAL, false);
        enCursoCasual.setInicio(base + 14 * hora);
        enCursoCasual.setFin(base + 16 * hora);

        Evento proximoSmart = crearEvento(3, "Junta tarde", Constantes.CODIGO_SMART, false);
        proximoSmart.setInicio(base + 17 * hora);
        proximoSmart.setFin(base + 18 * hora);

        Evento lejanoFormal = crearEvento(4, "Gala noche", Constantes.CODIGO_FORMAL, false);
        lejanoFormal.setInicio(base + 21 * hora);
        lejanoFormal.setFin(base + 23 * hora);

        // Con evento en curso -> elige el actual (2) sobre el pasado formal (1) y los futuros
        Evento conActual = GeneradorOutfits.seleccionarEventoPrincipal(
                Arrays.asList(pasadoFormal, enCursoCasual, proximoSmart, lejanoFormal), ahora);
        assertNotNull(conActual);
        assertEquals(2, conActual.getId());

        // Sin evento en curso -> ignora pasado (1) y elige el más próximo (3) antes que el lejano (4)
        Evento soloFuturos = GeneradorOutfits.seleccionarEventoPrincipal(
                Arrays.asList(pasadoFormal, proximoSmart, lejanoFormal), ahora);
        assertNotNull(soloFuturos);
        assertEquals(3, soloFuturos.getId());

        // Si todos ya pasaron -> null
        Evento todosPasados = GeneradorOutfits.seleccionarEventoPrincipal(
                Collections.singletonList(pasadoFormal), ahora);
        assertNull(todosPasados);
    }

    // =====================================================================
    // Pruebas de alternativas(...)
    // =====================================================================

    @Test
    public void alternativas_excluyePrendaActualYRespetaCriterios() {
        Clima templado = crearClima(1, 19.0, 0.1);
        Evento evento = crearEvento(1, "Día casual", Constantes.CODIGO_CASUAL, false);

        Prenda supActual = crearPrendaCompleta(1, "Suéter azul", Constantes.CAT_SUPERIOR, "Celeste",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda supFrescaNeutra = crearPrendaCompleta(2, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL,TRABAJO", 1, false);
        Prenda supFrescaColor = crearPrendaCompleta(3, "Playera roja", Constantes.CAT_SUPERIOR, "Rojo",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda supAbrigadaFormal = crearPrendaCompleta(4, "Suéter negro formal", Constantes.CAT_SUPERIOR, "Negro",
                "TODO_EL_AÑO", "CASUAL,TRABAJO,FORMAL", 3, false);
        Prenda infFijo = crearPrendaCompleta(5, "Pantalón marino", Constantes.CAT_INFERIOR, "Marino",
                "TODO_EL_AÑO", "CASUAL,TRABAJO", 2, false);
        Prenda calFijo = crearPrendaCompleta(6, "Tenis blancos", Constantes.CAT_CALZADO, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);

        Outfit outfit = new Outfit();
        outfit.setPiezas(Arrays.asList(
                piezaConPrenda(supActual, Constantes.ROL_SUPERIOR),
                piezaConPrenda(infFijo, Constantes.ROL_INFERIOR),
                piezaConPrenda(calFijo, Constantes.ROL_CALZADO)));

        List<Prenda> catalogo = Arrays.asList(
                supActual, supFrescaNeutra, supFrescaColor, supAbrigadaFormal, infFijo, calFijo);

        // MAS_FRESCO: abrigo < 2 -> solo ids 2 y 3 (excluye actual 1 y abrigada 4)
        List<Prenda> masFrescas = generador.alternativas(
                outfit, Constantes.ROL_SUPERIOR, Constantes.CRITERIO_MAS_FRESCO,
                catalogo, templado, evento);
        assertEquals(2, masFrescas.size());
        assertFalse(contieneId(masFrescas, 1));
        assertFalse(contieneId(masFrescas, 4));
        assertEquals(2, masFrescas.get(0).getId()); // blanco neutro mejor afinidad que rojo

        // MAS_ABRIGADO: abrigo > 2 -> solo id 4
        List<Prenda> masAbrigadas = generador.alternativas(
                outfit, Constantes.ROL_SUPERIOR, Constantes.CRITERIO_MAS_ABRIGADO,
                catalogo, templado, evento);
        assertEquals(1, masAbrigadas.size());
        assertEquals(4, masAbrigadas.get(0).getId());

        // NEUTROS: solo colores neutros (ids 2 y 4; excluye rojo 3 y actual 1)
        List<Prenda> neutras = generador.alternativas(
                outfit, Constantes.ROL_SUPERIOR, GeneradorOutfits.CRITERIO_NEUTROS,
                catalogo, templado, evento);
        assertEquals(2, neutras.size());
        assertTrue(contieneId(neutras, 2));
        assertTrue(contieneId(neutras, 4));
        assertFalse(contieneId(neutras, 3));

        // MAS_FORMAL: mayor formalidad que CASUAL -> ids 2 (TRABAJO) y 4 (FORMAL), primero 4
        List<Prenda> masFormales = generador.alternativas(
                outfit, Constantes.ROL_SUPERIOR, Constantes.CRITERIO_MAS_FORMAL,
                catalogo, templado, evento);
        assertEquals(2, masFormales.size());
        assertEquals(4, masFormales.get(0).getId());
        assertEquals(2, masFormales.get(1).getId());
    }

    @Test
    public void alternativas_conLluvia_reaplicaFiltroImpermeableParaCalzado() {
        Clima lluvia = crearClima(2, 17.0, 0.8);

        Prenda sup = crearPrendaCompleta(1, "Camisa blanca", Constantes.CAT_SUPERIOR, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda inf = crearPrendaCompleta(2, "Jeans azul", Constantes.CAT_INFERIOR, "Celeste",
                "TODO_EL_AÑO", "CASUAL", 2, false);
        Prenda calActual = crearPrendaCompleta(3, "Botines cafés", Constantes.CAT_CALZADO, "Café",
                "TODO_EL_AÑO", "CASUAL", 2, true);
        Prenda tenisSinLluvia = crearPrendaCompleta(4, "Tenis tela", Constantes.CAT_CALZADO, "Blanco",
                "TODO_EL_AÑO", "CASUAL", 1, false);
        Prenda botinesLluvia = crearPrendaCompleta(5, "Botines negros", Constantes.CAT_CALZADO, "Negro",
                "TODO_EL_AÑO", "CASUAL", 2, true);

        Outfit outfit = new Outfit();
        outfit.setPiezas(Arrays.asList(
                piezaConPrenda(sup, Constantes.ROL_SUPERIOR),
                piezaConPrenda(inf, Constantes.ROL_INFERIOR),
                piezaConPrenda(calActual, Constantes.ROL_CALZADO)));

        List<Prenda> resultado = generador.alternativas(
                outfit, Constantes.ROL_CALZADO, Constantes.CRITERIO_MISMO_ESTILO,
                Arrays.asList(sup, inf, calActual, tenisSinLluvia, botinesLluvia),
                lluvia, null);

        assertEquals(1, resultado.size());
        assertEquals(5, resultado.get(0).getId());
    }

    // =====================================================================
    // Builders de prueba
    // =====================================================================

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

    private static Prenda crearPrendaCompleta(long id, String nombre, String categoria, String color,
                                              String temporadas, String ocasiones,
                                              int nivelAbrigo, boolean aptaLluvia) {
        Prenda p = crearPrenda(id, nombre, categoria, color, temporadas, ocasiones, Constantes.PRENDA_DISPONIBLE);
        p.setNivelAbrigo(nivelAbrigo);
        p.setAptaLluvia(aptaLluvia);
        return p;
    }

    private static Usuario crearUsuario(long id, String sensibilidad) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNombre("Usuario Test");
        u.setSensibilidad(sensibilidad);
        u.setUsarClima(true);
        u.setUsarAgenda(true);
        u.setAprender(true);
        return u;
    }

    private static Clima crearClima(long id, double temperatura, double probLluvia) {
        Clima c = new Clima();
        c.setId(id);
        c.setCiudad("Guadalajara");
        c.setTemperatura(temperatura);
        c.setProbLluvia(probLluvia);
        return c;
    }

    private static Evento crearEvento(long id, String titulo, String codigo, boolean aireLibre) {
        Evento e = new Evento();
        e.setId(id);
        e.setTitulo(titulo);
        e.setCodigo(codigo);
        e.setAireLibre(aireLibre);
        e.setEstado(Constantes.EVENTO_ACTIVO);
        return e;
    }

    private static PiezaOutfit piezaConPrenda(Prenda prenda, String rol) {
        PiezaOutfit pieza = new PiezaOutfit(prenda.getId(), rol);
        pieza.setPrenda(prenda);
        return pieza;
    }

    private static boolean contieneId(List<Prenda> prendas, long id) {
        for (Prenda p : prendas) {
            if (p.getId() == id) return true;
        }
        return false;
    }
}
