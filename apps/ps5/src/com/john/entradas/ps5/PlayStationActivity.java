package com.john.entradas.ps5;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

public final class PlayStationActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // 21 dic 2026 (John): en vez de ir directo a HDMI 3, abre la lista de entradas del TV (tecla INPUT del control original).
        sendBroadcast(new Intent("com.john.volpuente.fire.ABRIR_ENTRADAS")
                .setClassName("com.john.volpuente.fire", "com.john.volpuente.fire.AbrirMenuTvReceiver"));
        finish();
    }
}
