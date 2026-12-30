package com.john.volpuente;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;

import java.util.concurrent.ThreadFactory;

/** Marcas independientes de la hora de red y prioridad para los trabajos interactivos. */
public final class Inicio {
    private Inicio() {}
    // El registro principal del Selectron rota antes de que vuelva ADB al arrancar.
    private static final java.util.ArrayDeque<String> marcas = new java.util.ArrayDeque<>();

    public static synchronized void marca(String hito) {
        String linea = SystemClock.elapsedRealtime() + " ms · " + hito;
        if (marcas.size() == 32) marcas.removeFirst();
        marcas.addLast(linea);
        Log.i("JK-Inicio", linea);
    }

    public static synchronized void volcar(java.io.PrintWriter salida) {
        for (String linea : marcas) salida.println(linea);
    }

    public static boolean intentar(String operacion, Runnable tarea) {
        try {
            tarea.run();
            return true;
        } catch (RuntimeException e) {
            Log.w("VolPuente", operacion, e);
            return false;
        }
    }

    public static boolean iniciar(Context contexto, Intent solicitud) {
        return intentar("Inicio rechazado. Se reintentará en la próxima entrada", () -> {
            if (contexto.startForegroundService(solicitud) == null) {
                throw new IllegalStateException("Servicio no disponible");
            }
        });
    }

    public static void arranque(Context contexto, Intent entrada, Class<?> servicio) {
        String accion = entrada.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(accion)
                && !Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(accion)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(accion)) return;
        marca(accion);
        iniciar(contexto, new Intent(contexto, servicio).setAction(accion));
    }

    public static boolean primerPlano(Service servicio) {
        marca("PuenteService creado");
        if (!intentar("No se pudo pasar a primer plano", () -> {
            NotificationManager nm = servicio.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("puente", "Puente volumen",
                    NotificationManager.IMPORTANCE_MIN));
            servicio.startForeground(1, new Notification.Builder(servicio, "puente")
                    .setContentTitle("Puente de volumen activo")
                    .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off).build());
        })) {
            servicio.stopSelf();
            return false;
        }
        marca("Primer plano");
        return true;
    }

    public static ThreadFactory interactivo(String nombre) {
        return tarea -> new Thread(() -> {
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_FOREGROUND);
            } catch (RuntimeException e) {
                Log.w("JK-Inicio", "Prioridad normal para " + nombre);
            }
            tarea.run();
        }, nombre);
    }
}
