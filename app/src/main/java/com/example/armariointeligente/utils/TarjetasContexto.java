package com.example.armariointeligente.utils;

import android.app.Activity;
import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.example.armariointeligente.R;
import com.example.armariointeligente.logic.ReglasClima;
import com.example.armariointeligente.models.Clima;
import com.example.armariointeligente.models.Evento;
import com.example.armariointeligente.repository.ContextoRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * Pinta el contexto (clima y agenda) en las tarjetas de la pantalla. Dueño: Integrante 3.
 *
 * <p>Solo PINTA lo que recibe: no pide datos (eso es ContextoRepository). Así las tarjetas se
 * ven igual en todas las pantallas que las usan (contrato: Integrantes 1, 2 y 4).
 * Única excepción: {@link #cargarHeader}, un atajo de una línea para la pastilla del header.
 *
 * <p>Los textos están en {@code res/values/strings_contexto.xml}, no aquí.
 */
public final class TarjetasContexto {

    private TarjetasContexto() {
    }

    /** Un clima consultado hace más de esto se marca como viejo ("sin actualizar"). */
    private static final long CLIMA_VIEJO_MS = 3 * 60 * 60 * 1000L; // 3 horas

    // =====================================================================
    // Contrato: clima (lo usan 1, 2 y 4)
    // =====================================================================

    /**
     * Llena la tarjeta de clima (cardClima de activity_main).
     *
     * @param card         la tarjeta, o cualquier vista que la contenga.
     * @param clima        el clima a mostrar; null = "Sin datos del clima".
     * @param sensibilidad FRIOLENTO | NORMAL | CALUROSO del usuario (null = NORMAL). Cambia el
     *                     texto de impacto: 16 °C es "templado" para unos y "frío" para otros.
     */
    public static void pintarClima(View card, Clima clima, String sensibilidad) {
        if (card == null) return;
        Context ctx = card.getContext();

        ImageView imgClima = card.findViewById(R.id.imgClima);
        TextView txtResumen = card.findViewById(R.id.txtClimaResumen);
        TextView txtDetalle = card.findViewById(R.id.txtClimaDetalle);
        TextView txtImpacto = card.findViewById(R.id.txtImpactoClima);
        TextView txtActualizado = card.findViewById(R.id.txtClimaActualizado);

        if (clima == null) {
            ponerIcono(imgClima, R.drawable.ic_nube);
            ponerTexto(txtResumen, ctx.getString(R.string.contexto_clima_sin_datos));
            ponerTexto(txtDetalle, ctx.getString(R.string.contexto_clima_sin_datos_detalle));
            ocultar(txtImpacto);
            ocultar(txtActualizado);
            return;
        }

        // "18°C · Nublado"
        ponerIcono(imgClima, iconoCondicion(clima.getCondicion()));
        ponerTexto(txtResumen, ctx.getString(R.string.contexto_clima_resumen,
                redondear(clima.getTemperatura()),
                ctx.getString(textoCondicion(clima.getCondicion()))));

        // "Mín 13° · Máx 18° · Lluvia 0% · Viento 2 km/h"
        ponerTexto(txtDetalle, ctx.getString(R.string.contexto_clima_detalle,
                redondear(clima.getTempMin()),
                redondear(clima.getTempMax()),
                porcentaje(clima.getProbLluvia()),
                vientoKmh(clima.getViento())));

        // "18 °C → capa ligera opcional": las MISMAS reglas con las que decide el generador.
        ponerTexto(txtImpacto, ReglasClima.explicar(
                clima.getTemperatura(), clima.getProbLluvia(), sensibilidad));

        // "Actualizado hace 12 min · OpenWeatherMap", o en color de aviso si es viejo.
        String hace = FechaUtils.haceCuanto(clima.getFechaConsulta());
        boolean viejo = System.currentTimeMillis() - clima.getFechaConsulta() > CLIMA_VIEJO_MS;
        ponerTexto(txtActualizado, ctx.getString(
                viejo ? R.string.contexto_clima_viejo : R.string.contexto_clima_actualizado, hace));
        colorTexto(txtActualizado, viejo ? R.color.advertencia : R.color.texto_secundario);
    }

    /**
     * Llena la pastilla de clima del encabezado: "18°C · 0%".
     * Sirve para layout_header (txtClimaHeader: Historial, Guardarropa) y para la de Inicio
     * (txtClima de activity_main).
     *
     * @param header el include del header, o la vista raíz de la pantalla.
     * @param clima  null = "--°C".
     */
    public static void pintarHeader(View header, Clima clima) {
        if (header == null) return;
        TextView txt = header.findViewById(R.id.txtClimaHeader);
        if (txt == null) txt = header.findViewById(R.id.txtClima); // la de Inicio
        if (txt == null) return;
        Context ctx = header.getContext();

        if (clima == null) {
            ponerTexto(txt, ctx.getString(R.string.contexto_header_sin_datos));
        } else {
            ponerTexto(txt, ctx.getString(R.string.contexto_header_clima,
                    redondear(clima.getTemperatura()),
                    porcentaje(clima.getProbLluvia())));
        }
    }

    /**
     * Atajo para Historial y Guardarropa: pide el clima (cache-first) y llena la pastilla del
     * header en una línea. Es la ÚNICA función de esta clase que pide datos; existe para que
     * esas pantallas no tengan que manejar ContextoRepository solo por una pastilla.
     *
     * <p>Uso, en onResume: {@code TarjetasContexto.cargarHeader(this, usuarioId);}
     */
    public static void cargarHeader(Activity pantalla, long usuarioId) {
        View raiz = pantalla.findViewById(android.R.id.content);
        new ContextoRepository(pantalla).obtenerClima(usuarioId, new Callback<Clima>() {
            @Override
            public void onExito(Clima clima) {
                if (!pantalla.isDestroyed()) pintarHeader(raiz, clima);
            }

            @Override
            public void onError(String mensaje) { // sin ciudad o sin datos: "--°C"
                if (!pantalla.isDestroyed()) pintarHeader(raiz, null);
            }
        });
    }

    // =====================================================================
    // Contrato: agenda (lo usan 1, 2 y 4)
    // =====================================================================

    /**
     * Llena la tarjeta de agenda (cardAgenda de activity_main) con UN evento.
     *
     * @param evento null = "Sin eventos hoy".
     */
    public static void pintarAgenda(View card, Evento evento) {
        pintarAgenda(card, evento, 0);
    }

    /**
     * Versión con la lista del día (la que da ContextoRepository.eventosDelDia): elige el
     * próximo evento que no ha terminado y agrega "+N eventos más" con los demás.
     * Los CANCELADOS no se cuentan.
     */
    public static void pintarAgenda(View card, List<Evento> eventosHoy) {
        List<Evento> vigentes = new ArrayList<>();
        if (eventosHoy != null) {
            for (Evento e : eventosHoy) {
                if (!Constantes.EVENTO_CANCELADO.equals(e.getEstado())) vigentes.add(e);
            }
        }
        Evento elegido = elegirEvento(vigentes, System.currentTimeMillis());
        int otros = elegido == null ? 0 : vigentes.size() - 1;
        pintarAgenda(card, elegido, otros);
    }

    /**
     * El evento que más le importa al usuario AHORA: el primero (por hora de inicio) que todavía
     * no termina. Si todos ya terminaron, el último del día. null si la lista está vacía.
     *
     * <p>"Terminó" = pasó su hora de fin; si no tiene fin, su hora de inicio.
     * Función pura: recibe la hora actual como parámetro para poder probarla.
     */
    static Evento elegirEvento(List<Evento> eventos, long ahora) {
        Evento proximo = null; // el que no ha terminado y empieza antes
        Evento ultimo = null;  // el que empieza más tarde (respaldo)
        for (Evento e : eventos) {
            long termina = e.getFin() > 0 ? e.getFin() : e.getInicio();
            if (termina > ahora && (proximo == null || e.getInicio() < proximo.getInicio())) {
                proximo = e;
            }
            if (ultimo == null || e.getInicio() > ultimo.getInicio()) {
                ultimo = e;
            }
        }
        return proximo != null ? proximo : ultimo;
    }

    /**
     * Pinta un evento que ELIGIÓ QUIEN LLAMA, con "+N eventos más".
     *
     * <p>Para Inicio (Integrante 4): ahí la tarjeta debe mostrar el MISMO evento para el que se
     * generó el outfit (su eventoPrincipal, el más formal), no "el próximo". Si no, la tarjeta
     * diría "Junta · Smart casual" mientras el outfit es para la "Presentación · Formal".
     *
     * @param evento null = "Sin eventos hoy".
     * @param otros  cuántos eventos más (no cancelados) hay ese día; 0 = no se muestra.
     */
    public static void pintarAgenda(View card, Evento evento, int otros) {
        if (card == null) return;
        Context ctx = card.getContext();

        TextView txtTitulo = card.findViewById(R.id.txtEventoTitulo);
        TextView txtDetalle = card.findViewById(R.id.txtEventoDetalle);
        TextView txtCodigo = card.findViewById(R.id.txtEventoCodigo);

        if (evento == null) {
            ponerTexto(txtTitulo, ctx.getString(R.string.contexto_sin_eventos));
            ponerTexto(txtDetalle, ctx.getString(R.string.contexto_sin_eventos_detalle));
            colorTexto(txtDetalle, R.color.texto_secundario);
            ocultar(txtCodigo);
            return;
        }

        // "12:00 · Junta de equipo"
        ponerTexto(txtTitulo, ctx.getString(R.string.contexto_evento_titulo,
                FechaUtils.hora(evento.getInicio()), evento.getTitulo()));

        // "Oficina centro · Al aire libre · Horario cambiado · +2 eventos más"
        // (cada parte solo aparece si aplica)
        List<String> partes = new ArrayList<>();
        if (evento.getUbicacion() != null && !evento.getUbicacion().trim().isEmpty()) {
            partes.add(evento.getUbicacion().trim());
        }
        if (evento.isAireLibre()) {
            partes.add(ctx.getString(R.string.contexto_evento_aire_libre));
        }
        boolean modificado = Constantes.EVENTO_MODIFICADO.equals(evento.getEstado());
        if (modificado) {
            partes.add(ctx.getString(R.string.contexto_evento_modificado));
        }
        if (otros > 0) {
            partes.add(ctx.getResources().getQuantityString(
                    R.plurals.contexto_eventos_mas, otros, otros));
        }
        if (partes.isEmpty()) {
            ocultar(txtDetalle);
        } else {
            ponerTexto(txtDetalle, TextUtils.join(" · ", partes));
            colorTexto(txtDetalle, modificado ? R.color.advertencia : R.color.texto_secundario);
        }

        // Pastilla "Smart casual"
        ponerTexto(txtCodigo, ctx.getString(etiquetaCodigo(evento.getCodigo())));
    }

    // =====================================================================
    // Ayudantes de vistas: si una pantalla no tiene alguna vista, simplemente se salta
    // =====================================================================

    private static void ponerTexto(TextView tv, String texto) {
        if (tv == null) return;
        tv.setText(texto);
        tv.setVisibility(View.VISIBLE); // por si un pintado anterior la ocultó
    }

    private static void ponerIcono(ImageView img, @DrawableRes int icono) {
        if (img != null) img.setImageResource(icono);
    }

    private static void ocultar(View v) {
        if (v != null) v.setVisibility(View.GONE);
    }

    private static void colorTexto(TextView tv, int color) {
        if (tv != null) tv.setTextColor(ContextCompat.getColor(tv.getContext(), color));
    }

    private static int redondear(double valor) {
        return (int) Math.round(valor);
    }

    // =====================================================================
    // Tablas de traducción: dato técnico → texto e icono
    // =====================================================================

    /**
     * Texto de la condición. OpenWeatherMap manda un grupo en inglés en {@code weather[0].main}
     * (es lo que guarda {@code Clima.getCondicion()}). Lista oficial de grupos:
     * Clear, Clouds, Drizzle, Rain, Thunderstorm, Snow y los "de atmósfera"
     * (Mist, Fog, Haze, Smoke, Dust, Sand, Ash, Squall, Tornado).
     */
    @StringRes
    static int textoCondicion(String condicion) {
        if (condicion == null) return R.string.contexto_cond_otra;
        switch (condicion) {
            case "Clear":        return R.string.contexto_cond_despejado;
            case "Clouds":       return R.string.contexto_cond_nublado;
            case "Drizzle":      return R.string.contexto_cond_llovizna;
            case "Rain":         return R.string.contexto_cond_lluvia;
            case "Thunderstorm": return R.string.contexto_cond_tormenta;
            case "Snow":         return R.string.contexto_cond_nieve;
            case "Mist":
            case "Fog":
            case "Haze":
            case "Smoke":
            case "Dust":
            case "Sand":
            case "Ash":          return R.string.contexto_cond_neblina;
            default:             return R.string.contexto_cond_otra; // Squall, Tornado o algo nuevo
        }
    }

    /** Icono de la condición, con los que hay en res/drawable. */
    @DrawableRes
    static int iconoCondicion(String condicion) {
        if (condicion == null) return R.drawable.ic_nube;
        switch (condicion) {
            case "Clear":        return R.drawable.ic_sol;
            case "Drizzle":
            case "Rain":
            case "Thunderstorm": return R.drawable.ic_gota;
            case "Snow":         return R.drawable.ic_copo;
            case "Squall":
            case "Tornado":      return R.drawable.ic_viento;
            default:             return R.drawable.ic_nube; // Clouds y los de atmósfera (neblina)
        }
    }

    /**
     * Etiqueta del código de vestimenta. Un código desconocido se muestra como Casual.
     * Pública: la usa también EventoAdapter, para que la Agenda y la tarjeta de Inicio digan lo mismo.
     */
    @StringRes
    public static int etiquetaCodigo(String codigo) {
        if (codigo == null) return R.string.contexto_codigo_casual;
        switch (codigo) {
            case Constantes.CODIGO_SMART:   return R.string.contexto_codigo_smart;
            case Constantes.CODIGO_FORMAL:  return R.string.contexto_codigo_formal;
            case Constantes.CODIGO_DEPORTE: return R.string.contexto_codigo_deporte;
            case Constantes.CODIGO_FIESTA:  return R.string.contexto_codigo_fiesta;
            default:                        return R.string.contexto_codigo_casual;
        }
    }

    /** m/s (OpenWeatherMap con units=metric) → km/h, redondeado. 1 m/s = 3.6 km/h. */
    static int vientoKmh(double metrosPorSegundo) {
        return (int) Math.round(metrosPorSegundo * 3.6);
    }

    /** Probabilidad 0..1 → porcentaje entero 0..100. */
    static int porcentaje(double probabilidad) {
        return (int) Math.round(probabilidad * 100);
    }
}
