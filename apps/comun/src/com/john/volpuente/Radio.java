package com.john.volpuente;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;
import android.util.Log;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** El supervisor nunca escribe en un socket. Puede interrumpir incluso connect, accept o flush. */
public abstract class Radio extends BroadcastReceiver {
    private static final class Canal {
        final Closeable socket;
        long vence, escritura;
        boolean autenticado, ampliado;
        Canal(Closeable socket, long plazo) {
            this.socket = socket;
            vence = plazo == 0 ? Long.MAX_VALUE : SystemClock.elapsedRealtime() + plazo;
        }
    }

    private final ScheduledExecutorService monitor = Executors.newSingleThreadScheduledExecutor(
            r -> new Thread(r, "JK-Supervisor"));
    private final Object cambio = new Object();
    private volatile boolean activa;
    private boolean registrada, huboContacto;
    private long revision;
    private Canal canal;
    private Thread hilo;

    public synchronized void iniciar(Context contexto) {
        if (hilo != null || monitor.isShutdown()) return;
        activa = true;
        IntentFilter filtro = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filtro.addAction(Intent.ACTION_SCREEN_ON);
        filtro.addAction(Intent.ACTION_SCREEN_OFF);
        registrada = Inicio.intentar("Eventos de Bluetooth", () -> contexto.registerReceiver(this, filtro));
        monitor.scheduleWithFixedDelay(() -> Inicio.intentar("Supervisor RFCOMM", this::vigilar),
                250, 250, TimeUnit.MILLISECONDS);
        hilo = Inicio.interactivo("JK-RFCOMM").newThread(() -> bucle(contexto));
        hilo.start();
    }

    public synchronized void detener(Context contexto) {
        activa = false;
        monitor.shutdownNow();
        despertar();
        cerrar(null);
        if (registrada) Inicio.intentar("Cierre del receptor de Bluetooth",
                () -> contexto.unregisterReceiver(this));
        registrada = false;
        terminar(hilo);
    }

    protected abstract void sesion(BluetoothAdapter adaptador) throws Exception;
    protected void pantalla(boolean encendida) {}
    protected final boolean activa() { return activa; }

    public final boolean autenticada() {
        synchronized (cambio) {
            return activa && canal != null && canal.autenticado;
        }
    }

    public final boolean conAcuses() {
        synchronized (cambio) {
            return activa && canal != null && canal.ampliado;
        }
    }

    // Consulta de solo lectura para autorizar el segundo canal sin exponer el socket.
    final boolean esParVp2(String direccion) {
        synchronized (cambio) {
            return activa && canal != null && canal.autenticado && canal.ampliado
                    && canal.socket instanceof BluetoothSocket
                    && direccion.equals(((BluetoothSocket) canal.socket).getRemoteDevice().getAddress());
        }
    }

    protected final void usar(Closeable socket, long plazo) throws IOException {
        synchronized (cambio) {
            if (!activa) throw new IOException("Servicio detenido");
            canal = new Canal(socket, plazo);
        }
    }

    protected final boolean vigente(Closeable socket) {
        synchronized (cambio) {
            return activa && canal != null && canal.socket == socket;
        }
    }

    protected final void contacto(Closeable socket, long plazo, boolean ampliado) throws IOException {
        synchronized (cambio) {
            if (!vigente(socket)) throw new IOException("Sesión caducada");
            canal.autenticado = true;
            canal.ampliado = ampliado;
            huboContacto = true;
            canal.vence = SystemClock.elapsedRealtime() + plazo;
        }
    }

    protected final void esperarRespuesta(Closeable socket, long plazo) {
        synchronized (cambio) {
            if (vigente(socket) && canal.autenticado) {
                canal.vence = Math.min(canal.vence, SystemClock.elapsedRealtime() + plazo);
            }
        }
    }

    // El llamador serializa las escrituras del mismo socket.
    protected final void escribir(Closeable socket, java.io.OutputStream salida, byte[] datos)
            throws IOException {
        synchronized (cambio) {
            if (!vigente(socket)) throw new IOException("Sesión caducada");
            canal.escritura = SystemClock.elapsedRealtime() + 600;
        }
        try {
            salida.write(datos);
            salida.flush();
        } finally {
            synchronized (cambio) {
                if (vigente(socket)) canal.escritura = 0;
            }
        }
    }

    private void vigilar() {
        Canal vencido;
        synchronized (cambio) {
            long ahora = SystemClock.elapsedRealtime();
            vencido = canal;
            if (!activa || vencido == null || (ahora < vencido.vence
                    && (vencido.escritura == 0 || ahora < vencido.escritura))) return;
            canal = null;
        }
        Log.w("VolPuente", "RFCOMM sin respuesta");
        liberar(vencido.socket);
    }

    @Override public final void onReceive(Context contexto, Intent intent) {
        if (!activa) return;
        String accion = intent.getAction();
        if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(accion)) {
            int estado = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
            if (estado == BluetoothAdapter.STATE_OFF || estado == BluetoothAdapter.STATE_TURNING_OFF) {
                cerrar(null);
            }
        } else {
            Inicio.intentar("Transición de pantalla", () -> pantalla(Intent.ACTION_SCREEN_ON.equals(accion)));
        }
        despertar();
    }

    protected final void despertar() {
        vigilar();
        synchronized (cambio) {
            revision++;
            cambio.notifyAll();
        }
    }

    protected final void cerrar(Closeable socket) {
        Canal anterior;
        synchronized (cambio) {
            anterior = canal;
            if (anterior == null || (socket != null && anterior.socket != socket)) return;
            canal = null;
        }
        liberar(anterior.socket);
    }

    private static void liberar(Closeable socket) {
        try { socket.close(); } catch (IOException | RuntimeException e) {
            Log.w("VolPuente", "No se pudo cerrar RFCOMM", e);
        }
    }

    protected static void terminar(Thread hilo) {
        if (hilo == null) return;
        hilo.interrupt();
        new Thread(() -> {
            try {
                hilo.join(1500);
                if (hilo.isAlive()) Log.w("VolPuente", "Cierre pendiente de " + hilo.getName());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "JK-Cierre").start();
    }

    private void bucle(Context contexto) {
        long espera = 300;
        long reabierto = -1;
        while (activa) {
            long antes;
            synchronized (cambio) { antes = revision; huboContacto = false; }
            try {
                if (Diagnostico.bluetoothActivo(contexto)) sesion(BluetoothAdapter.getDefaultAdapter());
            } catch (Exception e) {
                if (activa) Log.w("VolPuente", "RFCOMM " + e);
            } finally {
                cerrar(null);
            }
            synchronized (cambio) {
                if (!activa) return;
                long ahora = SystemClock.elapsedRealtime();
                if (revision != antes || (huboContacto && (reabierto < 0 || ahora - reabierto > 5000))) {
                    reabierto = ahora;
                    espera = 300;
                    continue;
                }
                try { cambio.wait(espera); } catch (InterruptedException ignored) {}
                espera = revision == antes ? Math.min(5000, espera * 2) : 300;
            }
        }
    }
}
