package com.john.volpuente.tv;

/** Ley de John: si la PS5 se apaga estando en HDMI 3, el TV se apaga solo a los segundos, SIN cambiar de entrada.
 *  El Fire se adelanta por CEC (toma la entrada ~6 s después de perderse la señal), así que no basta mirar HDMI 3:
 *  se detecta «señal estable -> se pierde la señal -> los 5 V del puerto de la PS5 se apagan». Salir con Home
 *  (la PS5 sigue encendida) pasa directo a otra entrada sin perder la señal y NO cuenta. */
final class Ps5Apagada {
    static final long VENTANA_PERDIDA = 3000;   // la pérdida debe empezar poco después de la última señal estable
    static final long VIGENCIA = 30000;         // tiempo máximo para ver caer los 5 V
    static final long CONFIRMA_5V = 3000;       // 5 V apagados de forma sostenida antes de dormir
    private long ultimaEstable = -1, posible = -1, sin5v = -1;

    void reiniciar() { ultimaEstable = posible = sin5v = -1; }

    /** estable: HDMI 3 con señal estable; perdida: sin señal o renegociando; v5: puerto de la PS5 con 5 V. true = dormir ya. */
    boolean muestra(boolean estable, boolean perdida, boolean v5, long ahora) {
        if (estable) { ultimaEstable = ahora; posible = sin5v = -1; return false; }
        if (posible < 0 && perdida && ultimaEstable >= 0 && ahora - ultimaEstable <= VENTANA_PERDIDA) posible = ahora;
        if (posible < 0) return false;
        if (ahora - posible > VIGENCIA) { reiniciar(); return false; }
        if (v5) { sin5v = -1; return false; }
        if (sin5v < 0) sin5v = ahora;
        if (ahora - sin5v >= CONFIRMA_5V) { reiniciar(); return true; }
        return false;
    }
}
