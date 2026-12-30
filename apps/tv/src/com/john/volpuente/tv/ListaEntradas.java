package com.john.volpuente.tv;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/** Abre el panel de ajustes del TV en la pestaña «Fuente» (arriba: Fuente, Imagen, Sonido, Ajustes), igual que la tecla INPUT del control
 *  original viendo una entrada HDMI (capturado el 21 dic 2026: KEYCODE_TV_INPUT → HotKeyEventHandler → MainInfoFragment con foco
 *  GridInputSource/SpinnerInputSource). Si TvSettingActivity ya está al frente el extra no se relee, por eso también va el broadcast. */
final class ListaEntradas {
    private ListaEntradas() {}
    static boolean abrir(Context contexto) {
        try {
            contexto.startActivity(new Intent(Intent.ACTION_MAIN)
                    .setClassName("com.cvte.tv.setting", "com.cvte.tv.setting.TvSettingActivity")
                    .putExtra("PAGE_ID", "GridInputSource").putExtra("MENU_ID", "SpinnerInputSource")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    contexto.sendBroadcast(new Intent("com.cvte.intent.action.OPEN_FRAGMENT").setPackage("com.cvte.tv.setting")
                            .putExtra("PAGE_ID", "GridInputSource").putExtra("MENU_ID", "SpinnerInputSource"));
                } catch (RuntimeException e) { Log.w("JK-Entradas", "Broadcast de Fuente: " + e); }
            }, 700);
            return true;
        } catch (Exception e) {
            Log.w("JK-Entradas", "No se pudo abrir Fuente en ajustes: " + e);
            return false;
        }
    }
}
