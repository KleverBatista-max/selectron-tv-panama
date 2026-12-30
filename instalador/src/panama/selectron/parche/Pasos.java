package panama.selectron.parche;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.MessageDigest;

/** Los pasos del parche, sin nada de pantalla. */
public final class Pasos {
    public interface Archivos { InputStream abrir(String nombre) throws IOException; }
    public interface Diario { void linea(String s); }
    static final String DIR = "/data/local/tmp/jk-parche/", GUION = "sh " + DIR + "parche.sh ";
    private static final String[] CARGA = {"parche.sh", "jkguardia.sh", "jkguardia.rc", "puenteteclado.sh", "puenteteclado.rc",
            "privapp-permissions-puente-tv.xml", "puente-tv.apk", "sin-barra.apk", "bootanimation.zip", "logo.jpg"};
    private final Archivos archivos;
    private final Diario diario;
    private final KeyPair llave;
    private final Adb.Aviso aviso;

    public Pasos(Archivos archivos, Diario diario, KeyPair llave, Adb.Aviso aviso) {
        this.archivos = archivos; this.diario = diario; this.llave = llave; this.aviso = aviso;
    }

    public Adb conectar() throws IOException { return new Adb("127.0.0.1", 5555, llave, 60000, aviso); }

    /** adbd se reinicia al cambiar a root, así que hay que volver a entrar. */
    public Adb conectarRoot() throws IOException {
        Adb adb = conectar();
        if (esRoot(adb)) return adb;
        diario.linea("Pidiendo permisos de administrador…");
        String r;
        try { r = adb.servicio("root:"); } finally { adb.close(); }
        IOException ultimo = new IOException(r);
        for (int i = 0; i < 15; i++) {
            pausa(1000);
            try {
                adb = conectar();
                if (esRoot(adb)) return adb;
                adb.close();
                if (r.contains("cannot")) break;
            } catch (IOException e) { ultimo = e; }
        }
        throw new IOException("Este televisor no da permisos de administrador. No se cambió nada. (" + ultimo.getMessage() + ")");
    }

    static boolean esRoot(Adb adb) throws IOException { return adb.shell("id -u").salida.equals("0"); }

    static void pausa(long ms) throws IOException {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Cancelado"); }
    }

    static String correr(Adb adb, String orden) throws IOException {
        Adb.Resultado r = adb.shell(orden);
        if (r.codigo != 0) throw new IOException(r.salida);
        return r.salida;
    }

    public String revisar(Adb adb) throws IOException {
        correr(adb, "mkdir -p " + DIR);
        subir(adb, "parche.sh");
        return correr(adb, GUION + "revisar");
    }

    private void subir(Adb adb, String nombre) throws IOException {
        try (InputStream i = archivos.abrir(nombre)) { adb.subir(i, DIR + nombre, 0644); }
    }

    /** Copia todo y pone la tabla IR de PRUEBA. Si nadie confirma en 90 s, el televisor vuelve solo a la anterior. */
    public void prepararControl(Adb adb, String codigo) throws IOException {
        diario.linea("Copiando archivos…");
        for (String n : CARGA) subir(adb, n);
        adb.subir(new ByteArrayInputStream(clave(codigo)), DIR + "pareja.bin", 0600);
        // Siempre se parte de la tabla de fábrica respaldada, nunca de una ya modificada.
        String original = new String(adb.leer(adb.shell("test -f /data/jk/original/listo").codigo == 0
                ? "/data/jk/original/key.xml" : "/cdata/project_id/1/ir/key.xml"), StandardCharsets.UTF_8);
        String samsung = texto("samsung.xml");
        adb.subir(bytes(TablaIr.combinar(original, samsung, false)), DIR + "ir-normal.xml", 0644);
        adb.subir(bytes(TablaIr.combinar(original, samsung, true)), DIR + "ir-jk.xml", 0644);
        diario.linea("Respaldando lo original y enseñando los códigos Samsung…");
        correr(adb, GUION + "ir");
    }

    public String instalar(Adb adb) throws IOException {
        correr(adb, GUION + "confirmar");
        diario.linea("Instalando el resto…");
        return correr(adb, GUION + "instalar");
    }

    public void restaurar(Adb adb) throws IOException {
        subir(adb, "parche.sh");
        correr(adb, GUION + "restaurar");
    }

    static InputStream bytes(String s) { return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)); }

    String texto(String nombre) throws IOException {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        try (InputStream i = archivos.abrir(nombre)) { byte[] t = new byte[8192]; for (int n; (n = i.read(t)) > 0; ) b.write(t, 0, n); }
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    static final String LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";   // sin 0/O ni 1/I/L

    public static String codigoNuevo() {
        java.security.SecureRandom r = new java.security.SecureRandom();
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 12; i++) s.append(LETRAS.charAt(r.nextInt(LETRAS.length())));
        return s.toString();
    }

    public static String limpiar(String codigo) { return codigo.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", ""); }

    /** La misma cuenta en el TV y en el Fire: del código corto sale la clave de 32 bytes que los empareja. */
    public static byte[] clave(String codigo) throws IOException {
        String c = limpiar(codigo);
        if (c.length() != 12) throw new IOException("El código tiene 12 letras y números");
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] k = d.digest(("selectron-jk:" + c).getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < 100000; i++) k = d.digest(k);
            return k;
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }
}
