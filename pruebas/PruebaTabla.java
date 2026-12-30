import panama.selectron.parche.TablaIr; import java.nio.file.*; import java.util.*;
public class PruebaTabla { static String l(String f) throws Exception { return new String(Files.readAllBytes(Paths.get(f)), "UTF-8"); }
 public static void main(String[] a) throws Exception {
  String o=l(a[0]), s=l(a[1]), n=TablaIr.combinar(o,s,false), j=TablaIr.combinar(o,s,true);
  javax.xml.parsers.DocumentBuilder b=javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder();
  for(String x:new String[]{n,j}) b.parse(new java.io.ByteArrayInputStream(x.getBytes("UTF-8")));
  Files.write(Paths.get(a[2]),n.getBytes("UTF-8")); Files.write(Paths.get(a[3]),j.getBytes("UTF-8"));
  Map<String,String> to=TablaIr.teclas(o), tn=TablaIr.teclas(n);
  for(String k:to.keySet()) if(!to.get(k).equals(tn.get(k))) throw new Error("la tabla normal cambió "+k);
  if(!TablaIr.combinar(n,s,false).equals(n) && !TablaIr.teclas(TablaIr.combinar(n,s,false)).equals(tn)) throw new Error("repetir cambia");
  try{ TablaIr.combinar("<html>",s,false); throw new Error("aceptó basura"); }catch(IllegalArgumentException e){}
  System.out.println("OK    tabla normal: "+to.size()+" teclas originales intactas + "+(tn.size()-to.size())+" Samsung");
  if(a.length>4){ Map<String,String> r=TablaIr.teclas(l(a[4])), t=TablaIr.teclas(j); Set<String> d=new TreeSet<>(); for(String k:r.keySet()) if(!r.get(k).equals(t.get(k))) d.add(k+" "+r.get(k)+"/"+t.get(k)); for(String k:t.keySet()) if(!r.containsKey(k)) d.add("sobra "+k);
   System.out.println((d.isEmpty()?"OK    ":"FALLA ")+"tabla JK igual a la que lleva funcionando en el TV de John "+d); }
 }}
