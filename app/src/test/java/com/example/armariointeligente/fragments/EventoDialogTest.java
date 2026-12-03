package com.example.armariointeligente.fragments;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;

/**
 * Pruebas de las conversiones de hora de {@link EventoDialog}.
 * Integrante 3. Correr: ./gradlew testDebugUnitTest
 */
public class EventoDialogTest {

    /** Jueves 3 de diciembre de 2026, 09:47:12.345 (un instante cualquiera de ese día). */
    private static long unJueves() {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, 3, 9, 47, 12);
        c.set(Calendar.MILLISECOND, 345);
        return c.getTimeInMillis();
    }

    @Test
    public void instante_usaElDiaYLaHoraElegida() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(EventoDialog.instante(unJueves(), 18 * 60 + 30));

        assertEquals(2026, c.get(Calendar.YEAR));
        assertEquals(Calendar.DECEMBER, c.get(Calendar.MONTH));
        assertEquals(3, c.get(Calendar.DAY_OF_MONTH));   // el mismo día que se estaba viendo
        assertEquals(18, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(30, c.get(Calendar.MINUTE));
        assertEquals(0, c.get(Calendar.SECOND));         // sin segundos sueltos de "ahora"
        assertEquals(0, c.get(Calendar.MILLISECOND));
    }

    @Test
    public void idaYVuelta_daLaMismaHora() {
        for (int minutos : new int[]{0, 8 * 60, 18 * 60 + 30, 23 * 60 + 59}) {
            long millis = EventoDialog.instante(unJueves(), minutos);
            assertEquals(minutos, EventoDialog.minutosDelDia(millis));
        }
    }

    @Test
    public void textoHora_siempreConDosDigitos() {
        assertEquals("00:00", EventoDialog.textoHora(0));
        assertEquals("08:05", EventoDialog.textoHora(8 * 60 + 5));
        assertEquals("18:30", EventoDialog.textoHora(18 * 60 + 30));
    }
}
