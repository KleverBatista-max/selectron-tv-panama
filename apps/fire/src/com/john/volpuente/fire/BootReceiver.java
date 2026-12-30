package com.john.volpuente.fire;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        com.john.volpuente.Inicio.arranque(c, i, PuenteService.class);
    }
}
