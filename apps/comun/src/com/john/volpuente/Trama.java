package com.john.volpuente;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Arrays;

/** Mensaje VP2. Los tiempos son duraciones restantes, nunca horas absolutas del otro equipo. */
public final class Trama {
    public static final int PUERTO = 47800;
    private static final int CABECERA = 3 + 1 + 8 * 3 + 1 + 4;
    public static final int TAMANO = CABECERA + 32;
    public final char tipo, codigo;
    public final long reto, origen, id;
    public final int plazo;

    public Trama(char tipo, long reto, long origen, long id, char codigo, int plazo) {
        this.tipo = tipo;
        this.reto = reto;
        this.origen = origen;
        this.id = id;
        this.codigo = codigo;
        this.plazo = plazo;
    }

    public static int vida(char codigo) {
        return codigo == 'H' || codigo == 'I' ? 5000 : 750;
    }

    public boolean ordenValida() {
        return "UDMHIabcdefJK".indexOf(codigo) >= 0 && plazo > 0 && plazo <= vida(codigo);
    }

    public boolean corresponde(Trama otra) {
        return otra != null && origen == otra.origen && id == otra.id && codigo == otra.codigo;
    }

    public boolean acusa(Trama orden) {
        return "ADF".indexOf(tipo) >= 0 && corresponde(orden) && reto == orden.reto;
    }

    public Trama respuesta(char resultado) {
        return new Trama(resultado, reto, origen, id, codigo, 0);
    }

    public byte[] codificar(byte[] clave) {
        ByteBuffer datos = ByteBuffer.allocate(TAMANO);
        datos.put((byte) 'V').put((byte) 'P').put((byte) '2').put((byte) tipo)
                .putLong(reto).putLong(origen).putLong(id).put((byte) codigo).putInt(plazo);
        return datos.put(Firma.firmar(clave, Arrays.copyOf(datos.array(), CABECERA))).array();
    }

    public static Trama decodificar(byte[] datos, int longitud, byte[] clave) {
        if (clave == null || longitud != TAMANO || datos.length < TAMANO
                || datos[0] != 'V' || datos[1] != 'P' || datos[2] != '2') return null;
        if (!MessageDigest.isEqual(Arrays.copyOfRange(datos, CABECERA, TAMANO),
                Firma.firmar(clave, Arrays.copyOf(datos, CABECERA)))) return null;
        ByteBuffer b = ByteBuffer.wrap(datos);
        b.position(3);
        return new Trama((char) b.get(), b.getLong(), b.getLong(), b.getLong(), (char) b.get(), b.getInt());
    }

    public static Trama leer(DataInputStream entrada, int primero, byte[] clave, long reto)
            throws IOException {
        byte[] datos = new byte[TAMANO];
        datos[0] = (byte) primero;
        entrada.readFully(datos, 1, TAMANO - 1);
        Trama trama = decodificar(datos, TAMANO, clave);
        if (trama == null || trama.reto != reto) throw new IOException("Respuesta de otra sesión");
        return trama;
    }
}
