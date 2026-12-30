import panama.selectron.parche.*; import java.nio.file.*; import java.security.*; import java.security.interfaces.*; import java.security.spec.*; import java.util.*; import java.util.zip.*;
/** Corre los MISMOS pasos que la app contra un Fire TV real. Uso: PruebaFire IP APK MAC pareja.bin [llave_adb] (sin llave: una nueva, saldrá la ventana de permiso) */
public class PruebaFire { public static void main(String[] a) throws Exception {
  KeyPair k;
  if (a.length > 4) { KeyFactory f=KeyFactory.getInstance("RSA"); RSAPrivateCrtKey p=(RSAPrivateCrtKey)f.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(new String(Files.readAllBytes(Paths.get(a[4]))).replaceAll("-----[^-]+-----|\\s",""))));
    k=new KeyPair(f.generatePublic(new RSAPublicKeySpec(p.getModulus(),p.getPublicExponent())),p); }
  else { KeyPairGenerator g=KeyPairGenerator.getInstance("RSA"); g.initialize(2048); k=g.generateKeyPair(); }
  System.out.println("buscar: "+PasosFire.buscar(Arrays.asList(a[0],"127.0.0.9")));
  ZipFile z=new ZipFile(a[1]);
  try { PasosFire.instalar(a[0],k,Files.readAllBytes(Paths.get(a[3])),a[2],n->z.getInputStream(z.getEntry("assets/"+n)),x->System.out.println("  · "+x),()->System.out.println("  · PIDE PERMISO")); System.out.println("RESULTADO listo"); }
  catch (java.io.IOException e) { System.out.println("RESULTADO "+e.getMessage()); }
}}
