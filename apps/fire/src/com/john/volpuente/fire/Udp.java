package com.john.volpuente.fire;

import android.os.SystemClock;

import com.john.volpuente.Firma;
import com.john.volpuente.Trama;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongFunction;

/** Descubrimiento local firmado por orden. No se conserva la IP al cambiar de red. */
final class Udp {
    private final byte[] enviar, recibir;
    private volatile DatagramSocket activo;

    Udp(byte[] raiz) {
        enviar = Firma.derivar(raiz, "udp/fire");
        recibir = Firma.derivar(raiz, "udp/tv");
    }

    void cerrar() {
        DatagramSocket socket = activo;
        if (socket != null) socket.close();
    }

    void intentar(Trama consulta, long vence, BooleanSupplier pendiente,
            LongFunction<Trama> preparar, Consumer<Trama> confirmar) throws IOException {
        List<InetAddress> destinos = new ArrayList<>();
        for (NetworkInterface red : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!red.isUp() || !(red.getName().startsWith("wlan") || red.getName().startsWith("eth"))) continue;
            for (InterfaceAddress ip : red.getInterfaceAddresses()) {
                if (ip.getBroadcast() != null) destinos.add(ip.getBroadcast());
            }
        }
        if (destinos.isEmpty() || !pendiente.getAsBoolean()) return;
        try (DatagramSocket socket = new DatagramSocket()) {
            activo = socket;
            socket.setBroadcast(true);
            byte[] pregunta = consulta.codificar(enviar);
            for (InetAddress destino : destinos) {
                if (!pendiente.getAsBoolean()) return;
                socket.send(new DatagramPacket(pregunta, pregunta.length, destino, Trama.PUERTO));
            }
            long fin = Math.min(vence, SystemClock.elapsedRealtime() + 160);
            byte[] datos = new byte[Trama.TAMANO + 1];
            Trama orden = null;
            InetAddress tv = null;
            while (pendiente.getAsBoolean()) {
                long restante = fin - SystemClock.elapsedRealtime();
                if (restante <= 0) return;
                socket.setSoTimeout((int) restante);
                DatagramPacket respuesta = new DatagramPacket(datos, datos.length);
                socket.receive(respuesta);
                if (respuesta.getPort() != Trama.PUERTO || !pendiente.getAsBoolean()) continue;
                Trama t = Trama.decodificar(datos, respuesta.getLength(), recibir);
                if (t == null || !t.corresponde(consulta)) continue;
                if (orden == null && t.tipo == 'R') {
                    orden = preparar.apply(t.reto);
                    if (orden == null) return;
                    tv = respuesta.getAddress();
                    byte[] mando = orden.codificar(enviar);
                    if (!pendiente.getAsBoolean()) return;
                    socket.send(new DatagramPacket(mando, mando.length, tv, Trama.PUERTO));
                } else if (orden != null && tv.equals(respuesta.getAddress()) && t.acusa(orden)) {
                    confirmar.accept(t);
                    return;
                }
            }
        } catch (SocketTimeoutException e) {
            // La misma orden se podrá reintentar mientras siga vigente.
        } finally {
            activo = null;
        }
    }
}
