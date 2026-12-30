import panama.selectron.parche.*; import java.io.*; import java.security.*; import java.util.*;
/** Manda la APK a un televisor real, como lo hace la app desde el Fire TV. Uso: PruebaEnviar IP PUERTO APK */
public class PruebaEnviar { public static void main(String[] a) throws Exception { KeyPairGenerator g=KeyPairGenerator.getInstance("RSA"); g.initialize(2048);
  try (InputStream i=new FileInputStream(a[2])) { PasosFire.enviarAlTv(a[0],Integer.parseInt(a[1]),g.generateKeyPair(),i,x->System.out.println("  · "+x),()->System.out.println("  · PIDE PERMISO")); System.out.println("RESULTADO listo"); }
  catch (IOException e) { System.out.println("RESULTADO "+e.getMessage()); } } }
