package com.john.volpuente.fire;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import com.john.volpuente.Diagnostico;
import com.john.volpuente.Inicio;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;

/** El hijo logcat pertenece a esta instancia. Ni su cierre ni la espera se hacen en el hilo de UI. */
public class PuenteService extends Service {
    static final String ABRIR_PS5 = "com.john.volpuente.fire.ABRIR_PS5";
    private final Cliente cliente = new Cliente(this::cancelarLectura);
    private final TeclaLog teclas = new TeclaLog();
    private volatile boolean activo;
    private volatile Process lector;
    private volatile long ciclo;
    private Thread hilo;
    private static volatile PuenteService instancia;

    /** Lo usa el servicio de accesibilidad: true = la tecla ya se mandó al TV y hay que consumirla en el Fire. */
    static boolean reenviarNavegacion(char c) {
        PuenteService s = instancia;
        if (s == null || !s.activo || !s.cliente.autenticada()) return false;
        long ahora = SystemClock.elapsedRealtime();
        boolean menu = ahora < menuHasta;
        if (!menu && !s.cliente.pantallaTv(ahora) && !s.fuenteOtra()) return false;
        if (!s.cliente.enviar(c)) return false;
        if (menu) menuHasta = c == 'f' ? 0 : ahora + 20000;  // Atrás cierra el menú del TV: se acaba el modo
        return true;
    }

    /** Modo «menú del TV abierto»: el Fire se queda con las flechas (se mandan al TV y no se mueve el inicio del Fire). */
    private static volatile long menuHasta;
    static void salirMenu() { menuHasta = 0; }

    @Override protected void dump(java.io.FileDescriptor fd, java.io.PrintWriter salida, String[] args) {
        Inicio.volcar(salida);
        salida.println(teclas.resumen());
        salida.println("Bluetooth activo=" + Diagnostico.bluetoothActivo(this));
        salida.println("RFCOMM autenticado=" + cliente.autenticada());
        salida.println("Pantalla TV=" + cliente.pantallaTv(SystemClock.elapsedRealtime()));
        salida.println("Acuses VP2=" + cliente.conAcuses());
        Process hijo = lector;
        salida.println("Lector activo con grupo 1007=" + (activo && hijo != null && hijo.isAlive()
                && Diagnostico.permiso(this, "READ_LOGS") && Diagnostico.grupoLog()));
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        if (!Inicio.primerPlano(this)) return;
        activo = true;
        instancia = this;
        Inicio.intentar("Inicio de comunicaciones", () -> cliente.iniciar(this));
        hilo = Inicio.interactivo("JK-Teclas").newThread(this::leer);
        hilo.start();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!activo) return START_NOT_STICKY;
        String accion = intent == null ? null : intent.getAction();
        if (ABRIR_PS5.equals(accion)) cliente.enviar('H');
        // Sin orden en cola (reposo o saturación) no capturar flechas durante 20 s.
        if ((AbrirMenuTvReceiver.ABRIR_MENU_TV.equals(accion) && cliente.enviar('J'))
                || (AbrirMenuTvReceiver.ABRIR_ENTRADAS.equals(accion) && cliente.enviar('K'))) {
            menuHasta = SystemClock.elapsedRealtime() + 20000;
        }
        return START_STICKY;
    }

    private void cancelarLectura() {
        ciclo++;
        Process hijo = lector;
        if (hijo != null) new Thread(() -> cerrar(hijo), "JK-CierreLog").start();
    }

    @Override public void onDestroy() {
        activo = false;
        if (instancia == this) instancia = null;
        cancelarLectura();
        Inicio.intentar("Cierre de comunicaciones", () -> cliente.detener(this));
        Thread anterior = hilo;
        if (anterior != null) {
            anterior.interrupt();
            new Thread(() -> {
                try {
                    anterior.join(1500);
                    if (anterior.isAlive()) Log.w("VolPuente", "Cierre del lector pendiente");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "JK-CierreLector").start();
        }
        super.onDestroy();
    }

    private static void cerrar(Process hijo) {
        try {
            hijo.destroyForcibly();
            hijo.waitFor(500, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            Log.w("VolPuente", "Cierre de logcat", e);
        } finally {
            try { hijo.getInputStream().close(); } catch (IOException ignored) {}
            try { hijo.getErrorStream().close(); } catch (IOException ignored) {}
            try { hijo.getOutputStream().close(); } catch (IOException ignored) {}
        }
    }

    private static boolean navegacion(char c) { return "abcdef".indexOf(c) >= 0; }

    /** El Fire no está en pantalla (el TV muestra otra entrada): las flechas son para ella (la PS5). */
    private boolean fuenteOtra() {
        try {
            String v = android.provider.Settings.Global.getString(getContentResolver(), "nrdp_video_platform_capabilities");
            return v != null && v.contains("\"inactive\"");
        } catch (RuntimeException e) { return false; }
    }

    private void leer() {
        boolean conHora = true;
        while (activo) {
            long turno = ciclo;
            Process hijo = null;
            try {
                if (!Diagnostico.permiso(this, "READ_LOGS") || !Diagnostico.grupoLog()) {
                    Log.w("VolPuente", "Sin acceso a teclas. Revisa READ_LOGS y reinicia el proceso");
                    Thread.sleep(10000);
                    continue;
                }
                // Drenar también stderr. Solo el patrón completo puede producir una tecla.
                ProcessBuilder proceso = conHora
                        ? new ProcessBuilder("logcat", "-v", "threadtime", "-v", "epoch",
                                "-T", "1", "-e", TeclaLog.FILTRO)
                        : new ProcessBuilder("logcat", "-v", "brief", "-T", "1", "-e", TeclaLog.FILTRO);
                hijo = proceso.redirectErrorStream(true).start();
                lector = hijo;
                if (!activo || turno != ciclo) continue;
                Inicio.marca("Lector de teclas iniciado");
                try (BufferedReader entrada = new BufferedReader(new InputStreamReader(hijo.getInputStream()))) {
                    String linea;
                    while (activo && turno == ciclo && (linea = entrada.readLine()) != null) {
                        if (!activo || turno != ciclo) break;
                        char codigo = teclas.leer(linea, SystemClock.elapsedRealtime(), System.currentTimeMillis());
                        if (codigo != 0 && activo && turno == ciclo && (!navegacion(codigo) || (!Teclas.activo
                                && (cliente.pantallaTv(SystemClock.elapsedRealtime()) || fuenteOtra())))) cliente.enviar(codigo);
                    }
                }
                if (activo && turno == ciclo) {
                    // Conservar el formato probado en Fire OS si la versión local rechaza -v epoch.
                    conHora = false;
                    String estado = hijo.waitFor(200, TimeUnit.MILLISECONDS)
                            ? "código " + hijo.exitValue() : "sin código";
                    Log.w("VolPuente", "Terminó el lector de teclas, " + estado);
                }
            } catch (Exception e) {
                if (activo && turno == ciclo) Log.w("VolPuente", "Lectura de teclas", e);
            } finally {
                lector = null;
                if (hijo != null) cerrar(hijo);
            }
            if (activo && turno == ciclo) {
                try { Thread.sleep(1000); } catch (InterruptedException ignored) {}
            }
        }
    }
}
