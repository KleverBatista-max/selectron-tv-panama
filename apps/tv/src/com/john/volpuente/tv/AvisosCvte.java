package com.john.volpuente.tv;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

import com.john.volpuente.Inicio;
import java.util.concurrent.Executor;

/** CVTE consume VOL+/− de Android antes de accesibilidad. Su aviso evita esperar los
 * 500 ms de VOLUME_CHANGED_ACTION. Solo dispara una lectura del volumen del sistema. */
final class AvisosCvte extends Binder implements ServiceConnection {
    // cn.cvte.tv.api.jar del Selectron S4K_50E03.
    private static final String AVISOS = "com.cvte.tv.api.aidl.INotifyListener";
    private static final int SUSCRIBIR = 6, RETIRAR = 7, AVISO = 1;
    private final Context contexto;
    private final Executor executor;
    private final Runnable alCambiar;
    private volatile boolean enlazado;
    private IBinder servicio;

    AvisosCvte(Context contexto, Executor executor, Runnable alCambiar) {
        this.contexto = contexto;
        this.executor = executor;
        this.alCambiar = alCambiar;
        attachInterface(null, AVISOS);
    }

    void iniciar() {
        if (android.os.Build.VERSION.SDK_INT < 29) return;
        try {
            enlazado = contexto.bindService(Entradas.servicioCvte(), Context.BIND_AUTO_CREATE,
                    executor, this);
        } catch (RuntimeException e) {
            Log.w("VolPuente", "Se usarán los avisos de Android", e);
        }
    }

    @Override public void onServiceConnected(ComponentName nombre, IBinder binder) {
        if (enlazado && registrar(binder, SUSCRIBIR)) {
            servicio = binder;
            Inicio.marca("Avisos de volumen CVTE");
        }
    }

    @Override public void onServiceDisconnected(ComponentName nombre) { servicio = null; }

    void detener() {
        if (!enlazado) return;
        enlazado = false;
        if (servicio != null) registrar(servicio, RETIRAR);
        contexto.unbindService(this);
    }

    private boolean registrar(IBinder binder, int operacion) {
        Parcel pedido = Parcel.obtain(), respuesta = Parcel.obtain();
        try {
            pedido.writeInterfaceToken(Entradas.MANAGER);
            pedido.writeStrongBinder(this);
            if (!binder.transact(operacion, pedido, respuesta, 0)) return false;
            respuesta.readException();
            return true;
        } catch (RemoteException | RuntimeException e) {
            Log.w("VolPuente", "Avisos CVTE no disponibles", e);
            return false;
        } finally {
            pedido.recycle();
            respuesta.recycle();
        }
    }

    @Override protected boolean onTransact(int codigo, Parcel datos, Parcel respuesta, int flags)
            throws RemoteException {
        if (codigo != AVISO) return super.onTransact(codigo, datos, respuesta, flags);
        datos.enforceInterface(AVISOS);
        String nombre = datos.readString();
        if (enlazado && ("notifySoundSpeakerOutChange".equals(nombre)
                || "notifySoundSpeakerOutMuteChange".equals(nombre)
                || "notifySoundArcAmpVolumeChange".equals(nombre))) {
            alCambiar.run();
        }
        if (respuesta != null) respuesta.writeNoException();
        return true;
    }
}
