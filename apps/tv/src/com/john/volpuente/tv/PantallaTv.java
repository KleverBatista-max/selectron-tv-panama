package com.john.volpuente.tv;

/** Ventanas que reciben navegación local. No basta el prefijo CVTE. */
final class PantallaTv {
    /** 21 dic 2026: por la ventana activa solo se sabe el paquete. Sin clase: launcher, ajustes y protector son propios;
     *  de globalui solo cuenta como propia si es una ventana de APLICACIÓN (la lista de entradas), no su barra de volumen. */
    static boolean propiaPorVentana(String paquete) {
        return "com.cvte.tv.launcher.mars".equals(paquete) || "com.cvte.tv.setting".equals(paquete)
                || "com.cvte.tv.globalui".equals(paquete) || "com.cvte.tv.pictorial".equals(paquete);
    }
    static boolean propia(String paquete, String clase) {
        // ACTION_TIF_PLAYER: com.cvte.tv.api.impl/...tif.TvSupportActivity muestra la entrada HDMI.
        return "com.cvte.tv.launcher.mars".equals(paquete)
                || "com.cvte.tv.setting".equals(paquete)
                || ("com.cvte.tv.globalui".equals(paquete)
                    && "com.cvte.tv.globalui.InputSourceActivity".equals(clase))
                || ("com.cvte.tv.pictorial".equals(paquete)
                    && "com.cvte.tv.pictorial.ui.screen.ScreenSaverActivity".equals(clase));
    }
}
