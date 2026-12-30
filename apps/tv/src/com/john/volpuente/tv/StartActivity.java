package com.john.volpuente.tv;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

public class StartActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean inicio = com.john.volpuente.Inicio.iniciar(this, new Intent(this, PuenteService.class));
        com.john.volpuente.Diagnostico.mostrar(getApplicationContext(), true, inicio);
        android.content.Context app = getApplicationContext();
        if (inicio) new android.os.Handler(getMainLooper()).postDelayed(() -> {
            if (!Teclas.enlazada) com.john.volpuente.Inicio.intentar("Aviso de accesibilidad", () ->
                    android.widget.Toast.makeText(app, "JK sin enlace de teclas. Revisa la accesibilidad "
                            + "o repite el instalador del TV.", android.widget.Toast.LENGTH_LONG).show());
        }, 12000);                                     // tras el reenganche del instalador o del guardián
        finish();
    }
}
