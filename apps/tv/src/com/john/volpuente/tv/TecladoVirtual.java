package com.john.volpuente.tv;

import android.util.Log;


/** Escribe en la tubería del servicio `puenteteclado` (ver native-jk/teclado-virtual) para que el
 *  control del Fire TV navegue el menú PROPIO del TV (no un aparato externo, así que no hay CEC):
 *  Android lo recibe como si fuera un teclado físico de verdad, sin ningún permiso de firma.
 */
final class TecladoVirtual {
    private static final String TAG = "JK-TecladoVirtual";
    private static final String FIFO = "/data/local/tmp/teclado.fifo";

    /** Códigos Linux de las teclas (coinciden con registro.json). */
    static final int UP = 103, DOWN = 108, LEFT = 105, RIGHT = 106, ENTER = 28, BACK = 158, HOME = 102, MENU = 139;

    /** Un solo hilo propio: nunca se toca la tubería desde el hilo principal (si no hay lector, abrirla bloquearía). */
    private static final java.util.concurrent.ThreadPoolExecutor COLA = new java.util.concurrent.ThreadPoolExecutor(
            1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
            new java.util.concurrent.ArrayBlockingQueue<Runnable>(8),
            r -> { Thread t = new Thread(r, "JK-TecladoVirtual"); t.setDaemon(true); return t; },
            new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());

    private TecladoVirtual() {}

    /** true = la tecla quedó en cola (se escribe en el hilo propio); false = cola llena. */
    static boolean tecla(int codigoLinux) {
        try {
            COLA.execute(() -> escribir(codigoLinux));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void escribir(int codigoLinux) {
        java.io.FileDescriptor fd = null;
        try {
            // O_NONBLOCK: si no hay lector falla al instante (ENXIO) en vez de quedarse esperando.
            fd = android.system.Os.open(FIFO, android.system.OsConstants.O_WRONLY | android.system.OsConstants.O_NONBLOCK
                    | android.system.OsConstants.O_CLOEXEC, 0);
            byte[] abajo = String.format("{\"id\":1,\"command\":\"inject\",\"events\":[1,%d,1,0,0,0]}\n", codigoLinux).getBytes("UTF-8");
            byte[] arriba = String.format("{\"id\":1,\"command\":\"inject\",\"events\":[1,%d,0,0,0,0]}\n", codigoLinux).getBytes("UTF-8");
            android.system.Os.write(fd, abajo, 0, abajo.length);
            Thread.sleep(40);
            android.system.Os.write(fd, arriba, 0, arriba.length);
        } catch (Exception e) {
            Log.w(TAG, "teclado virtual no disponible (" + e + "); servicio puenteteclado: setprop ctl.restart puenteteclado");
        } finally {
            if (fd != null) try { android.system.Os.close(fd); } catch (Exception ignored) {}
        }
    }
}
