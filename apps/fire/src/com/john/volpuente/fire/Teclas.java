package com.john.volpuente.fire;

import android.accessibilityservice.AccessibilityService;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;

/** Cuando el TV está usando las flechas (su menú propio o la PS5), el Fire se las queda: las manda al TV y
 *  las CONSUME, para que el inicio del Fire no se mueva de fondo. Si no hay enlace con el TV o el Fire sí está
 *  en pantalla, no toca nada (el control del Fire sigue normal). Home y volumen nunca se consumen aquí. */
public final class Teclas extends AccessibilityService {
    static volatile boolean activo;
    private final HashSet<Integer> tomadas = new HashSet<>();

    @Override protected void onServiceConnected() { activo = true; }
    @Override public boolean onUnbind(android.content.Intent i) { activo = false; return super.onUnbind(i); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    private static char codigo(int tecla) {
        switch (tecla) {
            case KeyEvent.KEYCODE_DPAD_UP: return 'a';
            case KeyEvent.KEYCODE_DPAD_DOWN: return 'b';
            case KeyEvent.KEYCODE_DPAD_LEFT: return 'c';
            case KeyEvent.KEYCODE_DPAD_RIGHT: return 'd';
            case KeyEvent.KEYCODE_DPAD_CENTER: return 'e';
            case KeyEvent.KEYCODE_BACK: return 'f';
            default: return 0;
        }
    }

    @Override protected boolean onKeyEvent(KeyEvent ev) {
        if (ev.getKeyCode() == KeyEvent.KEYCODE_HOME) { PuenteService.salirMenu(); return false; }
        char c = codigo(ev.getKeyCode());
        if (c == 0) return false;
        int k = ev.getKeyCode();
        if (ev.getAction() == KeyEvent.ACTION_UP) return tomadas.remove(k);
        if (ev.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (PuenteService.reenviarNavegacion(c)) { tomadas.add(k); return true; }
        return false;
    }
}
