package com.john.volpuente.tv;

import com.john.volpuente.Trama;
import java.security.SecureRandom;

/** Una sola orden en vuelo en la pareja. Cada consulta ya debe llevar un HMAC válido. */
final class RetoUdp {
    private final SecureRandom azar = new SecureRandom();
    private Trama pendiente;
    private long vence;

    Trama consultar(Trama peticion, long ahora) {
        if (peticion.tipo != 'C' || peticion.reto != 0 || !peticion.ordenValida()) return null;
        if (!peticion.corresponde(pendiente) || ahora >= vence) {
            vence = ahora + peticion.plazo;
            pendiente = new Trama('R', azar.nextLong(), peticion.origen, peticion.id,
                    peticion.codigo, peticion.plazo);
        }
        return pendiente;
    }

    Trama comprobar(Trama orden, long ahora) {
        if (orden.tipo != 'O' || !orden.ordenValida() || !orden.corresponde(pendiente)
                || ahora >= vence || orden.reto != pendiente.reto) return null;
        return new Trama('O', orden.reto, orden.origen, orden.id, orden.codigo,
                (int) Math.min(vence - ahora, orden.plazo));
    }
}
