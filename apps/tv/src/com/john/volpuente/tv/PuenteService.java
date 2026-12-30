package com.john.volpuente.tv;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.graphics.PixelFormat;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import com.john.volpuente.Diagnostico;
import com.john.volpuente.Inicio;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;

/** Mantiene el transporte y el audio fuera del hilo donde Android dibuja el indicador. */
public class PuenteService extends Service {
    private static volatile PuenteService activo;
    // TvMwManager vive todo el proceso. Su único oyente no retiene una instancia del servicio.
    private static final CecTeclas CEC = new CecTeclas(tecla -> {
        PuenteService servicio = activo;
        if (servicio == null) return;
        long hora = SystemClock.elapsedRealtime();
        servicio.h.post(() -> servicio.porCec(tecla, hora));
    });
    private final CecPs5 navegacion = new CecPs5();
    static void avisarPantalla(boolean propia) {
        if (activo != null) activo.servidor.avisarPantalla(propia);
    }
    private final Handler h = new Handler(Looper.getMainLooper());
    private volatile long ciclo;
    private boolean enReposo;
    private final ScheduledExecutorService monitor = new java.util.concurrent.ScheduledThreadPoolExecutor(
            1, tarea -> new Thread(tarea, "JK-Monitor"),
            new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy());
    private final Servidor servidor = new Servidor(this::recibido);
    private AudioPuente audio;
    private Accesibilidad accesibilidad;
    private AvisosCvte avisos;
    private long despierto = SystemClock.elapsedRealtime();
    private AudioManager salidas;
    private final AudioDeviceCallback dispositivos = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] lista) { cambio(lista); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] lista) { cambio(lista); }
        private void cambio(AudioDeviceInfo[] lista) {
            for (AudioDeviceInfo d : lista) {
                if (d.isSink() && activo == PuenteService.this) {
                    audio.salidaCambiada();
                    return;
                }
            }
        }
    };
    private WindowManager wm;
    private static final boolean BARRA = true;   // false = círculo de rayitas anterior
    private Indicador hud;
    private Indicador vistaJk;
    private boolean hudAccesible;
    private int aparicionJk;
    private android.animation.ValueAnimator morphAnim;

    private final BroadcastReceiver volRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (activo != PuenteService.this) return;
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                ciclo++;
                enReposo = true;
                Teclas.actualizarPantalla(false);
                audio.dormir();
            } else if (Intent.ACTION_USER_UNLOCKED.equals(i.getAction())) {
                audio.iniciar();
            } else if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
                enReposo = false;
                despierto = SystemClock.elapsedRealtime();
                audio.despertar();
            } else if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", AudioManager.STREAM_MUSIC)
                    == AudioManager.STREAM_MUSIC) {
                audio.observar();
            }
        }
    };

    private final ContentObserver speaker = new ContentObserver(h) {
        @Override public void onChange(boolean propio) { audio.observar(); }
    };

    @Override protected void dump(java.io.FileDescriptor fd, java.io.PrintWriter salida, String[] args) {
        Inicio.volcar(salida);
        salida.println("Bluetooth activo=" + Diagnostico.bluetoothActivo(this));
        salida.println("RFCOMM autenticado=" + servidor.autenticada());
        salida.println("Acuses VP2=" + servidor.conAcuses());
        salida.println("Pantalla TV=" + Teclas.pantallaPropia);
        salida.println("Teclas enlazada=" + Teclas.enlazada);
        salida.println("Teclas CEC recibidas=" + CecTeclas.recibidas);
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        if (!Inicio.primerPlano(this)) return;
        activo = this;
        avisarPantalla(Teclas.pantallaPropia);
        audio = new AudioPuente(this, (nivel, maximo, silencio, inicio, origen) -> h.post(() -> {
            if (activo == this) mostrarJk(nivel, maximo, silencio, inicio, origen);
        }));
        audio.iniciar();
        Inicio.intentar("Teclas por HDMI-CEC", CEC::iniciar);
        Inicio.intentar("Inicio del transporte", () -> servidor.iniciar(this));
        Inicio.intentar("Guardián de accesibilidad", () -> {
            accesibilidad = new Accesibilidad(this, monitor);
            accesibilidad.iniciar();
        });
        IntentFilter filtro = new IntentFilter("android.media.VOLUME_CHANGED_ACTION");
        filtro.addAction("android.media.STREAM_MUTE_CHANGED_ACTION");
        filtro.addAction(Intent.ACTION_SCREEN_ON);
        filtro.addAction(Intent.ACTION_SCREEN_OFF);
        filtro.addAction(Intent.ACTION_USER_UNLOCKED);
        Inicio.intentar("Avisos de Android", () -> registerReceiver(volRx, filtro));
        Inicio.intentar("Avisos de salida", () -> {
            salidas = getSystemService(AudioManager.class);
            salidas.registerAudioDeviceCallback(dispositivos, h);
        });
        Inicio.intentar("Avisos de CVTE", () -> {
            avisos = new AvisosCvte(getApplicationContext(), monitor, audio::observar);
            monitor.execute(avisos::iniciar);
        });
        Inicio.intentar("Avisos del altavoz", () -> getContentResolver().registerContentObserver(
                Settings.System.getUriFor("volume_music_speaker"), false, speaker));
        Looper.myQueue().addIdleHandler(() -> {
            if (activo == this && vistaJk == null) prepararIndicador();
            return false;
        });
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (activo != this) return START_NOT_STICKY;
        if (intent != null) {
            if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
                audio.iniciar();
                // Si el TV se reinició de verdad (no solo durmió), por defecto queda en su propio
                // launcher, no en ningún HDMI; John lo sufrió el 15 dic. Pasar a HDMI 1 solo, con
                // tiempo de sobra para que arranque el resto del sistema (CEC, HDMI, etc.).
                h.postDelayed(() -> { if (activo == this) Entradas.abrir(this, h, 1, () -> activo == this); }, 15000);
            }
            String orden = intent.getStringExtra("tecla");
            if (orden != null) audio.pulsar(orden, true,
                    intent.getLongExtra("hora", SystemClock.elapsedRealtime()));
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (activo == this) activo = null;
        navegacion.detener();
        if (audio != null) audio.detener();
        Inicio.intentar("Cierre del transporte", () -> servidor.detener(this));
        Inicio.intentar("Cierre de avisos", () -> unregisterReceiver(volRx));
        Inicio.intentar("Cierre del observador", () -> getContentResolver().unregisterContentObserver(speaker));
        if (salidas != null) Inicio.intentar("Cierre de salidas",
                () -> salidas.unregisterAudioDeviceCallback(dispositivos));
        if (accesibilidad != null) Inicio.intentar("Cierre de accesibilidad", accesibilidad::detener);
        if (avisos != null) monitor.execute(() -> Inicio.intentar("Cierre de CVTE", avisos::detener));
        monitor.shutdown();
        h.removeCallbacksAndMessages(null);
        Inicio.intentar("Cierre de JK", this::retirarJk);
        super.onDestroy();
    }

    private CompletableFuture<Character> recibido(char codigo, long hora, long vence) {
        CompletableFuture<Character> respuesta = new CompletableFuture<>();
        long turno = ciclo;
        if (!h.post(() -> {
            if (activo != this || enReposo || ciclo != turno || SystemClock.elapsedRealtime() >= vence) {
                respuesta.complete('F');
                return;
            }
            try {
                switch (codigo) {
                    case 'H':
                    case 'I':
                        boolean aceptada = Entradas.abrir(this, h, codigo == 'H' ? 3 : 1,
                                () -> activo == this && ciclo == turno && SystemClock.elapsedRealtime() < vence);
                        respuesta.complete(aceptada ? 'A' : 'F');
                        break;
                    case 'a': case 'b': case 'c': case 'd': case 'e': case 'f':
                        respuesta.complete(navegacion.tecla(codigo, vence,
                                () -> activo == this && ciclo == turno) ? 'A' : 'F');
                        break;
                    case 'J':
                        respuesta.complete(MenuTv.abrir(this) ? 'A' : 'F');
                        break;
                    case 'K':   // 21 dic 2026: lista de entradas del TV (tecla INPUT del control original)
                        respuesta.complete(ListaEntradas.abrir(this) ? 'A' : 'F');
                        break;
                    case 'U':
                    case 'D':
                    case 'M':
                        audio.pulsar(codigo == 'U' ? "UP" : codigo == 'D' ? "DOWN" : "MUTE",
                                false, hora, vence, respuesta::complete);
                        break;
                    default: respuesta.complete('F');
                }
            } catch (RuntimeException e) {
                Log.w("VolPuente", "No se pudo aceptar la orden", e);
                respuesta.complete('F');
            }
        })) respuesta.complete('F');
        return respuesta;
    }

    private void porCec(char tecla, long hora) {
        if (activo != this || enReposo) return;
        if (tecla == 'P') {
            // Al encender, el mismo "power" llega tras despertar: no volver a apagar.
            if (hora - despierto > 10000) Teclas.apagar();
            return;
        }
        audio.pulsar(tecla == 'U' ? "UP" : tecla == 'D' ? "DOWN" : "MUTE", Pulsos.CEC, hora);
    }

    /** Solo para pruebas (SondaToque): simula un toque que llega por radio. */
    static boolean toqueRadio(String orden) {
        PuenteService servicio = activo;
        if (servicio == null || servicio.audio == null) return false;
        servicio.audio.pulsar(orden, Pulsos.RADIO, SystemClock.elapsedRealtime());
        return true;
    }

    static boolean volumenLocal(Context contexto, String orden, long inicio) {
        if (activo == null) {
            return Inicio.iniciar(contexto, new Intent(contexto, PuenteService.class)
                    .putExtra("tecla", orden).putExtra("hora", inicio));
        }
        if (activo.audio.fijo) return false;
        activo.audio.pulsar(orden, true, inicio);
        return true;
    }

    private static int ladoJk(int alto) { return (int) (alto * 0.200f); }
    private static int anchoJk(int alto) { return BARRA ? (int) (alto * JkBarraView.ANCHO) : ladoJk(alto); }
    private static int altoJk(int alto) { return BARRA ? (int) (alto * JkBarraView.ALTO) : ladoJk(alto); }
    private static final long DURACION_ENTRADA = 60, DURACION_SALIDA = 100, DURACION_MORPH = 90;
    private static final long TIEMPO_VOLVER_JK = 650, TIEMPO_OCULTAR = 900;   // tiempos de la barra (flash)
    private Indicador nuevoIndicador() {
        return BARRA ? new JkBarraView(this) : new JkVolumenView(this);
    }

    private void prepararIndicador() {
        // Al medir en reposo se crean los mapas de bits antes del primer toque.
        long inicio = SystemClock.uptimeMillis();
        try {
            int alto0 = getResources().getDisplayMetrics().heightPixels;
            int lado = ladoJk(alto0), ancho = anchoJk(alto0), altoV = altoJk(alto0);
            if (lado <= 0) return;
            int exactoW = View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY);
            int exactoH = View.MeasureSpec.makeMeasureSpec(altoV, View.MeasureSpec.EXACTLY);
            Indicador vista = nuevoIndicador();
            vista.vista().measure(exactoW, exactoH);
            vista.vista().layout(0, 0, ancho, altoV);
            vistaJk = vista;
            if (android.os.Build.VERSION.SDK_INT >= 29 && Teclas.overlay != null) {
                // Un cuadro invisible inicializa también el renderizador y las texturas.
                // La ventana se retira al entregarlo, incluso si no llega ninguna tecla.
                adjuntar(true);
                Runnable terminar = () -> {
                    if (hud == vista && aparicionJk == 0) retirarJk();
                };
                vista.vista().getViewTreeObserver().registerFrameCommitCallback(() -> {
                    h.removeCallbacks(terminar);
                    terminar.run();
                    Inicio.marca("Primer cuadro de preparación en "
                            + (SystemClock.uptimeMillis() - inicio) + " ms");
                });
                h.postDelayed(terminar, 1500);
            }
            Inicio.marca("JK preparado en " + (SystemClock.uptimeMillis() - inicio) + " ms");
        } catch (RuntimeException e) {
            Log.w("VolPuente", "Se preparará JK en la primera tecla", e);
        }
    }

    private final Runnable volverJk = () -> animarMorph(0f, 150);
    private final Runnable ocultar = () -> {
        Indicador vista = hud;
        if (vista == null) return;
        int aparicion = aparicionJk;
        vista.vista().animate().alpha(0f).setDuration(DURACION_SALIDA).withEndAction(() -> {
            if (hud == vista && aparicionJk == aparicion) retirarJk();
        }).start();
    };

    private void adjuntar(boolean preparar) {
        boolean accesible = Teclas.overlay != null;
        wm = accesible ? Teclas.overlay : getSystemService(WindowManager.class);
        hudAccesible = accesible;
        int alto = getResources().getDisplayMetrics().heightPixels;
        int lado = ladoJk(alto);
        if (vistaJk == null || vistaJk.vista().getParent() != null) {
            vistaJk = nuevoIndicador();
        }
        vistaJk.prepararAparicion();
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(anchoJk(alto), altoJk(alto),
                accesible ? WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY : WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        // Esquina inferior derecha (como el indicador de un TV): margen proporcional a la pantalla.
        lp.gravity = BARRA ? Gravity.CENTER_VERTICAL | Gravity.END : Gravity.BOTTOM | Gravity.END;
        lp.x = (int) (alto * (BARRA ? 0.030f : 0.050f));                  // zona segura del 5 %: mismo aire a la derecha y abajo
        lp.y = BARRA ? 0 : (int) (alto * 0.050f);
        if (preparar) lp.alpha = 0f;
        wm.addView(vistaJk.vista(), lp);
        hud = vistaJk;
    }

    private void mostrarJk(int nivel, int maximo, boolean silencio, long inicio, String origen) {
        try {
            if (hud != null && (aparicionJk == 0 || hudAccesible != (Teclas.overlay != null))) {
                retirarJk();
            }
            if (hud == null) adjuntar(false);
            hud.setVolumen(nivel, maximo, silencio);
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                hud.vista().getViewTreeObserver().registerFrameCommitCallback(() ->
                        Log.i("JK-Latencia", origen + " → cuadro enviado en "
                                + (SystemClock.elapsedRealtime() - inicio) + " ms"));
            }
            aparicionJk++;
            hud.vista().animate().cancel();
            if (hud.vista().getAlpha() < 1f) {
                hud.vista().animate().alpha(1f).setDuration(DURACION_ENTRADA).withEndAction(null).start();
            }
            boolean mostrandoNumero = haciaNumero
                    && (morphActual == 1f || (morphAnim != null && morphAnim.isRunning()));
            if (!mostrandoNumero) animarMorph(1f, DURACION_MORPH);
            h.removeCallbacks(volverJk);
            h.removeCallbacks(ocultar);
            if (!BARRA) h.postDelayed(volverJk, TIEMPO_VOLVER_JK);   // la barra no vuelve a JK al final
            h.postDelayed(ocultar, TIEMPO_OCULTAR);
        } catch (Exception e) {
            android.util.Log.w("VolPuente", "indicador JK: " + e);
        }
    }

    private void retirarJk() {
        if (hud == null) return;
        hud.vista().animate().cancel();
        if (morphAnim != null) morphAnim.cancel();
        morphActual = 0f;
        haciaNumero = false;
        Indicador anterior = hud;
        hud = null;
        try {
            wm.removeViewImmediate(anterior.vista());
        } catch (IllegalArgumentException e) {
            android.util.Log.d("VolPuente", "La ventana JK ya se retiró");
        }
    }

    private boolean haciaNumero;
    private void animarMorph(float hasta, long ms) {
        if (hud == null) return;
        Indicador vista = hud;
        haciaNumero = hasta==1f;
        if (morphAnim != null) morphAnim.cancel();
        if (morphActual == hasta) return;
        vista.prepararMorph();
        morphAnim = android.animation.ValueAnimator.ofFloat(morphActual, hasta);
        morphAnim.setDuration(ms);
        morphAnim.setInterpolator(new android.view.animation.PathInterpolator(.3f,0f,.2f,1f));
        morphAnim.addUpdateListener(an -> {
            morphActual = (float) an.getAnimatedValue();
            vista.setMorph(morphActual);
        });
        morphAnim.start();
    }

    private float morphActual = 0f;
}
