package panama.selectron.parche;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Instalaciones de un aparato a otro por WiFi. El televisor instala en el Fire TV. Fire OS no deja que una app del propio Fire use su ADB, pero sí desde fuera. */
public final class PasosFire {
    private static final String P = "com.john.volpuente.fire", T = "/data/local/tmp/";
    private static final String[] APPS = {"puente-fire.apk", "puente-ps5.apk", "puente-tvmenu.apk"};
    private PasosFire() {}

    /** Direcciones de la misma red de la casa (solo redes privadas, /24). */
    static List<String> vecinos() throws IOException {
        List<String> r = new ArrayList<>();
        for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!n.isUp() || n.isLoopback()) continue;
            for (InetAddress a : Collections.list(n.getInetAddresses())) {
                if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                String yo = a.getHostAddress(), base = yo.substring(0, yo.lastIndexOf('.') + 1);
                for (int i = 1; i < 255; i++) if (!yo.equals(base + i)) r.add(base + i);
            }
        }
        return r;
    }

    /** Los que tienen la depuración por red encendida. */
    public static List<String> buscar(List<String> direcciones) throws IOException {
        List<String> hallados = Collections.synchronizedList(new ArrayList<>());
        ExecutorService cola = Executors.newFixedThreadPool(48);
        for (String d : direcciones) cola.execute(() -> {
            try (Socket s = new Socket()) { s.connect(new InetSocketAddress(d, 5555), 1200); hallados.add(d); }
            catch (IOException ignorado) { }
        });
        cola.shutdown();
        try { cola.awaitTermination(30, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new IOException("Cancelado"); }
        Collections.sort(hallados);
        return hallados;
    }

    public static void instalar(String fire, KeyPair llave, byte[] pareja, String bluetooth, Pasos.Archivos archivos,
                                Pasos.Diario diario, Adb.Aviso aviso) throws IOException {
        if (pareja.length != 32) throw new IOException("Primero termina «Instalar todo» en el televisor.");
        if (!bluetooth.matches("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}")) throw new IOException("Enciende el Bluetooth del televisor y vuelve a intentar.");
        try (Adb adb = new Adb(fire, 5555, llave, 180000, aviso)) {
            if (!adb.shell("getprop ro.product.manufacturer").salida.equalsIgnoreCase("Amazon")) throw new IOException("Ese aparato no es un Fire TV. No se cambió nada.");
            // Se revisa antes de copiar nada: otra firma no se puede actualizar.
            for (String apk : APPS) {
                diario.linea("Instalando en el Fire TV: " + apk + "…");
                try (InputStream i = archivos.abrir(apk)) { adb.subir(i, T + apk, 0644); }
                String r = adb.shell("pm install -r " + T + apk + "; rm -f " + T + apk).salida;
                if (r.contains("UPDATE_INCOMPATIBLE")) throw new IOException("Este Fire TV ya tiene otra versión de la app JK. No se cambió nada.");
                if (!r.contains("Success")) throw new IOException("El Fire TV no aceptó " + apk + ": " + r);
            }
            Pasos.correr(adb, "pm grant " + P + " android.permission.READ_LOGS && settings put global jk_tv_bt " + bluetooth.toUpperCase(java.util.Locale.ROOT));
            adb.subir(new ByteArrayInputStream(pareja), T + "pareja.bin", 0600);
            Pasos.correr(adb, "content write --uri content://" + P + ".provision/pareja < " + T + "pareja.bin; rm -f " + T + "pareja.bin; "
                    + "content call --uri content://" + P + ".provision/pareja --method activar | grep -q huella");
            Pasos.correr(adb, "dumpsys deviceidle whitelist +" + P + " >/dev/null; am force-stop " + P + "; am start -n " + P + "/.StartActivity");
            // Después de force-stop: Android apaga la accesibilidad de una app cuando la fuerzan a cerrar.
            Pasos.correr(adb, "s=$(settings get secure enabled_accessibility_services); case \":$s:\" in *\":" + P + "/.Teclas:\"*|*\":" + P + "/" + P + ".Teclas:\"*) ;; "
                    + ":null:|::) settings put secure enabled_accessibility_services " + P + "/.Teclas ;; "
                    + "*) settings put secure enabled_accessibility_services \"$s:" + P + "/.Teclas\" ;; esac; settings put secure accessibility_enabled 1");
            diario.linea("Esperando el enlace por Bluetooth…");
            for (int i = 0; i < 40; i++) {
                Pasos.pausa(1000);
                if (adb.shell("dumpsys activity service " + P + "/.PuenteService").salida.contains("Acuses VP2=true")) return;
            }
            throw new IOException("Quedó instalado, pero todavía no enlaza por Bluetooth. Reinicia el Fire TV y prueba el volumen.");
        }
    }

    /** Al revés: esta misma app, abierta en el Fire TV, se copia al televisor y se abre allá. */
    public static void enviarAlTv(String tv, int puerto, KeyPair llave, InputStream miApk, Pasos.Diario diario, Adb.Aviso aviso) throws IOException {
        try (Adb adb = new Adb(tv, puerto, llave, 180000, aviso)) {
            if (!adb.shell("pm path com.cvte.tv.setting").salida.startsWith("package:")) throw new IOException("Ese aparato no es un televisor Wisdom Share. No se cambió nada.");
            diario.linea("Copiando la app al televisor…");
            adb.subir(miApk, T + "parche-jk.apk", 0644);
            String r = adb.shell("pm install -r " + T + "parche-jk.apk; rm -f " + T + "parche-jk.apk").salida;
            if (!r.contains("Success")) throw new IOException("El televisor no aceptó la app: " + r);
            Pasos.correr(adb, "am start -n panama.selectron.parche/.Principal");
        }
    }
}
