package panama.selectron.parche;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Agrega los códigos Samsung a la tabla que YA trae el televisor. Nunca la reemplaza por una ajena. */
public final class TablaIr {
    private TablaIr() {}
    private static final Pattern TECLA = Pattern.compile("<key\\s+value=\"(0x[0-9a-fA-F]{8})\"\\s+name=\"([A-Z0-9_]+)\"\\s*/>");
    private static final int MAXIMO = 200;

    /** jk=false: volumen normal, funciona sin ninguna app. jk=true: F10-F12, que solo entiende la app JK. */
    public static String combinar(String original, String samsung, boolean jk) {
        int fin = original.lastIndexOf("</other-key>");
        Map<String, String> hay = teclas(original), nuevas = teclas(samsung);
        if (fin < 0 || !original.contains("</key_xml>") || hay.size() < 10) throw new IllegalArgumentException("La tabla IR no tiene el formato esperado");
        StringBuilder s = new StringBuilder(original.substring(0, fin)).append("    <!-- Perfil Samsung (dirección 0x0707), agregado por el parche -->\n");
        for (Map.Entry<String, String> t : nuevas.entrySet()) {
            if (!hay.containsKey(t.getKey())) s.append("        <key value=\"").append(t.getKey()).append("\" name=\"").append(t.getValue()).append("\" />\n");
        }
        String r = s.append("    ").append(original.substring(fin)).toString();
        if (jk) r = f(f(f(r, "KEY_VOLUMEUP", "KEY_F10"), "KEY_VOLUMEDOWN", "KEY_F11"), "KEY_MUTE", "KEY_F12");
        if (teclas(r).size() > MAXIMO) throw new IllegalArgumentException("La tabla IR quedaría demasiado grande");
        return r;
    }

    /** Solo el control original (dirección 2f10) y el perfil Samsung (0707): los demás bloques son de fábrica. */
    private static String f(String s, String de, String a) {
        return s.replaceAll("(<key\\s+value=\"0x[0-9a-fA-F]{4}(?:2f10|0707)\"\\s+name=\")" + de + "\"", "$1" + a + "\"");
    }

    public static Map<String, String> teclas(String xml) {
        Map<String, String> m = new LinkedHashMap<>();
        Matcher t = TECLA.matcher(xml);
        while (t.find()) m.put(t.group(1).toLowerCase(java.util.Locale.ROOT), t.group(2));
        return m;
    }
}
