package com.john.volpuente.tv;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Abre el menú propio del TV (ajustes CVTE), como si se pulsara MENU en el control original. */
final class MenuTv {
    private MenuTv() {}
    /** Igual que el botón Home del control original del TV (capturado el 15 dic: KEY_HOME, scancode 102, por el IR; CVTE responde
     *  con CvteHomeManager.startTVOrHome -> su pantalla de inicio com.cvte.tv.launcher.mars). Se manda la misma tecla por el teclado
     *  virtual. Respaldo: lanzar esa pantalla directamente. */
    static boolean abrir(Context contexto) {
        final long inicio = android.os.SystemClock.elapsedRealtime();
        if (TecladoVirtual.tecla(TecladoVirtual.HOME)) {
            // Si en 1,5 s no apareció la pantalla de inicio del TV (MENU no abre nada con ciertas pantallas encima), abrirla directamente.
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                if (Teclas.menuVisto < inicio) lanzar(contexto);
            }, 1500);
            return true;
        }
        return lanzar(contexto);
    }

    private static boolean lanzar(Context contexto) {
        try {
            Intent i = new Intent()
                    .setClassName("com.cvte.tv.launcher.mars", "com.cvte.tv.launcher.mars.ui.home.HomeActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            contexto.startActivity(i);
            return true;
        } catch (Exception e) {
            Log.w("JK-MenuTv", "No se pudo abrir el menú del TV: " + e);
            return false;
        }
    }
}
