package com.john.volpuente.fire;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class AbrirPs5Receiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!PuenteService.ABRIR_PS5.equals(intent.getAction())) return;
        com.john.volpuente.Inicio.iniciar(context, new Intent(context, PuenteService.class)
                .setAction(PuenteService.ABRIR_PS5));
    }
}
