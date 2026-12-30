package com.john.volpuente.tv;

/** Lo que PuenteService necesita de un indicador de volumen (barra vertical o círculo). */
interface Indicador {
    void prepararAparicion();
    void setVolumen(int v, int max, boolean mute);
    void prepararMorph();
    void setMorph(float m);
    android.view.View vista();
}
