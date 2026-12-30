package panama.selectron.parche;

import android.os.Bundle;
import android.os.CountDownTimer;

public final class Principal extends Pantalla {
    private CountDownTimer cuenta;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); inicio(); }

    private void inicio() {
        mostrar("Parche JK para Selectron", "Le enseña a tu televisor los controles Samsung (Fire TV, Roku, Apple TV…), "
                + "cambia el arranque a JK y arregla el volumen y el encendido por HDMI.\n\n"
                + "Antes de tocar nada guarda lo original. Ten a mano el control que vino con el televisor.");
        boton("Instalar todo", this::instalar);
        boton("Código para el Fire TV", this::codigo);
        boton("Dejar como de fábrica", this::confirmarRestaurar);
        boton("Apagar depuración", this::apagarDepuracion);
    }

    @Override protected void fallo(Exception e) {
        mostrar("No se pudo terminar", explicar(e));
        boton("Volver", this::inicio);
    }

    private void instalar() {
        mostrar("Instalando", "Conectando con el televisor…");
        enSegundoPlano(() -> {
            Pasos p = pasos();
            try (Adb adb = p.conectarRoot()) {
                String r = p.revisar(adb);
                if (r.contains("estado=incompatible")) throw new Exception("Este televisor no es Wisdom Share. No se cambió nada.");
                if (r.contains("estado=version-de-pruebas")) throw new Exception("Este televisor ya tiene la versión de pruebas de JK. No se cambió nada.");
                p.prepararControl(adb, codigoGuardado());
                runOnUiThread(() -> probarControl(r.contains("parche=basico")));
            }
        });
    }

    /** Llegar a este botón con el control demuestra que la tabla nueva sirve. */
    private void probarControl(boolean basico) {
        mostrar("¿Responde el control?", "");
        boton("Sí, funciona", () -> {
            cuenta.cancel();
            mostrar("Instalando", "No apagues el televisor…");
            enSegundoPlano(() -> {
                Pasos p = pasos();
                try (Adb adb = p.conectarRoot()) { p.instalar(adb); }
                listo(basico);
            });
        });
        cuenta = new CountDownTimer(80000, 1000) {
            @Override public void onTick(long ms) {
                texto.setText("Dale OK a «Sí, funciona» con el control ORIGINAL del televisor.\n\n"
                        + "Si no responde, no hagas nada: en " + ms / 1000 + " segundos todo vuelve solo a como estaba.");
            }
            @Override public void onFinish() {
                mostrar("No se cambió nada", "Nadie confirmó el control, así que el televisor vuelve solo a su tabla original.");
                boton("Volver", Principal.this::inicio);
            }
        }.start();
    }

    private void listo(boolean basico) {
        mostrar("Listo", basico
                ? "Este modelo no es el que hemos probado, así que se instaló solo lo seguro: los controles Samsung y el arranque JK.\n\nReinicia para verlo."
                : "El televisor va a reiniciar DOS veces. No lo desenchufes: tarda unos 3 minutos.");
        boton("Reiniciar ahora", () -> enSegundoPlano(() -> { try (Adb adb = pasos().conectarRoot()) { adb.servicio("reboot:"); } }));
    }

    private String codigoGuardado() {
        android.content.SharedPreferences s = getSharedPreferences("codigo", MODE_PRIVATE);
        String c = s.getString("c", null);
        if (c == null) s.edit().putString("c", c = Pasos.codigoNuevo()).commit();
        return c;
    }

    private void codigo() {
        String c = codigoGuardado();
        mostrar("Código para el Fire TV", "Buscando la dirección Bluetooth…");
        enSegundoPlano(() -> {
            String bt;
            try (Adb adb = pasos().conectar()) { bt = adb.shell("settings get secure bluetooth_address").salida; }
            mostrar(c.substring(0, 4) + " - " + c.substring(4, 8) + " - " + c.substring(8),
                    "Escribe este código en la app «Parche JK Fire TV».\n\nDirección Bluetooth de este televisor: " + bt);
            boton("Volver", this::inicio);
        });
    }

    private void confirmarRestaurar() {
        mostrar("¿Dejar como de fábrica?", "Vuelven el arranque, la tabla de controles y los ajustes originales de ESTE televisor.");
        boton("Cancelar", this::inicio);
        boton("Sí, restaurar", () -> {
            mostrar("Restaurando", "No apagues el televisor…");
            enSegundoPlano(() -> {
                Pasos p = pasos();
                try (Adb adb = p.conectarRoot()) { p.restaurar(adb); }
                mostrar("Restaurado", "Reinicia para terminar.");
                boton("Reiniciar ahora", () -> enSegundoPlano(() -> { try (Adb adb = pasos().conectarRoot()) { adb.servicio("reboot:"); } }));
            });
        });
    }

    private void apagarDepuracion() {
        mostrar("Apagar depuración", "Hazlo cuando ya todo funcione: así nadie de tu red puede entrar al televisor.");
        boton("Apagar", () -> enSegundoPlano(() -> {
            try (Adb adb = pasos().conectar()) {
                adb.shell("(sleep 2; settings put global adb_enabled 0) >/dev/null 2>&1 &");
            }
            Pasos.pausa(5000);
            boolean sigue;
            try (java.net.Socket s = new java.net.Socket()) { s.connect(new java.net.InetSocketAddress("127.0.0.1", 5555), 2000); sigue = true; }
            catch (java.io.IOException e) { sigue = false; }
            mostrar(sigue ? "Sigue encendida" : "Depuración apagada", sigue
                    ? "El televisor no dejó apagarla desde aquí. Apágala en el mismo menú donde la activaste." : "El parche sigue funcionando igual.");
            boton("Volver", this::inicio);
        }));
        boton("Cancelar", this::inicio);
    }
}
