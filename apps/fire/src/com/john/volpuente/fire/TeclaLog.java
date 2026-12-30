package com.john.volpuente.fire;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Filtra solo las pulsaciones de Fire OS y conserva el último evento al reabrir logcat. */
final class TeclaLog {
    static final String FILTRO =
            "Received Key name: (VOLUME_UP|VOLUME_DOWN|VOLUME_MUTE|MUTE|DPAD_UP|DPAD_DOWN|DPAD_LEFT|DPAD_RIGHT|DPAD_CENTER|BACK), code: [0-9]+, action: 0";
    private static final Pattern TECLA = Pattern.compile(FILTRO + "(?![0-9])");
    private static final Pattern HORA = Pattern.compile("^\\s*([0-9]+)\\.([0-9]{3})");
    private char anterior;
    private long ultima;
    private volatile int descartadas;
    private volatile long edadDescartada;

    String resumen() {
        return "Teclas descartadas por viejas=" + descartadas + ", última edad=" + edadDescartada + " ms";
    }

    /** ahora es el reloj transcurrido; reloj es la hora real, la misma base que logcat -v epoch. */
    char leer(String linea, long ahora, long reloj) {
        Matcher tecla = TECLA.matcher(linea);
        if (!tecla.find()) return 0;
        char codigo;
        switch (tecla.group(1)) {
            case "VOLUME_UP": codigo = 'U'; break;
            case "VOLUME_DOWN": codigo = 'D'; break;
            case "DPAD_UP": codigo = 'a'; break;
            case "DPAD_DOWN": codigo = 'b'; break;
            case "DPAD_LEFT": codigo = 'c'; break;
            case "DPAD_RIGHT": codigo = 'd'; break;
            case "DPAD_CENTER": codigo = 'e'; break;
            case "BACK": codigo = 'f'; break;
            default: codigo = 'M';
        }
        long hora = ahora;
        Matcher tiempo = HORA.matcher(linea);
        if (tiempo.find()) {
            long marca = Long.parseLong(tiempo.group(1)) * 1000 + Long.parseLong(tiempo.group(2));
            // No usar -v monotonic: logcat calcula su desfase al abrirse y, si el reloj se ajusta
            // después (arranque o cambio de red), todas las teclas nuevas parecen viejas.
            long edad = Math.abs(reloj - marca);
            if (edad >= 750) {
                descartadas++;
                edadDescartada = edad;
                return 0;
            }
            hora -= edad;
        }
        if (anterior == codigo && hora - ultima < 40) return 0;   // mismo toque repetido por el log
        anterior = codigo;
        ultima = hora;
        return codigo;
    }
}
