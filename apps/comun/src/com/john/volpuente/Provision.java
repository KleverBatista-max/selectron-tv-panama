package com.john.volpuente;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;

/** Solo la administración local puede escribir. La clave nunca viaja en argumentos o respuestas. */
public final class Provision extends ContentProvider {
    private static File archivo(Context contexto, String nombre) {
        return new File(contexto.createDeviceProtectedStorageContext().getFilesDir(), nombre);
    }

    public static byte[] leer(Context contexto) {
        try {
            File clave = archivo(contexto, "pareja");
            if (!clave.isFile() || clave.length() != 32) return null;
            byte[] datos = Files.readAllBytes(clave.toPath());
            return datos.length == 32 ? datos : null;
        } catch (IOException | RuntimeException e) {
            Log.w("VolPuente", "Clave de pareja no disponible", e);
            return null;
        }
    }

    private static void comprobar() {
        int uid = Binder.getCallingUid();
        if (uid != 0 && uid != 2000) throw new SecurityException("Solo administración local");
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String modo) throws FileNotFoundException {
        comprobar();
        if (!"w".equals(modo) || !"/pareja".equals(uri.getPath())) {
            throw new FileNotFoundException("Solo escritura de la clave de pareja");
        }
        return ParcelFileDescriptor.open(archivo(getContext(), "nueva"),
                ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE
                        | ParcelFileDescriptor.MODE_TRUNCATE);
    }

    @Override public Bundle call(String metodo, String arg, Bundle extras) {
        comprobar();
        if (!"activar".equals(metodo)) throw new IllegalArgumentException("Método no admitido");
        try {
            File temporal = archivo(getContext(), "nueva");
            if (temporal.length() != 32) throw new IOException("Longitud de clave incorrecta");
            Files.move(temporal.toPath(), archivo(getContext(), "pareja").toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            byte[] clave = leer(getContext());
            if (clave == null) throw new IOException("No se pudo releer la clave");
            StringBuilder huella = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(clave)) {
                huella.append(String.format("%02x", b & 255));
            }
            Bundle resultado = new Bundle();
            resultado.putString("huella", huella.toString());
            return resultado;
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo instalar la clave", e);
        }
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
}
