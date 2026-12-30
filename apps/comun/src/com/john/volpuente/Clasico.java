package com.john.volpuente;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/** Formato RFCOMM de 2fd8a02. Un equipo antiguo solo recibe su saludo, órdenes y latidos P. */
public final class Clasico {
    public static final UUID CANAL = UUID.fromString("ae5eb803-3c16-4287-96b5-d07f2ab3ebc7");
    // Solo da forma al saludo; NO es un secreto. Las órdenes exigen la clave propia de cada pareja (Trama).
    private static final byte[] ANTERIOR = "jk-saludo-publico".getBytes(StandardCharsets.US_ASCII);
    public static final int NEGOCIAR = 0x4a32, DATOS = 0x4a33;
    public static final byte[] PING = {'P'};
    public final int id;
    public final char codigo;

    private Clasico(int id, char codigo) {
        this.id = id;
        this.codigo = codigo;
    }

    private static byte[] firma(long reto, int id, char codigo) {
        return Firma.firmar(ANTERIOR, ByteBuffer.allocate(14).putLong(reto)
                .putInt(id).putChar(codigo).array());
    }

    public static byte[] saludo(long reto) {
        return ByteBuffer.allocate(40).putLong(reto).put(firma(reto, -1, 'T')).array();
    }

    public static long leerSaludo(DataInputStream entrada) throws IOException {
        long reto = entrada.readLong();
        verificar(entrada, firma(reto, -1, 'T'));
        return reto;
    }

    public static byte[] mensaje(long reto, int id, char codigo) {
        return ByteBuffer.allocate(36).putShort((short) id).putChar(codigo)
                .put(firma(reto, id & 0xffff, codigo)).array();
    }

    public static Clasico leer(DataInputStream entrada, long reto) throws IOException {
        int id = entrada.readUnsignedShort();
        char codigo = entrada.readChar();
        verificar(entrada, firma(reto, id, codigo));
        return new Clasico(id, codigo);
    }

    private static void verificar(DataInputStream entrada, byte[] esperada) throws IOException {
        byte[] recibida = new byte[32];
        entrada.readFully(recibida);
        if (!MessageDigest.isEqual(recibida, esperada)) throw new IOException("Firma RFCOMM incorrecta");
    }
}
