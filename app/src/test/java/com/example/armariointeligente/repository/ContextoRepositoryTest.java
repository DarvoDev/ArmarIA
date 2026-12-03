package com.example.armariointeligente.repository;

import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.utils.Constantes;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Pruebas de la detección de cambios de ContextoRepository (las reglas puras, sin SQLite ni red).
 * Integrante 3. Correr: ./gradlew testDebugUnitTest
 */
public class ContextoRepositoryTest {

    private static Clima clima(double temperatura, double lluvia) {
        Clima c = new Clima();
        c.setTemperatura(temperatura);
        c.setProbLluvia(lluvia);
        return c;
    }

    // ---------------------------------------------------------------------
    // cambioRelevante: ¿el clima cambió de forma que afecte a la ropa?
    // ---------------------------------------------------------------------

    @Test
    public void mismaCategoria_noEsCambio() {
        assertFalse(ContextoRepository.cambioRelevante(clima(18, 0), clima(19, 0), Constantes.SENS_NORMAL));
    }

    @Test
    public void cruzar15Grados_esCambio() {
        assertTrue(ContextoRepository.cambioRelevante(clima(16, 0), clima(13, 0), Constantes.SENS_NORMAL));
    }

    @Test
    public void lluviaQueCruza50_esCambio() {
        assertTrue(ContextoRepository.cambioRelevante(clima(18, 0.4), clima(18, 0.6), Constantes.SENS_NORMAL));
        assertFalse(ContextoRepository.cambioRelevante(clima(18, 0.2), clima(18, 0.4), Constantes.SENS_NORMAL));
    }

    @Test
    public void laSensibilidadCambiaElResultado() {
        // 19 → 17 °C: para un usuario normal sigue templado; un friolento lo siente 16 → 14 (frío)
        assertFalse(ContextoRepository.cambioRelevante(clima(19, 0), clima(17, 0), Constantes.SENS_NORMAL));
        assertTrue(ContextoRepository.cambioRelevante(clima(19, 0), clima(17, 0), Constantes.SENS_FRIOLENTO));
    }

    @Test
    public void sinClimaAntes_esCambio() {
        assertTrue(ContextoRepository.cambioRelevante(null, clima(18, 0), Constantes.SENS_NORMAL));
    }

    // ---------------------------------------------------------------------
    // cambioQueAfectaRopa: ¿el cambio de un evento obliga a revisar el outfit?
    // ---------------------------------------------------------------------

    private static Evento junta() {
        Evento e = new Evento();
        e.setTitulo("Junta de equipo");
        e.setUbicacion("Oficina centro");
        e.setInicio(1_000_000L);
        e.setFin(2_000_000L);
        e.setCodigo(Constantes.CODIGO_SMART);
        return e;
    }

    @Test
    public void soloTituloOLugar_noAfecta() {
        Evento despues = junta();
        despues.setTitulo("Junta del equipo");
        despues.setUbicacion("Sala 2");
        assertFalse(ContextoRepository.cambioQueAfectaRopa(junta(), despues));
    }

    @Test
    public void otraHora_afecta() {
        Evento despues = junta();
        despues.setInicio(1_500_000L);
        assertTrue(ContextoRepository.cambioQueAfectaRopa(junta(), despues));
    }

    @Test
    public void otroCodigoOAireLibre_afecta() {
        Evento formal = junta();
        formal.setCodigo(Constantes.CODIGO_FORMAL);
        assertTrue(ContextoRepository.cambioQueAfectaRopa(junta(), formal));

        Evento afuera = junta();
        afuera.setAireLibre(true);
        assertTrue(ContextoRepository.cambioQueAfectaRopa(junta(), afuera));
    }
}
