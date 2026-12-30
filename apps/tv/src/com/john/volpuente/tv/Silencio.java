package com.john.volpuente.tv;

import android.media.AudioManager;
import android.util.Log;
import java.lang.reflect.Method;

/**
 * Silencio real del televisor. CVTE no usa el mute del stream de música: su servicio
 * (cvte-api-service, HisiAudioReceiver) silencia con el mute MAESTRO de Android
 * (AudioManager.setMasterMute) y escucha MASTER_MUTE_CHANGED_ACTION. Con solo el mute del stream el
 * indicador marca silencio pero el audio de las entradas (HDMI) sigue sonando.
 */
final class Silencio {
    private static final String TAG = "VolPuente";
    private static Method esMaestro, ponerMaestro;
    private static boolean maestroDisponible = true;

    private Silencio() {}

    private static synchronized boolean preparar() {
        if (!maestroDisponible) return false;
        if (esMaestro != null && ponerMaestro != null) return true;
        try {
            esMaestro = AudioManager.class.getMethod("isMasterMute");
            ponerMaestro = AudioManager.class.getMethod("setMasterMute", boolean.class, int.class);
            return true;
        } catch (Throwable e) {
            Log.w(TAG, "Mute maestro no disponible por reflexión; se usa el del stream", e);
            maestroDisponible = false;
            return false;
        }
    }

    private static boolean maestro(AudioManager am) {
        if (!preparar()) return false;
        try { return (Boolean) esMaestro.invoke(am); } catch (Throwable e) { return false; }
    }

    /** Silenciado = mute maestro o mute del stream. */
    static boolean esta(AudioManager am) {
        return maestro(am) || am.isStreamMute(AudioManager.STREAM_MUSIC);
    }

    static void poner(AudioManager am, boolean silenciar) {
        boolean listo = false;
        if (preparar()) {
            try {
                ponerMaestro.invoke(am, silenciar, 0);
                listo = true;
            } catch (Throwable e) {
                Log.w(TAG, "setMasterMute rechazado: " + e, e.getCause());
            }
        }
        // El stream se mantiene igual, para que Android y el indicador digan lo mismo.
        if (am.isStreamMute(AudioManager.STREAM_MUSIC) != silenciar) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    silenciar ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
        }
        Log.i(TAG, "Silencio=" + silenciar + " maestro=" + (listo ? "aplicado" : "NO aplicado"));
    }

    static void alternar(AudioManager am) {
        poner(am, !esta(am));
    }
}
