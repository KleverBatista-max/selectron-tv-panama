package com.john.volpuente.tv;

import android.os.SystemClock;
import android.util.Log;

import com.john.volpuente.Inicio;

import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Una sola cola por servicio para consultar la entrada, elegir la PS5 y enviar en orden. */
final class CecPs5 {
    private static final String TAG = "JK-CecPs5";
    private static final int DIR = 4;
    private final ThreadPoolExecutor cola = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(8), Inicio.interactivo(TAG));
    private long seleccionada;

    void detener() { cola.shutdownNow(); }

    /** Solo para HDMI 3. Si la PS5 no figura en la lista CEC, queda el teclado local. */
    private static Object buscar() {
        try {
            Class<?> g = Class.forName("com.huanglong.android.tvapi.TvMwManager");
            Object m = g.getMethod("getInstance").invoke(null);
            Object cec = g.getMethod("getHdmiCEC").invoke(m);
            List<?> lista = (List<?>) cec.getClass().getMethod("getDeviceList").invoke(cec);
            for (Object d : lista) if (String.valueOf(d).contains("iLogicAddr: " + DIR + ",")) return cec;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.w(TAG, "lista CEC", e);
        }
        return null;
    }

    /** El acuse indica admisión en cola. Atrás conserva su acción y resultado de accesibilidad. */
    boolean tecla(char codigo, long vence, BooleanSupplier vigente) {
        final int cmd, linux;
        switch (codigo) {
            case 'a': cmd = 1; linux = TecladoVirtual.UP; break;
            case 'b': cmd = 2; linux = TecladoVirtual.DOWN; break;
            case 'c': cmd = 3; linux = TecladoVirtual.LEFT; break;
            case 'd': cmd = 4; linux = TecladoVirtual.RIGHT; break;
            case 'e': cmd = 0; linux = TecladoVirtual.ENTER; break;
            case 'f': cmd = 5; linux = TecladoVirtual.BACK; break;
            default: return false;
        }
        if (cola.isShutdown() || !vigente.getAsBoolean() || SystemClock.elapsedRealtime() >= vence) return false;
        boolean local = Teclas.pantallaPropia;
        boolean atras = codigo == 'f';
        boolean cerrado = atras && Teclas.atras();
        if (local) return atras ? cerrado : TecladoVirtual.tecla(linux);
        try {
            cola.execute(() -> navegar(cmd, linux, () -> !cola.isShutdown() && vigente.getAsBoolean()
                    && SystemClock.elapsedRealtime() < vence && !Teclas.pantallaPropia));
            return !atras || cerrado;
        } catch (RejectedExecutionException e) {
            return cerrado;
        }
    }

    private void navegar(int cmd, int linux, BooleanSupplier vigente) {
        if (!vigente.getAsBoolean()) return;
        Object cec = HdmiSleep.fuenteActual() == 11 ? buscar() : null;
        if (!vigente.getAsBoolean()) return;
        if (cec == null) {
            if (cmd != 5) TecladoVirtual.tecla(linux);
            return;
        }
        try {
            if (HdmiSleep.fuenteActual() != 11 || !vigente.getAsBoolean()) return;
            long ahora = SystemClock.elapsedRealtime();
            if (cmd == 5 || ahora - seleccionada > 20000) {
                cec.getClass().getMethod("selectDevice", int.class).invoke(cec, DIR);
                if (cmd != 5) seleccionada = ahora;
                Thread.sleep(300);
                if (HdmiSleep.fuenteActual() != 11 || !vigente.getAsBoolean()) return;
            }
            cec.getClass().getMethod("setUICommand", int.class).invoke(cec, cmd);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.w(TAG, "Navegación CEC fallida", e);
        }
    }
}
