package com.john.volpuente.tv;

/** Regla de John (26 dic 2026): si el Fire se duerme mientras el TV muestra HDMI 1, el TV se apaga también, sin esperar
 *  la cuenta regresiva de «sin señal» de fábrica. Solo cuenta con el TV EN HDMI 1 (con la PS5 en HDMI 3 nunca actúa,
 *  aunque el Fire se duerma de fondo), después de haber visto señal estable del Fire en este encendido, y nunca mientras
 *  está abierto el menú propio del TV. Un corte corto (cambio de resolución, HDCP) no llega a ESPERA. */
final class FireApagado {
    enum Estado { OTRO, ESTABLE, NEGOCIANDO, SIN_SENAL }
    static final long ESPERA = 5000;   // sin señal sostenida antes de dormir
    /** La barrita de la entrada, al aparecer o quitarse, parece un menú por un instante (la ventana se revisa cada 1,5 s):
     *  eso bloquea el apagado en ese momento, pero solo un menú que dura MENU_REAL reinicia la cuenta. */
    static final long MENU_REAL = 2000;
    private long ultimaEstable = -1, sinDesde = -1, propiaDesde = -1;

    void reiniciar() { ultimaEstable = sinDesde = propiaDesde = -1; }

    /** estado: lo que dice el receptor del puerto del Fire (OTRO = no se está viendo HDMI 1); propia: menú del TV a la vista. */
    boolean muestra(Estado estado, boolean propia, long ahora) {
        if (estado == Estado.OTRO) { reiniciar(); return false; }
        if (!propia) propiaDesde = -1; else if (propiaDesde < 0) propiaDesde = ahora;
        if (estado == Estado.ESTABLE) { ultimaEstable = ahora; sinDesde = -1; return false; }
        if (estado != Estado.SIN_SENAL || ultimaEstable < 0) { sinDesde = -1; return false; }
        if (propia && ahora - propiaDesde >= MENU_REAL) { sinDesde = -1; return false; }
        if (sinDesde < 0) sinDesde = ahora;
        if (propia || ahora - sinDesde < ESPERA) return false;
        reiniciar();
        return true;
    }
}
