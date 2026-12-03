package com.example.armariointeligente.utils;

import com.example.armariointeligente.models.Evento;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 * Pruebas de {@link TarjetasContexto#elegirEvento}: qué evento se muestra en la tarjeta de agenda.
 * Integrante 3. Correr: ./gradlew testDebugUnitTest
 */
public class TarjetasContextoTest {

    private static final long HORA = 60 * 60 * 1000L;
    private static final long HOY = 1_796_200_000_000L; // un día cualquiera; solo importan las horas

    /** Evento de hoy de {@code desde} a {@code hasta} horas (hasta = 0: sin hora de fin). */
    private static Evento evento(String titulo, int desde, int hasta) {
        Evento e = new Evento();
        e.setTitulo(titulo);
        e.setInicio(HOY + desde * HORA);
        e.setFin(hasta > 0 ? HOY + hasta * HORA : 0);
        return e;
    }

    private final Evento clase = evento("Clase", 8, 10);
    private final Evento junta = evento("Junta", 12, 13);
    private final Evento partido = evento("Partido", 17, 19);
    private final List<Evento> dia = Arrays.asList(clase, junta, partido);

    @Test
    public void sinEventos_devuelveNull() {
        assertNull(TarjetasContexto.elegirEvento(new ArrayList<>(), HOY));
    }

    @Test
    public void antesDeTodo_muestraElPrimero() {
        assertEquals("Clase", TarjetasContexto.elegirEvento(dia, HOY + 7 * HORA).getTitulo());
    }

    @Test
    public void duranteUnEvento_loSigueMostrando() {
        // 9:00: la clase (8 a 10) todavía no termina
        assertEquals("Clase", TarjetasContexto.elegirEvento(dia, HOY + 9 * HORA).getTitulo());
    }

    @Test
    public void entreEventos_muestraElProximo() {
        assertEquals("Junta", TarjetasContexto.elegirEvento(dia, HOY + 11 * HORA).getTitulo());
        assertEquals("Partido", TarjetasContexto.elegirEvento(dia, HOY + 14 * HORA).getTitulo());
    }

    @Test
    public void todosTerminaron_muestraElUltimoDelDia() {
        assertEquals("Partido", TarjetasContexto.elegirEvento(dia, HOY + 23 * HORA).getTitulo());
    }

    @Test
    public void elOrdenDeLaListaNoImporta() {
        List<Evento> desordenada = Arrays.asList(partido, clase, junta);
        assertEquals("Junta", TarjetasContexto.elegirEvento(desordenada, HOY + 11 * HORA).getTitulo());
    }

    @Test
    public void sinHoraDeFin_terminaAlEmpezar() {
        Evento cita = evento("Cita", 15, 0);
        List<Evento> lista = Arrays.asList(cita, partido);
        // 15:30: la cita (sin fin) ya "pasó", así que el próximo es el partido
        assertEquals("Partido", TarjetasContexto.elegirEvento(lista, HOY + 15 * HORA + HORA / 2).getTitulo());
    }
}
