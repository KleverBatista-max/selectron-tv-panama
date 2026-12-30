package com.john.volpuente.fire;

import com.john.volpuente.Trama;
import java.security.SecureRandom;
import java.util.ArrayDeque;

/** FIFO común a ambos transportes. El cliente la usa bajo un único cerrojo, sin E/S dentro. */
final class Buzon {
    static final class Orden {
        final long id, vence;
        final char codigo;
        long enviado;
        boolean requiereAcuse;

        Orden(long id, char codigo, long ahora) {
            this.id = id;
            this.codigo = codigo;
            vence = ahora + Trama.vida(codigo);
        }

        boolean entrada() { return codigo == 'H' || codigo == 'I'; }
    }

    private final ArrayDeque<Orden> cola = new ArrayDeque<>();
    private final long origen;
    private long secuencia;

    Buzon() {
        SecureRandom azar = new SecureRandom();
        origen = azar.nextLong() | 1;
        secuencia = azar.nextInt(65536);
    }

    boolean agregar(char codigo, long ahora) {
        primera(ahora);
        Orden nueva = new Orden(++secuencia, codigo, ahora);
        if (nueva.entrada()) cola.removeIf(Orden::entrada);
        else {
            int volumen = 0;
            for (Orden orden : cola) if (!orden.entrada()) volumen++;
            if (volumen >= 8) return false;
        }
        cola.addLast(nueva);
        return true;
    }

    Orden primera(long ahora) {
        // Una entrada puede vivir más que las teclas que tiene detrás.
        cola.removeIf(orden -> ahora >= orden.vence);
        return cola.peekFirst();
    }

    Trama trama(Orden orden, char tipo, long reto, long ahora) {
        return new Trama(tipo, reto, origen, orden.id, orden.codigo, (int) (orden.vence - ahora));
    }

    Trama ping(long reto) { return new Trama('P', reto, origen, 0, 'P', 0); }

    boolean confirmar(Orden orden, Trama respuesta, long reto, long ahora) {
        if (orden == null || primera(ahora) != orden
                || !respuesta.acusa(trama(orden, 'O', reto, ahora))) return false;
        cola.removeFirst();
        return true;
    }

    void enviadoClasico(Orden orden) {
        if (cola.peekFirst() == orden) cola.removeFirst();
    }

    void limpiar() { cola.clear(); }
}
