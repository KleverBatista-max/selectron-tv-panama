package com.john.volpuente.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Indicador de volumen JK: el anillo de rayitas se enciende según el volumen
 * y el JK del centro se transforma en el número mientras cambia (morph 0 = JK, 1 = número).
 */
public class JkVolumenView extends View implements Indicador {
    public View vista() { return this; }
    private static final int RAYITAS = 60;
    private static final int PUNTOS = 128;

    private final android.animation.ArgbEvaluator tinte = new android.animation.ArgbEvaluator();
    private final Paint fondo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rayita = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numero = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint estela = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cabeza = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ovaloEstela = new RectF();
    private final Paint bocinaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bocina = new Path();
    private android.graphics.SweepGradient barridoDegradado;
    private final android.graphics.Matrix giroDegradado = new android.graphics.Matrix();
    private final Paint sombraGlifo = new Paint(), luzGlifo = new Paint(), cuerpoGlifo = new Paint();
    private final Path figura = new Path();
    private final int[] colores=new int[RAYITAS];
    private final float[] lineas=new float[RAYITAS*4];
    private final Path[] sectores = new Path[RAYITAS];
    private Bitmap fondoConRayitas;
    private Bitmap rayitasEncendidas;
    private float desde, meta;
    private long inicioNivel = -1;
    private boolean pendiente = true;
    private final List<Contorno> jkContornos = new ArrayList<>();
    private final Path jkGlifo = new Path(), jkFinal = new Path();
    private final List<Contorno> destino = new ArrayList<>();
    private final List<Contorno> origenes = new ArrayList<>();   // origen de cada destino (null = crece desde su centro)
    private final List<Contorno> sobrantes = new ArrayList<>();  // trazos del JK que se encogen hasta desaparecer
    private final Matrix escalaGlifo = new Matrix();
    private final RectF limitesGlifo = new RectF();
    private final PathMeasure medida = new PathMeasure();

    private int volumen = 0;
    private int maximo = 100;
    private boolean silencio = false;
    private float morph = 0f;

    public JkVolumenView(Context c) {
        super(c);
        fondo.setColor(0xFF0B0D12);
        rayita.setColor(Color.WHITE);
        rayita.setStrokeCap(Paint.Cap.ROUND);
        numero.setColor(Color.WHITE);
        for (Paint g : new Paint[]{sombraGlifo, luzGlifo, cuerpoGlifo}) {
            g.setAntiAlias(true);
            g.setStyle(Paint.Style.FILL_AND_STROKE);
            g.setStrokeJoin(Paint.Join.ROUND);         // esquinas suavizadas
        }
        sombraGlifo.setColor(0x4A000000);              // sombra interior (arriba-izquierda)
        luzGlifo.setColor(0x5CFFFFFF);                 // reborde de luz (abajo-derecha)
        cuerpoGlifo.setColor(0xC4FFFFFF);              // cuerpo ~77 % opaco: se ve el vidrio
        numero.setTextAlign(Paint.Align.CENTER);
        numero.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));   // fino y elegante (como el LG)
        // JK v5: escrito con la misma letra fina de los números (antes era el sello macizo).
        crearJk(jkGlifo);
        medida.setPath(jkGlifo, true);
        do {
            if (medida.getLength() > 0f) jkContornos.add(new Contorno(medida));
        } while (medida.nextContour());
        actualizarNumero();
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        actualizarNumero();
        if (w == 0 || h == 0) return;
        float r = Math.min(w, h) * .5f;
        float cx = w * .5f, cy = h * .5f;
        fondoConRayitas = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        rayitasEncendidas = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas base = new Canvas(fondoConRayitas);
        Canvas encendidas = new Canvas(rayitasEncendidas);
        // Vidrio líquido: velo oscuro ligero (para que lo blanco se lea sobre cualquier escena),
        // brillo blanco translúcido en degradé, borde de luz y reflejos. Sin relleno opaco.
        Paint luz = new Paint(Paint.ANTI_ALIAS_FLAG);
        luz.setStyle(Paint.Style.STROKE);
        luz.setStrokeCap(Paint.Cap.ROUND);
        // Borde suave (14 dic): sin aro oscuro duro. Sombra difusa por fuera, que separa del fondo claro
        // sin dibujar una línea, y un filo de luz que se desvanece de arriba-izquierda a abajo-derecha.
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeWidth(r * .022f);
        halo.setColor(0x38000000);
        halo.setMaskFilter(new android.graphics.BlurMaskFilter(r * .014f, android.graphics.BlurMaskFilter.Blur.NORMAL));
        base.drawCircle(cx, cy, r * .972f, halo);
        Paint velo = new Paint(Paint.ANTI_ALIAS_FLAG);
        velo.setColor(0x47101625);
        base.drawCircle(cx, cy, r * 0.99f, velo);
        fondo.setShader(new android.graphics.RadialGradient(cx - .34f*r, cy - .46f*r, 1.55f*r,
            new int[]{0x52FFFFFF,0x26FFFFFF,0x0FFFFFFF},new float[]{0,.5f,1},
            android.graphics.Shader.TileMode.CLAMP));
        base.drawCircle(cx, cy, r * 0.99f, fondo);
        Paint filo = new Paint(Paint.ANTI_ALIAS_FLAG);
        filo.setStyle(Paint.Style.STROKE);
        filo.setStrokeWidth(r * .011f);
        filo.setShader(new android.graphics.LinearGradient(cx - .7f*r, cy - .7f*r, cx + .7f*r, cy + .7f*r,
            new int[]{0xA6FFFFFF, 0x4CFFFFFF, 0x70FFFFFF}, new float[]{0f, .6f, 1f},
            android.graphics.Shader.TileMode.CLAMP));
        base.drawCircle(cx, cy, r * .978f, filo);
        luz.setStrokeWidth(r * .030f);
        luz.setColor(0xB3FFFFFF);                      // reflejo brillante arriba a la izquierda
        base.drawArc(new RectF(cx - r*.93f, cy - r*.93f, cx + r*.93f, cy + r*.93f), 198f, 62f, false, luz);
        luz.setColor(0x40FFFFFF);                      // reflejo suave abajo a la derecha
        base.drawArc(new RectF(cx - r*.93f, cy - r*.93f, cx + r*.93f, cy + r*.93f), 18f, 52f, false, luz);
        luz.setStrokeWidth(r * .008f);
        luz.setColor(0x2EFFFFFF);                      // anillo fino interior (bisel)
        base.drawArc(new RectF(cx - r*.70f, cy - r*.70f, cx + r*.70f, cy + r*.70f), 0f, 360f, false, luz);
        barridoDegradado = null;                       // se recrea con el tamaño nuevo
        rayita.setStrokeWidth(r * .034f);
        RectF limites = new RectF(cx - r, cy - r, cx + r, cy + r);
        for(int i=0;i<RAYITAS;i++){
            float paso = 360f / RAYITAS;
            double a=Math.toRadians(-90+i*paso);
            float x=(float)Math.cos(a)*r,y=(float)Math.sin(a)*r;
            colores[i]=(int)tinte.evaluate(i/60f,0xff83f5eb,0xffc7a4ff);
            lineas[4*i]=cx+.798f*x; lineas[4*i+1]=cy+.798f*y;
            lineas[4*i+2]=cx+.918f*x; lineas[4*i+3]=cy+.918f*y;
            sombrearRayita(base, i, r);
            dibujarRayita(base, i, 80);
            dibujarRayita(encendidas, i, 222);
            if (i > 0) {
                Path sector = new Path();
                sector.moveTo(cx, cy);
                sector.arcTo(limites, -90f - paso * .5f, i * paso, false);
                sector.close();
                sectores[i] = sector;
            }
        }
    }

    public void prepararAparicion() {
        inicioNivel = -1;
        morph = 0f;
        setAlpha(1f);
    }

    public void setVolumen(int v, int max, boolean mute) {
        boolean cambioFigura = volumen != v || silencio != mute;
        int nuevoMaximo = Math.max(1, max);
        if (cambioFigura || maximo != nuevoMaximo) {
            long ahora = SystemClock.uptimeMillis();
            float nuevoNivel = mute ? 0f : RAYITAS * (float) v / nuevoMaximo;
            desde = inicioNivel < 0 ? nuevoNivel : nivelEn(ahora);
            meta = nuevoNivel;
            inicioNivel = ahora;
        }
        volumen = v;
        maximo = nuevoMaximo;
        silencio = mute;
        if (cambioFigura) {
            pendiente = true;
            actualizarNumero();
        }
        invalidate();
    }

    private float nivelEn(long ahora) {
        if (inicioNivel < 0) return meta;
        float restante = 1f - Math.min(1f, (ahora - inicioNivel) / 125f);
        return meta + (desde - meta) * restante * restante;
    }

    public void prepararMorph() {
        // Un toque puede invertir una transición en curso. Mantener su contorno
        // hasta llegar a JK o al número evita que cambie de forma de golpe.
        if (pendiente && (morph == 0f || morph == 1f)) prepararDestino();
    }

    public void setMorph(float m) {
        morph = m;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        float s = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = s / 2f;

        dibujarAnillo(cv);
        dibujarBocina(cv, cx, cy, r);
        if (morph==1f) {
            grabar(cv, finalPath, r * .012f, r * .014f);   // coordenadas en píxeles
            return;
        }
        if (morph == 0f || destino.isEmpty()) {
            grabar(cv, jkFinal, r * .012f, r * .014f);     // JK con la misma letra y el mismo grabado que el número
            return;
        }
        figura.rewind();
        figura.setFillType(Path.FillType.EVEN_ODD);
        for (int i = 0; i < destino.size(); i++) trazar(figura, destino.get(i), origenes.get(i));
        for (Contorno c : sobrantes) encoger(figura, c);
        cv.save();
        cv.translate(cx, cy);
        float pulso=(float)Math.sin(Math.PI*morph);
        cv.rotate(-5f*pulso);
        float escala=r*.86f*(1f+0.075f*pulso);
        cv.scale(escala, escala);
        grabar(cv, figura, .012f, .016f);              // coordenadas normalizadas (lienzo ya escalado)
        cv.restore();
    }

    /** Forma «grabada» en el vidrio: sombra arriba-izquierda, luz abajo-derecha y cuerpo semitransparente. */
    private void grabar(Canvas cv, Path p, float trazo, float desp) {
        sombraGlifo.setStrokeWidth(trazo);
        luzGlifo.setStrokeWidth(trazo);
        cuerpoGlifo.setStrokeWidth(trazo);
        cv.save(); cv.translate(-desp, -desp); cv.drawPath(p, sombraGlifo); cv.restore();
        cv.save(); cv.translate(desp * .8f, desp * .9f); cv.drawPath(p, luzGlifo); cv.restore();
        cv.drawPath(p, cuerpoGlifo);
    }

    /**
     * Bocinita arriba del número con el mismo sistema que el JK y el número: grabada en el vidrio
     * (sombra + luz + cuerpo), esquinas redondeadas y ondas que muestran el nivel
     * (ninguna en silencio, 1 bajo, 2 medio, 3 alto; las apagadas quedan como un rastro tenue).
     */
    private void dibujarBocina(Canvas c, float cx, float cy, float r) {
        if (morph < .55f) return;
        float f = Math.min(1f, (morph - .55f) / .45f);
        float s = r * .135f, y = cy - r * .47f;
        int ondas = silencio || volumen == 0 ? 0 : volumen <= maximo * .33f ? 1 : volumen <= maximo * .66f ? 2 : 3;
        float anchoGrupo = s * (.62f + .12f + .52f + .80f);   // centrado contando las 3 ondas
        float ox = cx - anchoGrupo / 2f + s * .56f;
        bocina.rewind();
        bocina.moveTo(ox - s * .62f, y - s * .26f); bocina.lineTo(ox - s * .28f, y - s * .26f);
        bocina.lineTo(ox + s * .14f, y - s * .64f); bocina.lineTo(ox + s * .14f, y + s * .64f);
        bocina.lineTo(ox - s * .28f, y + s * .26f); bocina.lineTo(ox - s * .62f, y + s * .26f); bocina.close();
        float desp = r * .014f;
        bocinaPaint.setStrokeJoin(Paint.Join.ROUND);
        bocinaPaint.setStrokeCap(Paint.Cap.ROUND);
        bocinaPaint.setPathEffect(cornerBocina(s));
        bocinaPaint.setStyle(Paint.Style.FILL_AND_STROKE);
        bocinaPaint.setStrokeWidth(r * .012f);
        capaBocina(c, bocina, desp, f, 1f);
        bocinaPaint.setPathEffect(null);
        bocinaPaint.setStyle(Paint.Style.STROKE);
        bocinaPaint.setStrokeWidth(s * .13f);
        float px = ox + s * .14f;
        for (int k = 0; k < 3; k++) {
            float rr = s * (.52f + .40f * k);
            onda.rewind();
            onda.addArc(new RectF(px - rr, y - rr, px + rr, y + rr), -40f, 80f);
            capaBocina(c, onda, desp, f, k < ondas ? 1f : .20f);
        }
    }

    private final Path onda = new Path();
    private android.graphics.CornerPathEffect esquinaBocina;
    private float esquinaS = -1f;
    private android.graphics.CornerPathEffect cornerBocina(float s) {
        if (esquinaBocina == null || esquinaS != s) { esquinaS = s; esquinaBocina = new android.graphics.CornerPathEffect(s * .10f); }
        return esquinaBocina;
    }

    /** Las tres capas de grabar() (sombra, luz, cuerpo) con la opacidad multiplicada por a·k. */
    private void capaBocina(Canvas c, Path p, float desp, float a, float k) {
        bocinaPaint.setColor(((int) (0x4A * a * k) << 24));
        c.save(); c.translate(-desp, -desp); c.drawPath(p, bocinaPaint); c.restore();
        bocinaPaint.setColor(((int) (0x5C * a * k) << 24) | 0xFFFFFF);
        c.save(); c.translate(desp * .8f, desp * .9f); c.drawPath(p, bocinaPaint); c.restore();
        bocinaPaint.setColor(((int) (0xA8 * a * k) << 24) | 0xFFFFFF);
        c.drawPath(p, bocinaPaint);
    }

    /** Estela de luz que recorre el aro hasta el nivel actual, con un punto brillante en la punta. */
    private void dibujarEstela(Canvas c, float nivel) {
        float grados = nivel * 360f / RAYITAS;
        if (grados < 1f) return;
        float r = Math.min(getWidth(), getHeight()) * .5f, cx = getWidth() * .5f, cy = getHeight() * .5f;
        if (barridoDegradado == null) {
            barridoDegradado = new android.graphics.SweepGradient(cx, cy, new int[]{0xff83f5eb, 0xffc7a4ff}, null);
            giroDegradado.setRotate(-90f, cx, cy);
            barridoDegradado.setLocalMatrix(giroDegradado);
        }
        float rr = r * .858f;
        ovaloEstela.set(cx - rr, cy - rr, cx + rr, cy + rr);
        estela.setShader(barridoDegradado);
        estela.setStyle(Paint.Style.STROKE);
        estela.setStrokeCap(Paint.Cap.ROUND);
        estela.setStrokeWidth(r * .17f); estela.setAlpha(0x1C); c.drawArc(ovaloEstela, -90f, grados, false, estela);
        estela.setStrokeWidth(r * .11f); estela.setAlpha(0x2C); c.drawArc(ovaloEstela, -90f, grados, false, estela);
        estela.setStrokeWidth(r * .06f); estela.setAlpha(0x44); c.drawArc(ovaloEstela, -90f, grados, false, estela);
        double a = Math.toRadians(-90f + grados);
        float hx = cx + (float) Math.cos(a) * rr, hy = cy + (float) Math.sin(a) * rr;
        cabeza.setStyle(Paint.Style.FILL);
        cabeza.setColor(0x1CFFFFFF); c.drawCircle(hx, hy, r * .060f, cabeza);   // bolita más sutil (v5)
        cabeza.setColor(0x99FFFFFF); c.drawCircle(hx, hy, r * .022f, cabeza);
    }

    private void dibujarAnillo(Canvas canvas) {
        if (fondoConRayitas == null) return;
        long ahora = SystemClock.uptimeMillis();
        float nivel = Math.max(0f, Math.min(RAYITAS, nivelEn(ahora)));
        if (inicioNivel >= 0 && ahora - inicioNivel < 125) postInvalidateOnAnimation();
        int completas = (int) nivel;
        canvas.drawBitmap(fondoConRayitas, 0f, 0f, null);
        dibujarEstela(canvas, nivel);
        if (completas == RAYITAS) {
            canvas.drawBitmap(rayitasEncendidas, 0f, 0f, null);
            return;
        }
        if (completas > 0) {
            canvas.save();
            canvas.clipPath(sectores[completas]);
            canvas.drawBitmap(rayitasEncendidas, 0f, 0f, null);
            canvas.restore();
        }
        int alfa = Math.round((nivel - completas) * 255);
        if (alfa > 0) dibujarRayita(canvas, completas, alfa);
    }

    /** Ranura en el vidrio: sombra difusa arriba-izquierda y reborde de luz abajo-derecha (solo en la capa base). */
    private void sombrearRayita(Canvas canvas, int indice, float r) {
        int i = 4 * indice;
        float d = r * .010f;
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setStrokeCap(Paint.Cap.ROUND);
        t.setStrokeWidth(r * .040f);
        t.setMaskFilter(new android.graphics.BlurMaskFilter(r * .014f, android.graphics.BlurMaskFilter.Blur.NORMAL));
        t.setColor(0x52000000);
        canvas.drawLine(lineas[i] - d, lineas[i + 1] - d, lineas[i + 2] - d, lineas[i + 3] - d, t);
        t.setMaskFilter(null);
        t.setStrokeWidth(r * .030f);
        t.setColor(0x38FFFFFF);
        canvas.drawLine(lineas[i] + d * .8f, lineas[i + 1] + d * .9f, lineas[i + 2] + d * .8f, lineas[i + 3] + d * .9f, t);
    }

    private void dibujarRayita(Canvas canvas, int indice, int alfa) {
        rayita.setColor(colores[indice]);
        rayita.setAlpha(alfa);
        int i = 4 * indice;
        canvas.drawLine(lineas[i], lineas[i + 1], lineas[i + 2], lineas[i + 3], rayita);
    }

    private final Path finalPath=new Path();
    private void actualizarNumero() {
        crearGlifo();
        float r=Math.min(getWidth(),getHeight())*.5f;
        escalaGlifo.setScale(r*.0086f,r*.0086f);       // número con más aire dentro del aro
        escalaGlifo.postTranslate(r,r);
        glifo.transform(escalaGlifo,finalPath);
        jkGlifo.transform(escalaGlifo,jkFinal);
    }
    private final Path glifo=new Path();
    private void crearGlifo() {
        crearTexto(silencio ? "×" : String.valueOf(volumen), glifo);
    }
    /**
     * JK como el logo original, con la letra fina de los números: una sola K cuyo palo baja y dobla
     * a la izquierda en un pie recto (la J nace del palo de la K), con la esquina inferior derecha
     * del palo cortada en diagonal. Vista previa: media/diseno/simulador_skia.py (ruta_jk_fuente).
     */
    private void crearJk(Path salida) {
        numero.setTextSize(82f);
        Path k = new Path(), i = new Path();
        numero.getTextPath("K", 0, 1, 0f, 0f, k);
        numero.getTextPath("I", 0, 1, 0f, 0f, i);
        RectF bk = new RectF(), bi = new RectF();
        k.computeBounds(bk, true); i.computeBounds(bi, true);
        float w = bi.width();                                  // grosor del palo (= el del número)
        float largo = bk.width() * .50f;                       // pie de la J hacia la izquierda (opción 2, elegida por John)
        Path pie = new Path();
        pie.addRect(bk.left - largo, bk.bottom - w, bk.left + w, bk.bottom, Path.Direction.CW);
        salida.rewind();
        salida.op(k, pie, Path.Op.UNION);
        float c = w * .55f;                                    // corte diagonal del palo
        Path corte = new Path();
        corte.moveTo(bk.left + w - c, bk.bottom + 1f); corte.lineTo(bk.left + w + 1f, bk.bottom + 1f);
        corte.lineTo(bk.left + w + 1f, bk.bottom - c - 1f); corte.close();
        salida.op(corte, Path.Op.DIFFERENCE);
        salida.computeBounds(limitesGlifo, true);
        salida.offset(-limitesGlifo.centerX(), -limitesGlifo.centerY());
    }

    /** Contorno del texto con la letra del indicador, centrado en (0, 0) y en unidades de texto. */
    private void crearTexto(String texto, Path salida) {
        numero.setTextSize(texto.length() > 2 ? 68f : 82f);
        Paint.FontMetrics fm = numero.getFontMetrics();
        salida.rewind();
        numero.getTextPath(texto, 0, texto.length(), 0f, -(fm.ascent + fm.descent) / 2f, salida);
        salida.computeBounds(limitesGlifo, true);
        salida.offset(-limitesGlifo.centerX(), -limitesGlifo.centerY());
    }
    /**
     * Empareja los trazos del JK con los del número: cada contorno exterior del número nace del trazo
     * del JK más cercano (la J y la K se transforman en las cifras); los huecos (0, 4, 6, 8, 9) y las
     * cifras de más crecen desde su centro, y los trazos del JK que sobran se encogen.
     */
    private void prepararDestino() {
        pendiente=false;
        medida.setPath(glifo, true);
        destino.clear(); origenes.clear(); sobrantes.clear();
        do {
            if (medida.getLength() > 0f) destino.add(new Contorno(medida));
        } while (medida.nextContour());
        java.util.Collections.sort(destino, (x, y) -> Float.compare(Math.abs(y.area), Math.abs(x.area)));
        List<Contorno> libres = new ArrayList<>(jkContornos);
        for (Contorno d : destino) {
            Contorno mejor = null;
            float menor = Float.POSITIVE_INFINITY;
            for (Contorno o : libres) {
                if (o.area * d.area <= 0f) continue;           // un hueco no nace de un trazo exterior
                float dx = o.centroX - d.centroX, dy = o.centroY - d.centroY, dist = dx * dx + dy * dy;
                if (dist < menor) { menor = dist; mejor = o; }
            }
            if (mejor == null) { origenes.add(null); continue; }
            libres.remove(mejor);
            Contorno o = new Contorno(mejor);
            o.alinearCon(d);
            origenes.add(o);
        }
        sobrantes.addAll(libres);
    }

    private void trazar(Path path, Contorno forma, Contorno origen) {
        for (int i = 0; i < PUNTOS; i++) {
            float x = forma.puntos[i * 2];
            float y = forma.puntos[i * 2 + 1];
            float desdeX = origen == null ? forma.centroX : origen.puntos[i * 2];
            float desdeY = origen == null ? forma.centroY : origen.puntos[i * 2 + 1];
            x = desdeX + (x - desdeX) * morph;
            y = desdeY + (y - desdeY) * morph;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }

    /** Trazo del JK que no tiene pareja: se encoge hacia su centro mientras aparece el número. */
    private void encoger(Path path, Contorno forma) {
        float k = 1f - morph;
        for (int i = 0; i < PUNTOS; i++) {
            float x = forma.centroX + (forma.puntos[i * 2] - forma.centroX) * k;
            float y = forma.centroY + (forma.puntos[i * 2 + 1] - forma.centroY) * k;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
    }

    private static final class Contorno {
        private float[] puntos = new float[PUNTOS * 2];
        private final float area;
        private final float centroX;
        private final float centroY;

        Contorno(Contorno original) {
            puntos = original.puntos;
            area = original.area;
            centroX = original.centroX;
            centroY = original.centroY;
        }

        Contorno(PathMeasure medida) {
            float[] pos = new float[2];
            float sumaX = 0f, sumaY = 0f, areaDoble = 0f;
            float paso = medida.getLength() / PUNTOS;
            for (int i = 0; i < PUNTOS; i++) {
                medida.getPosTan(i * paso, pos, null);
                puntos[i * 2] = pos[0] * 0.01f;
                puntos[i * 2 + 1] = pos[1] * 0.01f;
                sumaX += puntos[i * 2];
                sumaY += puntos[i * 2 + 1];
            }
            for (int i = 0; i < PUNTOS; i++) {
                int a = i * 2, b = ((i + 1) % PUNTOS) * 2;
                areaDoble += puntos[a] * puntos[b + 1] - puntos[b] * puntos[a + 1];
            }
            area = areaDoble / 2f;
            centroX = sumaX / PUNTOS;
            centroY = sumaY / PUNTOS;
        }

        void alinearCon(Contorno origen) {
            // Mantener el sentido de recorrido y minimizar la distancia entre pares.
            int sentido = area * origen.area < 0 ? -1 : 1;
            int mejorInicio = 0;
            float menorCosto = Float.POSITIVE_INFINITY;
            for (int inicio = 0; inicio < PUNTOS; inicio++) {
                float costo = 0f;
                for (int i = 0; i < PUNTOS; i++) {
                    int j = ((inicio + i * sentido + PUNTOS) % PUNTOS) * 2;
                    float dx = origen.puntos[i * 2] - puntos[j];
                    float dy = origen.puntos[i * 2 + 1] - puntos[j + 1];
                    costo += dx * dx + dy * dy;
                }
                if (costo < menorCosto) {
                    menorCosto = costo;
                    mejorInicio = inicio;
                }
            }
            float[] alineados = new float[puntos.length];
            for (int i = 0; i < PUNTOS; i++) {
                int j = ((mejorInicio + i * sentido + PUNTOS) % PUNTOS) * 2;
                alineados[i * 2] = puntos[j];
                alineados[i * 2 + 1] = puntos[j + 1];
            }
            puntos = alineados;
        }
    }
}
