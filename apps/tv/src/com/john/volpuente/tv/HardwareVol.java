package com.john.volpuente.tv;

import android.util.Log;
import java.lang.reflect.Method;

/**
 * Empuja el nivel al hardware sin esperar al servicio de audio de CVTE (VnAudioService), que lo copia de los ajustes de
 * Android unos 500 ms después de cada cambio. Usa la misma biblioteca que CecTeclas: TvMwManager.getInstance().getAudio().setVolume(canal, nivel)
 * (canal 0 = altavoz; el índice de Android y el de TvMw comparten escala 0-100). Medido: 4 ms contra ~530 ms.
 * Si algo falla, no hace nada: Android y CVTE siguen aplicando el nivel por su camino normal.
 */
final class HardwareVol {
    private static final String TAG = "VolPuente";
    private static Object audio;
    private static Method poner;
    private static long reintentar;  // tras un fallo, reintenta a los 5 s (antes quedaba roto hasta reiniciar)

    private HardwareVol() {}

    private static synchronized boolean listo() {
        if (android.os.SystemClock.elapsedRealtime() < reintentar) return false;
        if (audio != null && poner != null) return true;
        try {
            Class<?> g = Class.forName("com.huanglong.android.tvapi.TvMwManager");
            Object m = g.getMethod("getInstance").invoke(null);
            audio = g.getMethod("getAudio").invoke(m);
            poner = audio.getClass().getMethod("setVolume", int.class, int.class);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "Volumen directo al hardware no disponible", e);
            reintentar = android.os.SystemClock.elapsedRealtime() + 5000;
            return false;
        }
    }

    /** Devuelve true si el chip aceptó el nivel. */
    static boolean altavoz(int nivel) {
        if (!listo()) return false;
        try {
            Object r = poner.invoke(audio, 0, nivel);
            return r instanceof Integer && (Integer) r == 0;
        } catch (Throwable e) {
            Log.w(TAG, "setVolume directo falló: " + e, e.getCause());
            synchronized (HardwareVol.class) { audio = null; poner = null; }   // reintenta con una conexión nueva la próxima vez
            return false;
        }
    }
}
