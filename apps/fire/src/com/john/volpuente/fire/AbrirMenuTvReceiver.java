package com.john.volpuente.fire;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class AbrirMenuTvReceiver extends BroadcastReceiver {
    static final String ABRIR_MENU_TV = "com.john.volpuente.fire.ABRIR_MENU_TV";
    /** 21 dic 2026: la app «Entradas» abre la lista de entradas del TV (como la tecla INPUT del control original). */
    static final String ABRIR_ENTRADAS = "com.john.volpuente.fire.ABRIR_ENTRADAS";
    @Override public void onReceive(Context context, Intent intent) {
        String accion = intent.getAction();
        if (!ABRIR_MENU_TV.equals(accion) && !ABRIR_ENTRADAS.equals(accion)) return;
        com.john.volpuente.Inicio.iniciar(context, new Intent(context, PuenteService.class)
                .setAction(accion));
    }
}
