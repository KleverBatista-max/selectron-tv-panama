package com.john.volpuente.tv;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.provider.Settings;
import android.util.Log;
import com.john.volpuente.Inicio;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Conserva los servicios ajenos y vuelve a enlazar Teclas tras una actualización. */
final class Accesibilidad extends ContentObserver {
    private static final String LISTA = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES;
    private static final String ACTIVA = Settings.Secure.ACCESSIBILITY_ENABLED;
    private final ScheduledExecutorService cola;
    private final ContentResolver ajustes;
    private final ComponentName teclas;
    private volatile boolean detenido;

    Accesibilidad(Context contexto, ScheduledExecutorService cola) {
        super(null);
        this.cola = cola;
        ajustes = contexto.getContentResolver();
        teclas = new ComponentName(contexto, Teclas.class);
    }

    void iniciar() {
        cola.scheduleWithFixedDelay(this::verificar, 0, 15, TimeUnit.SECONDS);
        Inicio.intentar("Observador de servicios", () ->
                ajustes.registerContentObserver(Settings.Secure.getUriFor(LISTA), false, this));
        Inicio.intentar("Observador de accesibilidad", () ->
                ajustes.registerContentObserver(Settings.Secure.getUriFor(ACTIVA), false, this));
    }

    @Override public void onChange(boolean propio) {
        if (!cola.isShutdown()) cola.execute(this::verificar);
    }

    private boolean contiene(String lista) {
        if (lista == null) return false;
        for (String nombre : lista.split(":")) {
            if (teclas.equals(ComponentName.unflattenFromString(nombre))) return true;
        }
        return false;
    }

    private void verificar() {
        if (detenido) return;
        try {
            String lista = Settings.Secure.getString(ajustes, LISTA);
            if (lista == null) lista = "";
            if (!contiene(lista)) {
                String nueva = (lista.isEmpty() ? "" : lista + ":") + teclas.flattenToShortString();
                if (!Settings.Secure.putString(ajustes, LISTA, nueva)
                        || !contiene(Settings.Secure.getString(ajustes, LISTA))) {
                    Log.w("VolPuente", "No se pudo habilitar Teclas");
                    return;
                }
                Log.i("VolPuente", "Teclas reactivada");
            }
            if (Settings.Secure.getInt(ajustes, ACTIVA, 0) != 1) {
                if (!Settings.Secure.putInt(ajustes, ACTIVA, 1)
                        || Settings.Secure.getInt(ajustes, ACTIVA, 0) != 1) {
                    Log.w("VolPuente", "Accesibilidad sigue apagada");
                }
            }
        } catch (RuntimeException e) {
            Log.w("VolPuente", "No se pudo activar Teclas. Revisa WRITE_SECURE_SETTINGS", e);
        }
    }

    void detener() {
        detenido = true;
        ajustes.unregisterContentObserver(this);
    }
}
