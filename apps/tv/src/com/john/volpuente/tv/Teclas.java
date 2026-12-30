package com.john.volpuente.tv;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import com.john.volpuente.Inicio;
import android.view.accessibility.AccessibilityEvent;
import android.view.KeyEvent;
import android.view.WindowManager;
import java.util.HashSet;
public final class Teclas extends AccessibilityService {
    static WindowManager overlay;
    static volatile boolean enlazada;
    private static Teclas actual;
    static void apagar() {
        Teclas servicio = actual;
        if (servicio != null) servicio.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    /** Salida de emergencia: cierra cualquier menú propio del TV encima de la imagen (CVTE), venga lo que venga de la PS5 o no. */
    static boolean atras() {
        Teclas servicio = actual;
        return servicio != null && servicio.performGlobalAction(GLOBAL_ACTION_BACK);
    }

    /** Toque sintético en una coordenada (API de accesibilidad: sin root, sin permiso de firma). */
    static boolean tocar(int x, int y) {
        Teclas servicio = actual;
        if (servicio == null) return false;
        android.graphics.Path camino = new android.graphics.Path();
        camino.moveTo(x, y);
        GestureDescription.StrokeDescription trazo = new GestureDescription.StrokeDescription(camino, 0, 60);
        GestureDescription gesto = new GestureDescription.Builder().addStroke(trazo).build();
        return servicio.dispatchGesture(gesto, null, null);
    }
    private HdmiSleep hdmi;
    private final HashSet<Long> teclasTomadas = new HashSet<>();
    // Pulsación sostenida por IR (vista directa): Android no entrega las repeticiones al filtro de teclas (se generan después),
    // así que se repite aquí mientras la tecla siga abajo. Por radio el Fire TV manda un solo toque (DOWN y UP en ~2 ms), no hay repetición.
    private static final long RETRASO_REPETICION = 450, PERIODO_REPETICION = 140, MAXIMO_REPETICION = 10000;
    private final Handler hilo = new Handler(Looper.getMainLooper());
    private Runnable repeticion;
    private void detenerRepeticion() {
        if (repeticion != null) hilo.removeCallbacks(repeticion);
        repeticion = null;
    }
    /** Cuántos pasos por cada "tic" de la repetición sostenida por IR, según cuánto lleva
     *  mantenida la tecla. El chip tarda ~130 ms en aplicar un cambio (ver HardwareVol), así que
     *  acelerar de verdad significa subir MÁS por tic, no tiquear más rápido que eso (John, 15 dic:
     *  "se siente más rápido el de abajo de la sábana que el nativo"). */
    private static int pasosPorTiempo(long llevaMs) {
        if (llevaMs < 900) return 1;
        if (llevaMs < 2200) return 2;
        if (llevaMs < 4000) return 3;
        return 4;
    }
    private void iniciarRepeticion(String cmd) {
        detenerRepeticion();
        final long inicio = SystemClock.elapsedRealtime();
        repeticion = new Runnable() {
            @Override public void run() {
                long ahora = SystemClock.elapsedRealtime();
                if (repeticion != this || ahora - inicio > MAXIMO_REPETICION) { repeticion = null; return; }
                int pasos = pasosPorTiempo(ahora - inicio);
                for (int i = 0; i < pasos; i++) PuenteService.volumenLocal(Teclas.this, cmd, ahora);
                hilo.postDelayed(this, PERIODO_REPETICION);
            }
        };
        hilo.postDelayed(repeticion, RETRASO_REPETICION);
    }
    /** Última vez que apareció la ventana del menú propio del TV (la usa MenuTv para saber si MENU funcionó). */
    static volatile long menuVisto;
    static volatile boolean pantallaPropia;
    /** Lo que hay en la capa de menú es solo la barrita informativa de la entrada (TvInfoFragment). CVTE la muestra ~5 s al
     *  perderse la señal: no es un menú que alguien esté usando y no debe retrasar FireApagado (medido 26 dic: 6,5 s de más). */
    static volatile boolean soloBarra;
    static void actualizarPantalla(boolean propia) {
        if (pantallaPropia == propia) return;
        pantallaPropia = propia;
        PuenteService.avisarPantalla(propia);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!revisar || e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        String paquete = String.valueOf(e.getPackageName());
        if ("com.cvte.tv.setting".equals(paquete) || "com.cvte.tv.launcher.mars".equals(paquete)) {
            menuVisto = SystemClock.elapsedRealtime();
        }
        boolean propia = PantallaTv.propia(paquete, String.valueOf(e.getClassName()));
        // 21 dic 2026: TvSettingActivity es TAMBIÉN la ventana que muestra el HDMI; solo es «pantalla del TV» si hay menú dibujado.
        if (propia && "com.cvte.tv.setting".equals(paquete)) propia = ajustesConMenu(getRootInActiveWindow());
        actualizarPantalla(propia);
    }
    /** ¿La ventana de ajustes tiene algo en sus capas de menú? Vacías = solo se está viendo la entrada HDMI. */
    static boolean ajustesConMenu(android.view.accessibility.AccessibilityNodeInfo raiz) {
        if (raiz == null) { soloBarra = false; return false; }
        // El selector de entradas también tiene input_source_container, pero con título y una fila por entrada.
        soloBarra = cuantos(raiz, "input_source_container") == 1 && cuantos(raiz, "input_source_name") == 1
                && cuantos(raiz, "pageTitle") == 0;
        for (String id : new String[] {"com.cvte.tv.setting:id/menufragment", "com.cvte.tv.setting:id/forgroundfragment"}) {
            for (android.view.accessibility.AccessibilityNodeInfo n : raiz.findAccessibilityNodeInfosByViewId(id)) {
                if (n != null && n.getChildCount() > 0 && n.isVisibleToUser()) return true;
            }
        }
        return false;
    }
    private static int cuantos(android.view.accessibility.AccessibilityNodeInfo raiz, String id) {
        return raiz.findAccessibilityNodeInfosByViewId("com.cvte.tv.setting:id/" + id).size();
    }
    @Override protected boolean onKeyEvent(KeyEvent event) {
        int code = event.getKeyCode();
        String cmd;
        switch (code) {
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_F10: cmd = "UP"; break;
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_F11: cmd = "DOWN"; break;
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_F12: cmd = "MUTE"; break;
            default: return false;
        }
        long tecla = ((long) event.getDeviceId() << 32) | code;
        if (event.getAction() == KeyEvent.ACTION_UP) { detenerRepeticion(); return teclasTomadas.remove(tecla); }
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (event.getRepeatCount() != 0) return teclasTomadas.contains(tecla);
        teclasTomadas.remove(tecla);
        long hora = SystemClock.elapsedRealtime() - (SystemClock.uptimeMillis() - event.getEventTime());
        if (!PuenteService.volumenLocal(this, cmd, hora)) return false;
        teclasTomadas.add(tecla);
        if (!"MUTE".equals(cmd)) iniciarRepeticion(cmd);
        return true;
    }
    public void onInterrupt() {}
    /** Corrige eventos perdidos cada 1,5 s mientras la pantalla está encendida. */
    private static final long REVISION_MS = 1500;
    private boolean revisar;
    private final Runnable revisarVentana = new Runnable() {
        @Override public void run() {
            if (!revisar || actual != Teclas.this) return;
            try {
                for (android.view.accessibility.AccessibilityWindowInfo w : getWindows()) {
                    if (w.getType() != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION || !w.isFocused()) continue;
                    android.view.accessibility.AccessibilityNodeInfo raiz = w.getRoot();
                    if (raiz == null) break;
                    String paquete = String.valueOf(raiz.getPackageName());
                    boolean propia = PantallaTv.propiaPorVentana(paquete);
                    if (propia && "com.cvte.tv.setting".equals(paquete)) propia = ajustesConMenu(raiz);
                    actualizarPantalla(propia);
                    break;
                }
            } catch (RuntimeException e) { /* sin ventanas: se queda el último estado */ }
            hilo.postDelayed(this, REVISION_MS);
        }
    };
    void vigilarVentana(boolean encendida) {
        revisar = encendida;
        hilo.removeCallbacks(revisarVentana);
        if (encendida) hilo.postDelayed(revisarVentana, REVISION_MS);
    }
    protected void onServiceConnected() {
        enlazada = true;
        actual = this;
        vigilarVentana(getSystemService(android.os.PowerManager.class).isInteractive());
        Inicio.marca("Teclas enlazada");
        Inicio.intentar("Ventana de accesibilidad", () -> overlay = getSystemService(WindowManager.class));
        Inicio.iniciar(this, new Intent(this, PuenteService.class));
        Inicio.intentar("Inicio del vigilante HDMI", () -> {
            if (hdmi == null) hdmi = new HdmiSleep(this);
            hdmi.start();
        });
    }
    private void liberar() {
        vigilarVentana(false);
        // onDestroy de una instancia ya desenlazada puede llegar tras el nuevo enlace.
        if (actual == this) {
            actualizarPantalla(false);
            enlazada = false;
            actual = null;
            overlay = null;
        }
        teclasTomadas.clear();
        detenerRepeticion();
        if (hdmi != null) Inicio.intentar("Cierre del vigilante HDMI", hdmi::stop);
        hdmi = null;
    }
    @Override public boolean onUnbind(Intent intent) {
        liberar();
        return super.onUnbind(intent);
    }
    @Override public void onDestroy() { liberar(); super.onDestroy(); }
}
