package panama.selectron.parche;

import android.os.Bundle;
import android.os.CountDownTimer;

public final class Principal extends Pantalla {
    private CountDownTimer cuenta;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); inicio(); }

    private void inicio() {
        if ("Amazon".equalsIgnoreCase(android.os.Build.MANUFACTURER)) { inicioEnFire(); return; }
        mostrar("Parche JK para Selectron", "Le enseña a tu televisor los controles Samsung (Fire TV, Roku, Apple TV…) "
                + "y arregla el volumen y el encendido por HDMI.\n\n"
                + "Antes de tocar nada guarda lo original. Ten a mano el control que vino con el televisor.");
        boton("Instalar todo", this::instalar);
        boton("Instalar en el Fire TV", this::fire);
        boton("Dejar como de fábrica", this::confirmarRestaurar);
        boton("Apagar depuración", this::apagarDepuracion);
    }

    /** Abierta en el Fire TV, la app solo sirve para mandarse al televisor. */
    private void inicioEnFire() {
        mostrar("Enviar la app al televisor", "Esta app se instala en el televisor, y tu Fire TV puede mandársela.\n\n"
                + "1. El Fire TV y el televisor deben estar en la misma WiFi.\n"
                + "2. En el televisor enciende «ADB ENABLE» (paso 1 del tutorial).");
        boton("Buscar mi televisor", () -> {
            mostrar("Buscando", "Mirando en tu WiFi…");
            enSegundoPlano(() -> {
                java.util.List<String> hallados = PasosFire.buscar(PasosFire.vecinos());
                if (hallados.isEmpty()) throw new Exception("No encontré el televisor.\n\nRevisa que esté en la misma WiFi y con «ADB ENABLE» en ON.");
                mostrar("Encontré esto", "Elige tu televisor. Si no es el correcto, no se cambia nada.");
                for (String d : hallados.subList(0, Math.min(4, hallados.size()))) boton(d, () -> enviar(d));
                boton("Volver", this::inicio);
            });
        });
    }

    private void enviar(String direccion) {
        mostrar("Enviando", "Conectando con el televisor…");
        enSegundoPlano(() -> {
            try (java.io.InputStream yo = new java.io.FileInputStream(getPackageCodePath())) {
                PasosFire.enviarAlTv(direccion, 5555, llave(), yo, this::linea, () -> linea(
                        "Si en el televisor sale «¿Permitir depuración?», dale a «Permitir» con el control del televisor. Tienes 3 minutos."));
            }
            mostrar("Listo", "La app ya se abrió en el televisor. Toma el control del televisor y dale a «Instalar todo».");
            boton("Volver", this::inicio);
        });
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
                p.prepararControl(adb);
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
                ? "Este modelo no es el que hemos probado, así que se instaló solo lo básico: los controles Samsung.\n\nReinicia para terminar."
                : "El televisor va a reiniciar DOS veces. No lo desenchufes: tarda unos 3 minutos.");
        boton("Reiniciar ahora", () -> enSegundoPlano(() -> { try (Adb adb = pasos().conectarRoot()) { adb.servicio("reboot:"); } }));
    }

    private void fire() {
        mostrar("Instalar en el Fire TV", "Es opcional: sirve para subir el volumen sin apuntar.\n\n"
                + "1. El televisor y el Fire TV deben estar en la misma WiFi.\n"
                + "2. En el Fire TV enciende «ADB Debugging» (Depuración ADB).");
        boton("Buscar mi Fire TV", () -> {
            mostrar("Buscando", "Mirando en tu WiFi…");
            enSegundoPlano(() -> {
                java.util.List<String> red = PasosFire.vecinos();
                if (red.isEmpty()) throw new Exception("El televisor no está conectado a la WiFi.");
                java.util.List<String> hallados = PasosFire.buscar(red);
                if (hallados.isEmpty()) throw new Exception("No encontré ningún Fire TV.\n\nRevisa que esté encendido, en la misma WiFi y con «ADB Debugging» en ON.");
                mostrar("Encontré esto", "Elige tu Fire TV. Su dirección sale en Configuración → Mi Fire TV → Acerca de → Red.");
                for (String d : hallados.subList(0, Math.min(4, hallados.size()))) boton(d, () -> instalarFire(d));
                boton("Volver", this::inicio);
            });
        });
        boton("Volver", this::inicio);
    }

    private void instalarFire(String direccion) {
        mostrar("Instalando en el Fire TV", "Conectando…");
        enSegundoPlano(() -> {
            Pasos p = pasos();
            byte[] pareja;
            String bt;
            try (Adb tv = p.conectarRoot()) {
                pareja = p.pareja(tv);
                bt = tv.shell("settings get secure bluetooth_address").salida;
            }
            PasosFire.instalar(direccion, llave(), pareja, bt, n -> getAssets().open(n), this::linea, () -> {
                linea("Ahora cambia el televisor a la entrada del Fire TV con tu control.\n\n"
                        + "Ahí sale «Allow USB debugging?» (¿Permitir depuración?): marca «Always allow» y dale a «Allow». Tienes 3 minutos.\n\n"
                        + "La instalación sigue sola. En un minuto prueba el volumen.");
            });
            mostrar("Listo", "Tapa la punta del control del Fire TV y sube el volumen: debe funcionar igual.");
            boton("Volver", this::inicio);
        });
    }

    private void confirmarRestaurar() {
        mostrar("¿Dejar como de fábrica?", "Vuelve todo lo original de ESTE televisor.");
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
