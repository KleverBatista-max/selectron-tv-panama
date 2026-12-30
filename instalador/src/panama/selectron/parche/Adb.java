package panama.selectron.parche;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import javax.crypto.Cipher;

/** Cliente ADB mínimo: una conexión y un canal a la vez. Habla con el adbd del propio aparato. */
public final class Adb implements Closeable {
    static final int CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f,
            OKAY = 0x59414b4f, CLSE = 0x45534c43, WRTE = 0x45545257;
    private static final int VERSION = 0x01000000, MAXIMO = 256 * 1024;
    // DigestInfo de SHA-1: el reto de adbd (20 bytes) se firma como si ya fuera el resumen.
    private static final byte[] PREFIJO = {0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e, 0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14};

    public interface Aviso { void pedirPermiso(); }

    public static final class Resultado {
        public final int codigo;
        public final String salida;
        Resultado(int codigo, String salida) { this.codigo = codigo; this.salida = salida; }
    }

    private final Socket socket = new Socket();
    private final DataInputStream entrada;
    private final OutputStream salida;
    private int maximo = 4096, siguiente = 1;
    private int orden, arg0, arg1;
    private byte[] datos;

    public Adb(String host, int puerto, KeyPair llave, int esperaPermisoMs, Aviso aviso) throws IOException {
        try {
            socket.connect(new InetSocketAddress(host, puerto), 4000);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(10000);
            entrada = new DataInputStream(socket.getInputStream());
            salida = socket.getOutputStream();
            enviar(CNXN, VERSION, MAXIMO, "host::parche\0".getBytes(StandardCharsets.UTF_8));
            boolean firmado = false, publica = false;
            while (true) {
                recibir();
                if (orden == CNXN) { maximo = Math.min(arg1, MAXIMO); break; }
                if (orden != AUTH || arg0 != 1) throw new IOException("Respuesta de ADB inesperada");
                if (!firmado) {
                    enviar(AUTH, 2, 0, firmar((RSAPrivateKey) llave.getPrivate(), datos));
                    firmado = true;
                } else if (!publica) {
                    enviar(AUTH, 3, 0, (publica((RSAPublicKey) llave.getPublic()) + " parche@tv\0").getBytes(StandardCharsets.UTF_8));
                    publica = true;
                    if (aviso != null) aviso.pedirPermiso();
                    socket.setSoTimeout(esperaPermisoMs);
                } else throw new IOException("ADB no aceptó la llave");
            }
            socket.setSoTimeout(120000);
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    static byte[] firmar(RSAPrivateKey llave, byte[] reto) throws IOException {
        try {
            Cipher c = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            c.init(Cipher.ENCRYPT_MODE, llave);
            c.update(PREFIJO);
            return c.doFinal(reto);
        } catch (java.security.GeneralSecurityException e) { throw new IOException("No se pudo firmar", e); }
    }

    /** Formato propio de Android para la llave pública (RSA de 2048 bits). */
    static String publica(RSAPublicKey llave) {
        BigInteger n = llave.getModulus(), r32 = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64);
        b.putInt(r32.subtract(n.modInverse(r32)).intValue());
        invertido(b, n);
        invertido(b, BigInteger.ONE.shiftLeft(4096).mod(n));
        b.putInt(llave.getPublicExponent().intValue());
        return Base64.getEncoder().encodeToString(b.array());
    }

    private static void invertido(ByteBuffer b, BigInteger v) {
        byte[] x = v.toByteArray();
        for (int i = 0; i < 256; i++) b.put(i < x.length ? x[x.length - 1 - i] : 0);
    }

    private void enviar(int orden, int a, int b, byte[] d) throws IOException {
        int suma = 0;
        for (byte x : d) suma += x & 255;
        ByteBuffer m = ByteBuffer.allocate(24 + d.length).order(ByteOrder.LITTLE_ENDIAN);
        m.putInt(orden).putInt(a).putInt(b).putInt(d.length).putInt(suma).putInt(~orden).put(d);
        salida.write(m.array());
        salida.flush();
    }

    private void recibir() throws IOException {
        byte[] c = new byte[24];
        entrada.readFully(c);
        ByteBuffer m = ByteBuffer.wrap(c).order(ByteOrder.LITTLE_ENDIAN);
        orden = m.getInt(); arg0 = m.getInt(); arg1 = m.getInt();
        int largo = m.getInt();
        m.getInt();
        if (m.getInt() != ~orden || largo < 0 || largo > 1024 * 1024) throw new IOException("Mensaje de ADB dañado");
        datos = new byte[largo];
        entrada.readFully(datos);
    }

    private final class Canal implements Closeable {
        final int local = siguiente++;
        int remoto;
        boolean cerrado;
        private final ByteArrayOutputStream leido = new ByteArrayOutputStream();

        Canal(String servicio) throws IOException {
            enviar(OPEN, local, 0, (servicio + "\0").getBytes(StandardCharsets.UTF_8));
            while (remoto == 0 && !cerrado) paso();
            if (cerrado) throw new IOException("ADB rechazó: " + servicio.split(":")[0]);
        }

        /** Atiende un mensaje. Devuelve true si era el acuse de este canal. */
        boolean paso() throws IOException {
            recibir();
            if (arg1 != local) return false;            // resto de un canal anterior
            if (orden == OKAY) { remoto = arg0; return true; }
            if (orden == WRTE) { leido.write(datos); enviar(OKAY, local, arg0, new byte[0]); }
            else if (orden == CLSE) cerrado = true;
            return false;
        }

        void escribir(byte[] d, int largo) throws IOException {
            for (int i = 0; i < largo; ) {
                int n = Math.min(maximo, largo - i);
                enviar(WRTE, local, remoto, java.util.Arrays.copyOfRange(d, i, i + n));
                while (!paso()) if (cerrado) throw new IOException("ADB cerró la transferencia");
                i += n;
            }
        }

        byte[] todo() throws IOException {
            while (!cerrado) paso();
            return leido.toByteArray();
        }

        @Override public void close() throws IOException { if (!cerrado) enviar(CLSE, local, remoto, new byte[0]); }
    }

    /** Servicio simple (root:, unroot:, reboot:). adbd puede colgar al reiniciarse: no es un error. */
    public String servicio(String nombre) throws IOException {
        ByteArrayOutputStream parcial = new ByteArrayOutputStream();
        try (Canal c = new Canal(nombre)) {
            try { parcial.write(c.todo()); } catch (IOException e) { parcial.write(c.leido.toByteArray()); }
        } catch (IOException e) { if (parcial.size() == 0 && !nombre.startsWith("reboot")) throw e; }
        return new String(parcial.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    public Resultado shell(String orden) throws IOException {
        String marca = "__FIN_" + siguiente + "=";
        try (Canal c = new Canal("exec:( " + orden + "\n) 2>&1; echo \"" + marca + "$?\"")) {
            String s = new String(c.todo(), StandardCharsets.UTF_8);
            int i = s.lastIndexOf(marca);
            if (i < 0) throw new IOException("La orden no terminó: " + s.trim());
            return new Resultado(Integer.parseInt(s.substring(i + marca.length()).trim()), s.substring(0, i).trim());
        }
    }

    public byte[] leer(String ruta) throws IOException {
        try (Canal c = new Canal("exec:cat '" + ruta + "'")) { return c.todo(); }
    }

    public void subir(InputStream origen, String ruta, int modo) throws IOException {
        try (Canal c = new Canal("sync:")) {
            byte[] destino = (ruta + "," + (0100000 | modo)).getBytes(StandardCharsets.UTF_8);
            c.escribir(paquete("SEND", destino.length, destino, destino.length), 8 + destino.length);
            byte[] trozo = new byte[64 * 1024];
            for (int n; (n = origen.read(trozo)) > 0; ) c.escribir(paquete("DATA", n, trozo, n), 8 + n);
            c.escribir(paquete("DONE", (int) (System.currentTimeMillis() / 1000), trozo, 0), 8);
            while (c.leido.size() < 8 && !c.cerrado) c.paso();
            String r = new String(c.leido.toByteArray(), StandardCharsets.UTF_8);
            if (!r.startsWith("OKAY")) throw new IOException("No se pudo copiar " + ruta + ": " + r);
        }
    }

    private static byte[] paquete(String id, int valor, byte[] d, int largo) {
        ByteBuffer b = ByteBuffer.allocate(8 + largo).order(ByteOrder.LITTLE_ENDIAN);
        return b.put(id.getBytes(StandardCharsets.US_ASCII)).putInt(valor).put(d, 0, largo).array();
    }

    @Override public void close() { try { socket.close(); } catch (IOException ignorado) { } }
}
