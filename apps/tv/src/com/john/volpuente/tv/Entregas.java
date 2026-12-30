package com.john.volpuente.tv;

import com.john.volpuente.Trama;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Una orden puede llegar por las dos vías mientras aún se procesa la primera copia. */
final class Entregas {
    interface Receptor {
        CompletableFuture<Character> recibir(char codigo, long hora, long vence);
    }

    private static class Historial extends LinkedHashMap<Long, CompletableFuture<Character>> {
        long mayor = -1;
        @Override protected boolean removeEldestEntry(Map.Entry<Long, CompletableFuture<Character>> e) {
            return size() > 64;
        }
    }

    private final LinkedHashMap<Long, Historial> inicios = new LinkedHashMap<>();
    private final Historial anterior = new Historial();
    private final Receptor receptor;

    Entregas(Receptor receptor) { this.receptor = receptor; }

    synchronized CompletableFuture<Character> aceptar(Trama orden, long ahora, boolean clasico) {
        if (!orden.ordenValida() || orden.tipo != 'O') return CompletableFuture.completedFuture('F');
        Historial historial = clasico ? anterior : inicios.computeIfAbsent(orden.origen, k -> new Historial());
        if (inicios.size() > 8) inicios.remove(inicios.keySet().iterator().next());
        CompletableFuture<Character> respuesta = historial.get(orden.id);
        if (respuesta != null) return respuesta;
        // El Fire nuevo envía en orden estricto. Una repetición ya expulsada tampoco se aplica.
        if (!clasico && orden.id <= historial.mayor) return CompletableFuture.completedFuture('F');
        historial.mayor = orden.id;
        // Descontar la espera en el Fire al emparejar con IR, sin comparar los relojes.
        long pulsacion = ahora - (Trama.vida(orden.codigo) - orden.plazo);
        respuesta = receptor.recibir(orden.codigo, pulsacion, ahora + orden.plazo);
        historial.put(orden.id, respuesta);
        return respuesta;
    }
}
