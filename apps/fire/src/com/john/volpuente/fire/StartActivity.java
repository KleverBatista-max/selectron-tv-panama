package com.john.volpuente.fire;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

public class StartActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean inicio = com.john.volpuente.Inicio.iniciar(this, new Intent(this, PuenteService.class));
        com.john.volpuente.Diagnostico.mostrar(getApplicationContext(), false, inicio);
        finish();
    }
}
