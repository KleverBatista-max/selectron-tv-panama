import panama.selectron.parche.Adb;
import java.io.*; import java.nio.file.*; import java.security.*; import java.security.interfaces.*; import java.security.spec.*; import java.util.*;
/** Prueba el cliente contra un adbd de verdad ya autorizado. Uso: PruebaAdb host puerto llave_privada_adb */
public class PruebaAdb {
    static void ok(boolean b, String q) { System.out.println((b ? "OK    " : "FALLA ") + q); if (!b) System.exit(1); }
    public static void main(String[] a) throws Exception {
        String pem = new String(Files.readAllBytes(Paths.get(a[2]))).replaceAll("-----[^-]+-----|\\s", "");
        KeyFactory f = KeyFactory.getInstance("RSA");
        RSAPrivateCrtKey k = (RSAPrivateCrtKey) f.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
        KeyPair par = new KeyPair(f.generatePublic(new RSAPublicKeySpec(k.getModulus(), k.getPublicExponent())), k);
        java.lang.reflect.Method m = Adb.class.getDeclaredMethod("publica", RSAPublicKey.class); m.setAccessible(true);
        ok(new String(Files.readAllBytes(Paths.get(a[2] + ".pub"))).startsWith((String) m.invoke(null, par.getPublic())), "llave pública idéntica a la que genera adb");
        try (Adb adb = new Adb(a[0], Integer.parseInt(a[1]), par, 5000, () -> { System.out.println("pidió permiso"); System.exit(1); })) {
            Adb.Resultado r = adb.shell("id; getprop ro.product.model"); System.out.println(r.salida); ok(r.codigo == 0, "orden");
            ok(adb.shell("exit 7").codigo == 7, "código de salida");
            byte[] x = new byte[700001]; new Random(1).nextBytes(x);
            String t = "/data/local/tmp/prueba-parche.bin";
            adb.subir(new ByteArrayInputStream(x), t, 0644);
            ok(Arrays.equals(x, adb.leer(t)), "subir y releer 700 KB sin diferencias");
            ok(adb.shell("rm " + t).codigo == 0, "limpieza");
            if (a.length > 3) System.out.println("root: " + adb.servicio("root:"));
        }
    }
}
