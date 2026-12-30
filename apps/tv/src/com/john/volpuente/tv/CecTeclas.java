package com.john.volpuente.tv;

import android.os.Parcel;
import android.util.Log;

import com.john.volpuente.Inicio;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** El firmware avisa cada tecla HDMI-CEC a sus clientes. CVTE no registró ninguno: somos ese cliente. */
final class CecTeclas {
    private static final int AVISO_TECLA = 0x8000A;
    private final Consumer<Character> receptor;
    private final AtomicBoolean iniciado = new AtomicBoolean();
    static volatile int recibidas;

    CecTeclas(Consumer<Character> receptor) { this.receptor = receptor; }

    void iniciar() {
        if (!iniciado.compareAndSet(false, true)) return;
        Inicio.interactivo("JK-RegistroCEC").newThread(this::registrar).start();
    }

    private void registrar() {
        try {
            Class<?> gestor = Class.forName("com.huanglong.android.tvapi.TvMwManager");
            Class<?> oyente = Class.forName("com.huanglong.android.tvapi.listener.ITVListener");
            Object proxy = Proxy.newProxyInstance(oyente.getClassLoader(), new Class<?>[] {oyente},
                    (p, metodo, args) -> {
                        switch (metodo.getName()) {
                            case "hashCode": return System.identityHashCode(p);
                            case "equals": return p == args[0];
                            case "toString": return "JK-CEC";
                            case "notifyMessage": avisar(args); return null;
                            default: return null;
                        }
                    });
            gestor.getMethod("registerListener", int.class, oyente)
                    .invoke(gestor.getMethod("getInstance").invoke(null), AVISO_TECLA, proxy);
            Inicio.marca("Teclas HDMI-CEC registradas");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            iniciado.set(false);
            Log.w("JK-CEC", "Este TV no ofrece las teclas CEC", e);
        }
    }

    private void avisar(Object[] args) {
        try {
            Parcel datos = (Parcel) args[3];
            if (datos == null || datos.dataSize() < 4) return;
            // Otros oyentes comparten el Parcel: se lee desde el inicio y se deja como estaba.
            int antes = datos.dataPosition();
            datos.setDataPosition(0);
            char tecla = CecOrden.tecla(datos.readInt());
            datos.setDataPosition(antes);
            if (tecla == 0) return;
            recibidas++;
            receptor.accept(tecla);
        } catch (RuntimeException e) {
            Log.w("JK-CEC", "Aviso ilegible", e);
        }
    }
}
