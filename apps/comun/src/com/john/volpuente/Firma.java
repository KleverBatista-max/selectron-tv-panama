package com.john.volpuente;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class Firma {
    private Firma() {}

    public static byte[] derivar(byte[] raiz, String uso) {
        return firmar(raiz, ("VolPuente/2/" + uso).getBytes(StandardCharsets.US_ASCII));
    }

    public static byte[] firmar(byte[] clave, byte[] mensaje) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(clave, "HmacSHA256"));
            return mac.doFinal(mensaje);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC no disponible", e);
        }
    }
}
