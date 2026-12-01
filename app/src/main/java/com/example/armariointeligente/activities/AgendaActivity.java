package com.example.armariointeligente.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.armariointeligente.R;

/**
 * Agenda del día.
 * Layout: activity_agenda.xml
 *
 * Pendiente (lógica):
 * - Cargar eventos del día en rvEventos (EventoAdapter).
 * - Cambiar de día (btnDiaAnterior / btnDiaSiguiente).
 * - Sincronizar con el servicio de calendario (btnSincronizarAgenda).
 * - fabNuevoEvento -> diálogo dialog_evento (crear / editar / eliminar).
 */
public class AgendaActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_agenda);
    }
}
