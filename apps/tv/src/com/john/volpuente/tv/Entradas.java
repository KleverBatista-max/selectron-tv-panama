package com.john.volpuente.tv;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;
import java.util.function.BooleanSupplier;

final class Entradas {
    private static final String TAG = "JK-Entradas";
    static final String MANAGER = "com.cvte.tv.api.aidl.ITvApiManager";
    private static final String INPUT = "com.cvte.tv.api.aidl.ITVApiSystemInputSourceAidl";
    // Transacciones de la interfaz AIDL en cn.cvte.tv.api.jar del Selectron S4K-50E03.
    private static final int GET_INPUT_API = 28;
    private static final int SET_INPUT = 3;

    static Intent servicioCvte() {
        return new Intent("com.cvte.tv.api.TV_API_SERVICE")
                .setClassName("com.cvte.tv.api.impl", "com.cvte.tv.api.TvApiService");
    }

    static boolean abrir(Context context, Handler handler, int hdmi, BooleanSupplier vigente) {
        // Solo HDMI 1 (9) y HDMI 3 (11) están habilitados en el puente.
        int sourceId = (hdmi >= 1 && hdmi <= 4) ? hdmi + 8 : 9;
        Intent intent = servicioCvte();
        class Conexion implements ServiceConnection {
            private boolean terminada;
            private void cerrar() {
                if (terminada) return;
                terminada = true;
                handler.removeCallbacks(timeout);
                com.john.volpuente.Inicio.intentar("Cierre de entradas", () -> context.unbindService(this));
            }
            private final Runnable timeout = () -> {
                cerrar();
                Log.w(TAG, "El servicio de entradas no respondió");
            };

            @Override public void onServiceConnected(ComponentName name, IBinder service) {
                try {
                    if (terminada || !vigente.getAsBoolean()) return;
                    IBinder api = obtenerApi(service);
                    if (!vigente.getAsBoolean()) return;
                    if (api == null || !seleccionar(api, sourceId)) {
                        Log.w(TAG, "CVTE rechazó el cambio a HDMI " + hdmi);
                    } else {
                        Log.i(TAG, "HDMI " + hdmi + " seleccionado");
                    }
                } catch (RemoteException | RuntimeException e) {
                    Log.w(TAG, "No se pudo seleccionar HDMI " + hdmi, e);
                } finally {
                    cerrar();
                }
            }

            @Override public void onServiceDisconnected(ComponentName name) {}

            @Override public void onNullBinding(ComponentName name) {
                cerrar();
            }

            @Override public void onBindingDied(ComponentName name) {
                onNullBinding(name);
            }

            void esperar() {
                handler.postDelayed(timeout, 2500);
            }
        }
        Conexion connection = new Conexion();
        try {
            if (context.bindService(intent, connection, Context.BIND_AUTO_CREATE)) {
                connection.esperar();
                return true;
            } else {
                Log.w(TAG, "Servicio de entradas CVTE no disponible");
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "CVTE restringe el servicio de entradas", e);
        }
        return false;
    }

    /** Conexión FIJA al servicio de entradas de CVTE: al despertar, bindService tarda 2-3 s y para entonces el TV ya abrió
     *  la última entrada y despertó al Fire. Con la conexión hecha de antemano el cambio sale en milisegundos. */
    static final class Fija implements ServiceConnection {
        private volatile IBinder api;
        private final Context ctx;
        Fija(Context ctx) { this.ctx = ctx.getApplicationContext(); }
        void conectar() {
            try { if (!ctx.bindService(servicioCvte(), this, Context.BIND_AUTO_CREATE)) Log.w(TAG, "Fija: sin servicio CVTE"); }
            catch (RuntimeException e) { Log.w(TAG, "Fija: CVTE restringe el servicio", e); }
        }
        void soltar() { api = null; try { ctx.unbindService(this); } catch (RuntimeException ignored) {} }
        /** true si CVTE aceptó el cambio; false si no hay conexión o falló (usar Entradas.abrir de respaldo). */
        boolean seleccionar(int hdmi) {
            IBinder a = api;
            if (a == null) return false;
            try { boolean ok = Entradas.seleccionar(a, (hdmi >= 1 && hdmi <= 4) ? hdmi + 8 : 9); Log.i(TAG, "Fija: HDMI " + hdmi + " " + ok); return ok; }
            catch (RemoteException | RuntimeException e) { Log.w(TAG, "Fija: falló HDMI " + hdmi, e); api = null; return false; }
        }
        @Override public void onServiceConnected(ComponentName n, IBinder service) {
            try { api = obtenerApi(service); Log.i(TAG, "Fija: conectada " + (api != null)); }
            catch (RemoteException | RuntimeException e) { Log.w(TAG, "Fija: sin API", e); }
        }
        @Override public void onServiceDisconnected(ComponentName n) { api = null; }
        @Override public void onBindingDied(ComponentName n) { api = null; soltar(); conectar(); }
    }

    private static IBinder obtenerApi(IBinder manager) throws RemoteException {
        Parcel request = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(MANAGER);
            if (!manager.transact(GET_INPUT_API, request, reply, 0)) return null;
            reply.readException();
            return reply.readStrongBinder();
        } finally {
            request.recycle();
            reply.recycle();
        }
    }

    private static boolean seleccionar(IBinder api, int sourceId) throws RemoteException {
        Parcel request = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            request.writeInterfaceToken(INPUT);
            request.writeInt(sourceId);
            if (!api.transact(SET_INPUT, request, reply, 0)) return false;
            reply.readException();
            return reply.readInt() != 0;
        } finally {
            request.recycle();
            reply.recycle();
        }
    }
}
