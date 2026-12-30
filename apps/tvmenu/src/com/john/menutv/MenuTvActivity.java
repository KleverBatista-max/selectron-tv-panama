package com.john.menutv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Ícono en el Fire TV: abre el menú propio del TV (igual que el botón MENU del control original),
 *  a través del puente (código 'J'), y se cierra sola. Después, las flechas del Fire ya navegan
 *  ese menú solas gracias al teclado virtual (ver native-jk/teclado-virtual). */
public final class MenuTvActivity extends Activity {
    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        sendBroadcast(new Intent("com.john.volpuente.fire.ABRIR_MENU_TV")
                .setClassName("com.john.volpuente.fire", "com.john.volpuente.fire.AbrirMenuTvReceiver"));
        finish();
    }
}
