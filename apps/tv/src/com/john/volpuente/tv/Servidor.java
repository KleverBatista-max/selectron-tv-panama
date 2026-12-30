package com.john.volpuente.tv;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.SystemClock;
import android.util.Log;

import com.john.volpuente.Clasico;
import com.john.volpuente.Firma;
import com.john.volpuente.Inicio;
import com.john.volpuente.Provision;
import com.john.volpuente.Radio;
import com.john.volpuente.Trama;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class Servidor extends Radio {
    private final ScheduledExecutorService latidos = Executors.newSingleThreadScheduledExecutor();
    private final Entregas entregas;
    private volatile DatagramSocket udp;
    private volatile Runnable comprobar;
    private volatile boolean pantallaPropia;

    void avisarPantalla(boolean propia) {
        pantallaPropia = propia;
        Runnable ping = comprobar;
        if (ping != null && conAcuses()) latidos.execute(ping);
    }
    private volatile long ciclo;
    private Thread escucha;
    private Context contexto;

    Servidor(Entregas.Receptor receptor) { entregas = new Entregas(receptor); }

    @Override public synchronized void iniciar(Context contexto) {
        if (escucha != null) return;
        this.contexto = contexto.getApplicationContext();
        super.iniciar(contexto);
        escucha = Inicio.interactivo("JK-UDP").newThread(this::escucharUdp);
        escucha.start();
    }

    @Override public synchronized void detener(Context contexto) {
        super.detener(contexto);
        latidos.shutdownNow();
        DatagramSocket socket = udp;
        if (socket != null) socket.close();
        terminar(escucha);
    }

    @Override protected void pantalla(boolean encendida) {
        if (!encendida) ciclo++;
        Runnable ping = comprobar;
        if (encendida && ping != null) latidos.execute(ping);
    }

    @Override protected void sesion(BluetoothAdapter adaptador) throws Exception {
        try (BluetoothServerSocket servidor =
                     adaptador.listenUsingInsecureRfcommWithServiceRecord("VolPuente", Clasico.CANAL)) {
            usar(servidor, 0);
            Inicio.marca("RFCOMM escuchando");
            try (BluetoothSocket cliente = servidor.accept()) {
                if (!vigente(servidor)) return;
                usar(cliente, 3000);
                atender(cliente);
            }
        }
    }

    private void responder(BluetoothSocket cliente, OutputStream salida, byte[] datos) throws IOException {
        synchronized (salida) { escribir(cliente, salida, datos); }
    }

    private void atender(BluetoothSocket cliente) throws Exception {
        byte[] clave = Provision.leer(contexto);
        byte[] recibir = clave == null ? null : Firma.derivar(clave, "bt/fire");
        byte[] enviar = clave == null ? null : Firma.derivar(clave, "bt/tv");
        OutputStream salida = cliente.getOutputStream();
        DataInputStream entrada = new DataInputStream(cliente.getInputStream());
        long reto = new SecureRandom().nextLong();
        responder(cliente, salida, Clasico.saludo(reto));
        Inicio.marca("RFCOMM conectado, esperando firma");
        class Latido implements Runnable {
            volatile boolean ampliado;
            long numero;
            @Override public void run() {
                if (!vigente(cliente)) return;
                try {
                    byte[] datos = ampliado
                            ? new Trama('P', reto, 0, ++numero, pantallaPropia ? 'T' : 'N', 0).codificar(enviar)
                            : Clasico.PING;
                    esperarRespuesta(cliente, 3000);
                    responder(cliente, salida, datos);
                } catch (IOException | RuntimeException e) {
                    cerrar(cliente);
                }
            }
        }
        Latido ping = new Latido();
        comprobar = ping;
        ScheduledFuture<?> tarea = latidos.scheduleWithFixedDelay(ping, 700, 4000, TimeUnit.MILLISECONDS);
        try {
            boolean ofrecido = false;
            while (vigente(cliente)) {
                Clasico mensaje = Clasico.leer(entrada, reto);
                long turno = ciclo;
                if (!vigente(cliente)) break;
                if (mensaje.codigo == 'P' && mensaje.id == Clasico.NEGOCIAR && enviar != null) {
                    ofrecido = true;
                    responder(cliente, salida, new Trama('V', reto, 0, 0, 'V', 0).codificar(enviar));
                    continue;
                }
                boolean ampliado = ofrecido && mensaje.codigo == 'P' && mensaje.id == Clasico.DATOS;
                if (ping.ampliado && !ampliado) throw new IOException("Cambio de formato inesperado");
                // Versión pública: sin la clave propia de la pareja no se acepta ninguna orden.
                if (!ampliado && mensaje.codigo != 'P') continue;
                Trama orden = ampliado ? Trama.leer(entrada, entrada.readUnsignedByte(), recibir, reto)
                        : new Trama(mensaje.codigo == 'P' ? 'P' : 'O', reto, 0, mensaje.id,
                                mensaje.codigo, Trama.vida(mensaje.codigo));
                if (orden.tipo != 'P' && (orden.tipo != 'O' || !orden.ordenValida())) {
                    throw new IOException("Orden inválida");
                }
                boolean nueva = !autenticada() || ampliado != ping.ampliado;
                contacto(cliente, 10500, ampliado);
                ping.ampliado = ampliado;
                if (nueva && ampliado) latidos.execute(ping);
                if (nueva) Inicio.marca("RFCOMM autenticado " + (ampliado ? "VP2" : "clásico"));
                if (orden.tipo == 'P') {
                    if (ampliado && orden.origen != 0) {
                        responder(cliente, salida, orden.respuesta('P').codificar(enviar));
                    }
                    continue;
                }
                if (!vigente(cliente)) break;
                Log.i("VolPuente", "RFCOMM recibido " + orden.id);
                long ahora = SystemClock.elapsedRealtime();
                char resultado = aceptar(orden, ahora, !ampliado);
                if (ampliado && turno == ciclo && vigente(cliente)) {
                    responder(cliente, salida, orden.respuesta(resultado).codificar(enviar));
                }
            }
        } finally {
            comprobar = null;
            tarea.cancel(false);
        }
    }

    private char aceptar(Trama orden, long ahora, boolean clasico) throws Exception {
        if (!activa()) return 'F';
        try {
            return entregas.aceptar(orden, ahora, clasico)
                    .get(Math.min(750, orden.plazo), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            Log.w("VolPuente", "Venció la confirmación " + orden.id);
            return 'F';
        }
    }

    private void escucharUdp() {
        byte[] clave = Provision.leer(contexto);
        if (clave == null) {
            Log.w("VolPuente", "UDP inactivo hasta instalar la clave de pareja");
            return;
        }
        byte[] recibir = Firma.derivar(clave, "udp/fire");
        byte[] enviar = Firma.derivar(clave, "udp/tv");
        WifiManager.MulticastLock bloqueo = null;
        try {
            WifiManager wifi = contexto.getSystemService(WifiManager.class);
            bloqueo = wifi.createMulticastLock("puente");
            bloqueo.setReferenceCounted(false);
            bloqueo.acquire();
        } catch (RuntimeException e) {
            Log.w("VolPuente", "WiFi sin bloqueo de multidifusión", e);
        }
        try {
            while (activa()) {
                try (DatagramSocket socket = new DatagramSocket(null)) {
                    udp = socket;
                    if (!activa()) return;
                    socket.bind(new InetSocketAddress(Trama.PUERTO));
                    Inicio.marca("UDP autenticado escuchando");
                    byte[] datos = new byte[Trama.TAMANO + 1];
                    long turno = ciclo;
                    RetoUdp reto = new RetoUdp();
                    while (activa()) {
                        DatagramPacket paquete = new DatagramPacket(datos, datos.length);
                        socket.receive(paquete);
                        if (!activa() || socket != udp) return;
                        if (turno != ciclo) {
                            turno = ciclo;
                            reto = new RetoUdp();
                        }
                        Trama mensaje = Trama.decodificar(datos, paquete.getLength(), recibir);
                        if (mensaje == null) continue;
                        long ahora = SystemClock.elapsedRealtime();
                        Trama respuesta = reto.consultar(mensaje, ahora);
                        if (respuesta == null) {
                            Trama orden = reto.comprobar(mensaje, ahora);
                            if (orden == null || turno != ciclo || !activa()) continue;
                            respuesta = orden.respuesta(aceptar(orden, ahora, false));
                        }
                        if (!activa() || turno != ciclo || socket != udp) continue;
                        byte[] firmado = respuesta.codificar(enviar);
                        socket.send(new DatagramPacket(firmado, firmado.length, paquete.getSocketAddress()));
                    }
                } catch (Exception e) {
                    if (activa()) {
                        Log.w("VolPuente", "UDP " + e);
                        SystemClock.sleep(1000);
                    }
                } finally {
                    udp = null;
                }
            }
        } finally {
            WifiManager.MulticastLock lock = bloqueo;
            if (lock != null) Inicio.intentar("Cierre del bloqueo WiFi", () -> {
                if (lock.isHeld()) lock.release();
            });
        }
    }
}
