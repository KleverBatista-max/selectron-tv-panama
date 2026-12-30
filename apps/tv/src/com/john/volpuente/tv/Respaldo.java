package com.john.volpuente.tv;

import com.john.volpuente.Firma;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

/** Respaldo de nivel y silencio ligado a esta pareja. Nunca contiene la clave. */
final class Respaldo {
    private final byte[] clave;

    Respaldo(byte[] raiz) { clave = Firma.derivar(raiz, "altavoz"); }

    String codificar(Volumen elegido) {
        byte[] datos = ByteBuffer.allocate(5).putInt(elegido.nivel)
                .put((byte) (elegido.silencio ? 1 : 0)).array();
        return Base64.getEncoder().encodeToString(ByteBuffer.allocate(37)
                .put(datos).put(Firma.firmar(clave, datos)).array());
    }

    Volumen leer(String texto) {
        if (texto == null || texto.length() != 52) return null;
        try {
            byte[] datos = Base64.getDecoder().decode(texto);
            if (datos.length != 37 || !MessageDigest.isEqual(Arrays.copyOfRange(datos, 5, 37),
                    Firma.firmar(clave, Arrays.copyOf(datos, 5)))) return null;
            return new Volumen(ByteBuffer.wrap(datos).getInt(), datos[4] == 1);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
