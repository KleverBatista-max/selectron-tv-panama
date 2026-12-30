package panama.selectron.fire;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import panama.selectron.parche.Adb;
import panama.selectron.parche.Pantalla;
import panama.selectron.parche.Pasos;

/** Instala en el Fire TV el volumen por Bluetooth y los iconos Entradas y Menú TV. No necesita root. */
public final class Principal extends Pantalla {
    private static final String P = "com.john.volpuente.fire", T = "/data/local/tmp/";
    private EditText codigo, bt;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        codigo = campo("Código de 12 letras y números", "");
        bt = campo("Dirección Bluetooth del televisor", "22:22:55:66:77:88");
        raiz.addView(codigo, 2); raiz.addView(bt, 3);
        inicio();
    }

    private EditText campo(String pista, String valor) {
        EditText e = new EditText(this);
        e.setHint(pista); e.setText(valor); e.setSingleLine(true); e.setTextSize(20);
        e.setTextColor(android.graphics.Color.WHITE); e.setHintTextColor(android.graphics.Color.GRAY);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        return e;
    }

    private void campos(boolean ver) {
        runOnUiThread(() -> { int v = ver ? 0 : 8; codigo.setVisibility(v); bt.setVisibility(v); });
    }

    private void inicio() {
        campos(true);
        mostrar("Parche JK para Fire TV", "En el televisor abre «Parche JK» → «Código para el Fire TV» y copia aquí lo que sale.");
        boton("Instalar", this::instalar);
        raiz.post(() -> codigo.requestFocus());   // después de que el botón pida el foco
    }

    @Override protected void fallo(Exception e) {
        mostrar("No se pudo terminar", e instanceof java.net.ConnectException
                ? "Activa la depuración: Configuración → Mi Fire TV → Opciones para desarrolladores → Depuración ADB." : explicar(e));
        boton("Volver", this::inicio);
    }

    private static String correr(Adb adb, String orden) throws Exception {
        Adb.Resultado r = adb.shell(orden);
        if (r.codigo != 0) throw new Exception(r.salida);
        return r.salida;
    }

    private void instalar() {
        String c = codigo.getText().toString(), mac = bt.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);
        campos(false);
        mostrar("Instalando", "Conectando…");
        enSegundoPlano(() -> {
            byte[] clave = Pasos.clave(c);
            if (!android.bluetooth.BluetoothAdapter.checkBluetoothAddress(mac)) throw new Exception("La dirección Bluetooth no está bien escrita.");
            try (Adb adb = pasos().conectar()) {
                for (String apk : new String[]{"puente-fire.apk", "puente-ps5.apk", "puente-tvmenu.apk"}) {
                    linea("Instalando " + apk + "…");
                    try (InputStream i = getAssets().open(apk)) { adb.subir(i, T + apk, 0644); }
                    String r = correr(adb, "pm install -r " + T + apk + "; rm " + T + apk);
                    if (r.contains("UPDATE_INCOMPATIBLE")) throw new Exception("Este Fire TV ya tiene otra versión de la app JK. No se cambió nada.");
                    if (!r.contains("Success")) throw new Exception(r);
                }
                correr(adb, "pm grant " + P + " android.permission.READ_LOGS && settings put global jk_tv_bt " + mac);
                adb.subir(new ByteArrayInputStream(clave), T + "pareja.bin", 0600);
                correr(adb, "content write --uri content://" + P + ".provision/pareja < " + T + "pareja.bin; rm " + T + "pareja.bin; "
                        + "content call --uri content://" + P + ".provision/pareja --method activar | grep -q huella");
                correr(adb, "s=$(settings get secure enabled_accessibility_services); case \":$s:\" in *\":" + P + "/.Teclas:\"*|*\":" + P + "/" + P + ".Teclas:\"*) ;; "
                        + ":null:|::) settings put secure enabled_accessibility_services " + P + "/.Teclas ;; "
                        + "*) settings put secure enabled_accessibility_services \"$s:" + P + "/.Teclas\" ;; esac; settings put secure accessibility_enabled 1");
                correr(adb, "dumpsys deviceidle whitelist +" + P + " >/dev/null; am force-stop " + P + "; am start -n " + P + "/.StartActivity");
                linea("Buscando el televisor por Bluetooth…");
                boolean unido = false;
                for (int i = 0; i < 30 && !unido; i++) {
                    Thread.sleep(1000);
                    unido = adb.shell("dumpsys activity service " + P + "/.PuenteService").salida.contains("Acuses VP2=true");
                }
                mostrar(unido ? "Listo" : "Instalado, pero sin enlace", unido
                        ? "Tapa la punta del control y sube el volumen: debe funcionar igual."
                        : "Revisa que el televisor esté encendido con el Parche JK y que el código y la dirección sean los mismos.");
                boton(unido ? "Cerrar" : "Volver", unido ? this::finish : this::inicio);
            }
        });
    }
}
