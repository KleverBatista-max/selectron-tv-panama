package com.john.volpuente.tv;

import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.List;

/** El XML de la instalación anterior corresponde al altavoz del Selectron. */
final class Altavoz implements Volumen.Canal {
    static final int MUSICA = AudioManager.STREAM_MUSIC;
    private static final AudioAttributes MEDIOS = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).build();
    private final AudioManager audio;

    Altavoz(AudioManager audio) { this.audio = audio; }

    public int minimo() { return audio.getStreamMinVolume(MUSICA); }
    public int maximo() { return audio.getStreamMaxVolume(MUSICA); }

    public Volumen leer() {
        return new Volumen(audio.getStreamVolume(MUSICA), Silencio.esta(audio));
    }

    public void fijar(int nivel) {
        audio.setStreamVolume(MUSICA, nivel, 0);
        if (!Silencio.esta(audio)) HardwareVol.altavoz(audio.getStreamVolume(MUSICA));
    }

    public void silenciar(boolean silencio) {
        Silencio.poner(audio, silencio);   // mute maestro de CVTE + stream (ver Silencio)
    }

    public boolean altavozRegulable() {
        if (audio.isVolumeFixed()) return false;
        if (Build.VERSION.SDK_INT >= 33) {
            // API pública desde 33. El SDK local de compilación es el 31.
            try {
                Method obtener = AudioManager.class.getMethod("getAudioDevicesForAttributes",
                        AudioAttributes.class);
                List<?> salidas = (List<?>) obtener.invoke(audio, MEDIOS);
                return salidas.size() == 1 && esAltavoz((AudioDeviceInfo) salidas.get(0));
            } catch (ReflectiveOperationException e) {
                Log.w("VolPuente", "No se pudo confirmar la salida de música", e);
                return false;
            }
        }
        AudioDeviceInfo[] salidas = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        return salidas.length == 1 && esAltavoz(salidas[0]);
    }

    private static boolean esAltavoz(AudioDeviceInfo salida) {
        return salida.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER;
    }

    void ajustar(String orden) {
        int direccion;
        switch (orden) {
            case "UP": direccion = AudioManager.ADJUST_RAISE; break;
            case "DOWN": direccion = AudioManager.ADJUST_LOWER; break;
            case "MUTE": Silencio.alternar(audio); return;
            default: throw new IllegalArgumentException("Tecla de audio desconocida");
        }
        audio.adjustStreamVolume(MUSICA, direccion, 0);
        // Sin esperar los ~500 ms del servicio de CVTE: el nivel nuevo va ya al chip (si hay silencio, no se toca).
        if (!Silencio.esta(audio)) HardwareVol.altavoz(audio.getStreamVolume(MUSICA));
    }
}
