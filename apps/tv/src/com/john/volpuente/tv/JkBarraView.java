package com.john.volpuente.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Barra de volumen vertical JK (diseño aprobado el 15 dic, media/diseno/barra-jk-aprobada.html).
 * Línea fina a la derecha con «+» y «−»; a su izquierda, a media altura, bocina y el número;
 * el JK (logo adelgazado) se deforma en el número al cambiar el volumen (morph 0 = JK, 1 = número).
 * Todas las medidas son proporcionales al alto de la pantalla (u).
 */
public class JkBarraView extends View implements Indicador {
    public View vista() { return this; }
    /** Ventana: ancho y alto en múltiplos del alto de pantalla. */
    static final float ANCHO = 0.34f, ALTO = 0.62f;
    private static final String JK =
            "M0 163 L57 162 L57 0 L109 0 L109 60 L159 0 L228 0 L166 78 L159 88 L228 213 "
          + "L167 213 L123 132 L109 147 L109 185 L87 213 L0 213Z";

    private final Paint linea = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mas = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numero = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sombra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazoBocina = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path cuerpo = new Path(), onda1 = new Path(), onda2 = new Path();
    private final RectF r = new RectF();
    private Bitmap jk;

    private int volumen = 0, maximo = 100;
    private boolean silencio = false;
    private float morph = 0f;
    private float desde, meta;           // fracción 0..1 del relleno, con suavizado de 120 ms
    private long inicioNivel = -1;
    private float u = 0f;

    public JkBarraView(Context c) {
        super(c);
        linea.setColor(0x38FFFFFF);
        relleno.setColor(0xFFFFFFFF);
        mas.setColor(0xBFFFFFFF);
        mas.setTextAlign(Paint.Align.CENTER);
        mas.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        numero.setTextAlign(Paint.Align.CENTER);
        numero.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        sombra.setTextAlign(Paint.Align.CENTER);
        sombra.setTypeface(numero.getTypeface());
        trazoBocina.setStyle(Paint.Style.STROKE);
        trazoBocina.setStrokeCap(Paint.Cap.ROUND);
        trazoBocina.setStrokeJoin(Paint.Join.ROUND);
        trazoBocina.setColor(0xFFFFFFFF);
        // Bocina en un cuadro de 24 x 24 (se escala al dibujar).
        cuerpo.moveTo(4, 9.5f); cuerpo.rLineTo(0, 5); cuerpo.rLineTo(3.5f, 0);
        cuerpo.lineTo(12, 18.5f); cuerpo.rLineTo(0, -13); cuerpo.lineTo(7.5f, 9.5f); cuerpo.close();
        onda1.addArc(new RectF(12.14f - 3.8f, 12 - 3.8f, 12.14f + 3.8f, 12 + 3.8f), -41.1f, 82.2f);
        onda2.addArc(new RectF(12.6f - 7f, 12 - 7f, 12.6f + 7f, 12 + 7f), -45.6f, 91.2f);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        u = h / ALTO;                                   // alto de pantalla
        numero.setTextSize(0.076f * u);
        sombra.setTextSize(0.076f * u);
        mas.setTextSize(0.034f * u);
        trazoBocina.setStrokeWidth(1.25f);
        crearJk();
    }

    /** JK adelgazado por erosión (borde interior de 15 unidades de 228), como la máscara del diseño. */
    private void crearJk() {
        float alto = 0.62f * 0.085f * u;                 // 62 % del alto del glifo (8,5 % de u)
        float k = alto / 183f;
        int bw = Math.max(2, Math.round(198f * k)), bh = Math.max(2, Math.round(alto));
        if (jk != null) jk.recycle();
        jk = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(jk);
        c.scale(k, k);
        c.translate(-15, -15);
        Path p = trazarJk();
        Paint p1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        p1.setColor(0xFFFFFFFF);
        c.drawPath(p, p1);
        Paint p2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        p2.setStyle(Paint.Style.STROKE);
        p2.setStrokeWidth(30f);
        p2.setStrokeJoin(Paint.Join.MITER);
        p2.setStrokeMiter(3f);
        p2.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        c.drawPath(p, p2);
    }

    private static Path trazarJk() {
        Path p = new Path();
        String[] t = JK.replace("M", "").replace("L", " ").replace("Z", "").trim().split("\\s+");
        for (int i = 0; i + 1 < t.length; i += 2) {
            float x = Float.parseFloat(t[i]), y = Float.parseFloat(t[i + 1]);
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    public void prepararAparicion() {
        inicioNivel = -1;
        morph = 0f;
        setAlpha(1f);
    }

    public void prepararMorph() { }

    public void setVolumen(int v, int max, boolean mute) {
        int nuevoMax = Math.max(1, max);
        float fr = mute ? 0f : Math.min(1f, v / (float) nuevoMax);
        if (v != volumen || mute != silencio || nuevoMax != maximo) {
            long ahora = SystemClock.uptimeMillis();
            desde = inicioNivel < 0 ? fr : nivelEn(ahora);
            meta = fr;
            inicioNivel = ahora;
        }
        volumen = v; maximo = nuevoMax; silencio = mute;
        invalidate();
    }

    public void setMorph(float m) { morph = m; invalidate(); }

    private float nivelEn(long ahora) {
        if (inicioNivel < 0) return meta;
        float resto = 1f - Math.min(1f, (ahora - inicioNivel) / 120f);
        return meta + (desde - meta) * resto * resto;
    }

    @Override protected void onDraw(Canvas cv) {
        if (u <= 0) return;
        float w = getWidth(), h = getHeight();
        float x = w - 0.02f * u;                         // centro de la línea
        float alto = 0.46f * u, sup = (h - alto) / 2f, inf = sup + alto;
        float grosor = Math.max(1.5f, 0.0016f * u);
        // Línea y relleno.
        r.set(x - grosor / 2, sup, x + grosor / 2, inf);
        cv.drawRoundRect(r, grosor, grosor, linea);
        float ahora = nivelEn(SystemClock.uptimeMillis());
        if (ahora > 0.001f) {
            r.set(x - grosor / 2, inf - alto * ahora, x + grosor / 2, inf);
            cv.drawRoundRect(r, grosor, grosor, relleno);
        }
        if (SystemClock.uptimeMillis() - inicioNivel < 130) postInvalidateOnAnimation();
        // + y −
        float tm = mas.getTextSize();
        cv.drawText("+", x, sup - 0.032f * u + tm * 0.35f, mas);
        cv.drawText("−", x, inf + 0.032f * u + tm * 0.35f, mas);
        // Bocina + glifo, centrados a media altura, a la izquierda de la línea.
        float cy = h / 2f;
        float gw = 0.095f * u, bo = 0.072f * u, sep = 0.004f * u;
        float gDer = x - 0.026f * u;
        float gcx = gDer - gw / 2f;
        float bDer = gDer - gw - sep;
        // bocina
        cv.save();
        cv.translate(bDer - bo, cy - bo / 2f);
        float s = bo / 24f;
        cv.scale(s, s);
        trazoBocina.setStrokeWidth(1.25f);
        trazoBocina.setAlpha(255);
        cv.drawPath(cuerpo, trazoBocina);
        trazoBocina.setAlpha(!silencio && volumen > 0 ? 255 : 51);
        cv.drawPath(onda1, trazoBocina);
        trazoBocina.setAlpha(!silencio && volumen * 100 > 40 * maximo ? 255 : 51);
        cv.drawPath(onda2, trazoBocina);
        cv.restore();
        // JK que sale
        float m = morph, ease = m;
        if (m < 1f && jk != null) {
            cv.save();
            cv.translate(gcx, cy);
            cv.scale(1f + 0.5f * ease, 1f - 0.6f * ease);
            cv.skew(0.32f * ease, 0f);
            bmp.setAlpha(Math.round(128 * (1f - ease)));
            cv.drawBitmap(jk, -jk.getWidth() / 2f, -jk.getHeight() / 2f, bmp);
            cv.restore();
        }
        // número que entra
        if (m > 0f) {
            String t = silencio ? "×" : String.valueOf(volumen);
            float ye = -(numero.ascent() + numero.descent()) / 2f;
            cv.save();
            cv.translate(gcx, cy);
            cv.scale(0.4f + 0.6f * m, 1.5f - 0.5f * m);
            cv.skew(-0.32f * (1f - m), 0f);
            int a = Math.round(255 * m);
            sombra.setColor(0x80000000); sombra.setAlpha(Math.round(128 * m));
            cv.drawText(t, -1f, ye - 1f, sombra);
            sombra.setColor(0x38FFFFFF); sombra.setAlpha(Math.round(56 * m));
            cv.drawText(t, 1f, ye + 1f, sombra);
            numero.setColor(0xFFFFFFFF); numero.setAlpha(a);
            cv.drawText(t, 0f, ye, numero);
            cv.restore();
        }
    }
}
