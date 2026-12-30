package com.john.volpuente.tv;

import java.util.ArrayDeque;
import java.util.Iterator;

/** El mismo toque del Fire puede llegar por IR, por radio y por HDMI-CEC. Trabaja en un solo hilo. */
final class Pulsos {
    static final int IR = 1, RADIO = 2, CEC = 4;

    private static final class Pulso {
        final String orden;
        final long hora;
        final int primera;
        int vistas;

        Pulso(String orden, int via, long hora) {
            this.orden = orden;
            this.hora = hora;
            this.primera = via;
            this.vistas = via;
        }
    }

    private final ArrayDeque<Pulso> pendientes = new ArrayDeque<>();

    void limpiar() { pendientes.clear(); }

    // Solo el último intento puede fallar. Todas las operaciones ocurren en la cola de audio.
    void fallido() { pendientes.pollLast(); }

    boolean primero(String orden, boolean local, long hora) {
        return primero(orden, local ? IR : RADIO, hora);
    }

    boolean primero(String orden, int via, long hora) {
        Iterator<Pulso> it = pendientes.iterator();
        while (it.hasNext()) {
            Pulso otro = it.next();
            // Conserva las ventanas anteriores. Se empareja una sola copia de cada otra vía.
            if (hora - otro.hora > (otro.primera == IR ? 500 : 280)) {
                it.remove();
            } else if ((otro.vistas & via) == 0 && otro.orden.equals(orden)) {
                otro.vistas |= via;
                return false;
            }
        }
        pendientes.addLast(new Pulso(orden, via, hora));
        return true;
    }
}
