package panama.selectron.parche;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

/** Pantalla común: título, texto grande y una columna de botones para el control remoto. */
public abstract class Pantalla extends Activity {
    protected LinearLayout raiz, botones;
    protected TextView titulo, texto;
    private Thread trabajo;

    protected interface Tarea { void correr() throws Exception; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setGravity(Gravity.CENTER_VERTICAL);
        raiz.setPadding(dp(72), dp(40), dp(72), dp(40));
        raiz.setBackgroundColor(Color.rgb(8, 9, 12));
        titulo = letra(34, Color.WHITE);
        titulo.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        texto = letra(20, Color.rgb(196, 200, 210));
        texto.setPadding(0, dp(18), 0, dp(28));
        texto.setLineSpacing(0, 1.25f);
        botones = new LinearLayout(this);
        botones.setOrientation(LinearLayout.VERTICAL);
        raiz.addView(titulo); raiz.addView(texto); raiz.addView(botones);
        setContentView(raiz);
    }

    protected int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    protected TextView letra(int tam, int color) {
        TextView t = new TextView(this);
        t.setTextSize(tam); t.setTextColor(color);
        return t;
    }

    protected void mostrar(String t, String cuerpo) {
        runOnUiThread(() -> { titulo.setText(t); texto.setText(cuerpo); botones.removeAllViews(); });
    }

    protected void linea(String s) { runOnUiThread(() -> texto.setText(s)); }

    protected void boton(String nombre, Runnable accion) {
        runOnUiThread(() -> {
            Button x = new Button(this);
            x.setText(nombre); x.setAllCaps(false); x.setTextSize(18); x.setStateListAnimator(null);
            x.setPadding(dp(24), dp(12), dp(24), dp(12));
            StateListDrawable f = new StateListDrawable();
            f.addState(new int[]{android.R.attr.state_focused}, forma(Color.WHITE));
            f.addState(new int[]{}, forma(Color.rgb(38, 41, 50)));
            x.setBackground(f);
            x.setTextColor(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{Color.BLACK, Color.WHITE}));
            x.setOnClickListener(v -> accion.run());
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.bottomMargin = dp(10);
            botones.addView(x, p);
            if (botones.getChildCount() == 1) x.requestFocus();
        });
    }

    private GradientDrawable forma(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(10));
        return g;
    }

    protected void enSegundoPlano(Tarea tarea) {
        if (trabajo != null && trabajo.isAlive()) return;
        trabajo = new Thread(() -> {
            try { tarea.correr(); }
            catch (Exception e) {
                android.util.Log.e("JK-Parche", "paso fallido", e);
                fallo(e);
            }
        }, "JK-Parche");
        trabajo.start();
    }

    protected abstract void fallo(Exception e);

    /** La llave ADB de este aparato: se crea una vez y no sale de la app. */
    protected KeyPair llave() throws Exception {
        android.content.SharedPreferences p = getSharedPreferences("llave", MODE_PRIVATE);
        KeyFactory f = KeyFactory.getInstance("RSA");
        if (p.contains("a")) {
            return new KeyPair(f.generatePublic(new X509EncodedKeySpec(Base64.decode(p.getString("b", ""), 0))),
                    f.generatePrivate(new PKCS8EncodedKeySpec(Base64.decode(p.getString("a", ""), 0))));
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair k = g.generateKeyPair();
        p.edit().putString("a", Base64.encodeToString(k.getPrivate().getEncoded(), 0))
                .putString("b", Base64.encodeToString(k.getPublic().getEncoded(), 0)).commit();
        return k;
    }

    protected Pasos pasos() throws Exception {
        return new Pasos(n -> getAssets().open(n), this::linea, llave(), () -> linea(
                "Saldrá una ventana: «¿Permitir depuración?»\n\nMarca «Permitir siempre» y dale a «Permitir»."));
    }

    protected static String explicar(Exception e) {
        if (e instanceof java.net.ConnectException) return "La depuración está apagada.\n\nActívala siguiendo el paso 1 del tutorial y vuelve a intentar.";
        if (e instanceof java.net.SocketTimeoutException) return "Nadie aceptó la ventana «¿Permitir depuración?».\n\nVuelve a intentar y dale a «Permitir».";
        if (e instanceof java.io.EOFException) return "Se cortó la conexión. Vuelve a intentar.";
        return e.getMessage() == null ? "Error inesperado: " + e.getClass().getSimpleName() : e.getMessage();
    }
}
