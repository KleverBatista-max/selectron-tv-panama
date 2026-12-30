package com.john.volpuente;

import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class Diagnostico {
    private Diagnostico() {}

    public static boolean permiso(Context c, String nombre) {
        return c.checkSelfPermission("android.permission." + nombre) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean bluetoothPermitido(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.getApplicationInfo().targetSdkVersion < 31
                || permiso(c, "BLUETOOTH_CONNECT");
    }

    public static boolean grupoLog() {
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/self/status"))) {
            String linea;
            while ((linea = in.readLine()) != null) {
                if (!linea.startsWith("Groups:")) continue;
                for (String grupo : linea.split("\\s+")) if ("1007".equals(grupo)) return true;
            }
        } catch (IOException | RuntimeException e) {
            Log.w("VolPuente", "No se pudo verificar el grupo de lectura", e);
        }
        return false;
    }

    public static boolean bluetoothActivo(Context c) {
        try {
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            return bluetoothPermitido(c) && bt != null && bt.isEnabled();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * Revisa los permisos 8 s después de arrancar: al reinstalar, Android apaga la accesibilidad y el
     * instalador o el guardián la vuelven a encender unos segundos después. Avisar al instante daba
     * una falsa alarma de «Falta accesibilidad».
     */
    public static void mostrar(Context c, boolean tv, boolean iniciada) {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> revisar(c, tv, iniciada), 8000);
    }

    private static void revisar(Context c, boolean tv, boolean iniciada) {
        Inicio.intentar("Diagnóstico local", () -> {
            List<String> faltan = new ArrayList<>();
            if (!iniciada) faltan.add("servicio en primer plano");
            if (!bluetoothPermitido(c)) faltan.add("BLUETOOTH_CONNECT");
            else if (!bluetoothActivo(c)) faltan.add("Bluetooth encendido");
            if (tv) {
                if (!permiso(c, "WRITE_SECURE_SETTINGS")) faltan.add("WRITE_SECURE_SETTINGS");
                if (!Settings.canDrawOverlays(c)) faltan.add("permiso de ventana");
                if (Settings.Secure.getInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED,
                        0) != 1) faltan.add("accesibilidad");
            } else {
                if (!permiso(c, "READ_LOGS")) faltan.add("READ_LOGS");
                else if (!grupoLog()) faltan.add("reiniciar el proceso para leer teclas");
            }
            if (Provision.leer(c) == null) faltan.add("clave local del respaldo");
            if (faltan.isEmpty()) return;
            String mensaje = "Puente JK. Falta " + String.join(", ", faltan)
                    + ". Repite el instalador del " + (tv ? "TV" : "Fire TV") + ".";
            Log.w("VolPuente", mensaje);
            Toast.makeText(c.getApplicationContext(), mensaje, Toast.LENGTH_LONG).show();
        });
    }
}
