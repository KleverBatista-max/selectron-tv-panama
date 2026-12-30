import panama.selectron.parche.*; import java.nio.file.*; import java.security.*; import java.util.zip.*;
/** Corre los MISMOS pasos que la app, con los archivos que van dentro de la APK. */
public class PruebaPasos { public static void main(String[] a) throws Exception {
  KeyPairGenerator g=KeyPairGenerator.getInstance("RSA"); g.initialize(2048); ZipFile z=new ZipFile(a[0]);
  Pasos p=new Pasos(n->z.getInputStream(z.getEntry("assets/"+n)), s->System.out.println("  · "+s), g.generateKeyPair(), ()->{});
  if(a[1].equals("instalar")){ try(Adb d=p.conectarRoot()){ System.out.println("  "+p.revisar(d).replace('\n',' ')); p.prepararControl(d,Pasos.codigoNuevo()); }
    try(Adb d=p.conectarRoot()){ System.out.println("  "+p.instalar(d)); } }
  else try(Adb d=p.conectarRoot()){ p.restaurar(d); }
}}
