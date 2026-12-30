package com.john.volpuente.tv;

import android.content.Context;
import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.os.UserManager;
import android.provider.Settings;
import android.util.Log;
import com.john.volpuente.Provision;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Un solo escritor por proceso, incluso si Android vuelve a crear el servicio durante un commit. */
final class VolumenGuardado {
    private static final String NIVEL = "nivel", SILENCIO = "silencio";
    private static final ScheduledExecutorService DISCO = Executors.newSingleThreadScheduledExecutor(
            tarea -> new Thread(tarea, "JK-Disco"));
    private static VolumenGuardado instancia;
    private final SharedPreferences preferencias;
    private static final String COPIA = "jk_volumen_altavoz_v1";
    private final ContentResolver ajustes;
    private final Respaldo respaldo;
    private Volumen ultimo;
    private boolean escribiendo;

    static synchronized VolumenGuardado abrir(Context origen) {
        if (instancia != null) return instancia;
        Context dispositivo = origen.createDeviceProtectedStorageContext();
        if (!dispositivo.getSharedPreferences("volumen", Context.MODE_PRIVATE).contains(NIVEL)) {
            if (!origen.getSystemService(UserManager.class).isUserUnlocked()) return null;
            if (origen.getSharedPreferences("volumen", Context.MODE_PRIVATE).contains(NIVEL)
                    && !dispositivo.moveSharedPreferencesFrom(origen, "volumen")) {
                Log.w("VolPuente", "Se conserva el volumen en el almacenamiento anterior");
                dispositivo = origen;
            }
        }
        instancia = new VolumenGuardado(dispositivo);
        return instancia;
    }

    private VolumenGuardado(Context contexto) {
        ajustes = contexto.getContentResolver();
        byte[] clave = Provision.leer(contexto);
        respaldo = clave != null ? new Respaldo(clave) : null;
        preferencias = contexto.getSharedPreferences("volumen", Context.MODE_PRIVATE);
        try {
            int nivel = preferencias.getInt(NIVEL, -1);
            if (nivel >= 0) ultimo = new Volumen(nivel, preferencias.getBoolean(SILENCIO, false));
        } catch (ClassCastException e) {
            Log.w("VolPuente", "Preferencia de volumen ilegible", e);
        }
        if (respaldo == null) return;
        try {
            String texto = Settings.Secure.getString(ajustes, COPIA);
            if (ultimo == null) {
                ultimo = respaldo.leer(texto);
                if (ultimo != null) guardar(ultimo);
            } else if (!respaldo.codificar(ultimo).equals(texto)) {
                guardar(ultimo);
            }
        } catch (RuntimeException e) {
            Log.w("VolPuente", "Respaldo de volumen no disponible", e);
        }
    }

    synchronized Volumen leer() { return ultimo; }

    synchronized void guardar(Volumen objetivo) {
        ultimo = objetivo;
        if (!escribiendo) {
            escribiendo = true;
            DISCO.execute(() -> escribir(0));
        }
    }

    private void escribir(int intento) {
        Volumen copia = leer();
        boolean exito = false;
        try {
            exito = preferencias.edit().putInt(NIVEL, copia.nivel)
                    .putBoolean(SILENCIO, copia.silencio).commit();
            if (exito && respaldo != null && !Settings.Secure.putString(ajustes, COPIA,
                    respaldo.codificar(copia))) {
                Log.w("VolPuente", "No se pudo guardar la copia auxiliar del volumen");
            }
        } catch (RuntimeException e) {
            Log.w("VolPuente", "Error al guardar el volumen", e);
        }
        synchronized (this) {
            if (ultimo != copia) {
                DISCO.execute(() -> escribir(0));
            } else if (!exito && intento < 3) {
                DISCO.schedule(() -> escribir(intento + 1), 100L << intento, TimeUnit.MILLISECONDS);
            } else {
                escribiendo = false;
                if (!exito) Log.e("VolPuente", "No se pudo confirmar el volumen en disco");
            }
        }
    }
}
