package com.john.volpuente.tv;

import android.content.Context;
import android.media.AudioManager;
import android.os.SystemClock;
import android.util.Log;

import com.john.volpuente.Inicio;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Todas las decisiones de audio pasan por esta cola. Un aviso nunca es una elección del mando. */
final class AudioPuente {
    interface Indicador {
        void mostrar(int nivel, int maximo, boolean silencio, long inicio, String origen);
    }

    private static final long[] REPASOS = {0, 250, 750, 1500, 3500};
    private final ScheduledThreadPoolExecutor cola =
            new ScheduledThreadPoolExecutor(1, Inicio.interactivo("JK-Audio"));
    private final Context contexto;
    private final Indicador indicador;
    private final Pulsos pulsos = new Pulsos();
    private VolumenGuardado guardado;
    private Volumen objetivo, observado;
    private long revision;
    private long recuperarHasta;
    private ScheduledFuture<?> aviso;
    private volatile boolean dormido;
    private volatile long ciclo;
    volatile boolean fijo;

    AudioPuente(Context contexto, Indicador indicador) {
        this.contexto = contexto.getApplicationContext();
        this.indicador = indicador;
        cola.setRemoveOnCancelPolicy(true);
        cola.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy());
    }

    private Altavoz canal() {
        AudioManager gestor = contexto.getSystemService(AudioManager.class);
        fijo = gestor.isVolumeFixed();
        return new Altavoz(gestor);
    }

    private void proteger(Runnable tarea) {
        if (cola.isShutdown()) return;
        try {
            tarea.run();
        } catch (RuntimeException e) {
            Log.w("VolPuente", "No se pudo completar la operación de audio", e);
        }
    }

    private void cargar() {
        if (guardado != null) return;
        try {
            guardado = VolumenGuardado.abrir(contexto);
            if (guardado == null) return; // El usuario aún no puede abrir el XML anterior.
            if (objetivo == null) objetivo = guardado.leer();
            else guardado.guardar(objetivo); // Tecla recibida durante el arranque directo.
        } catch (RuntimeException e) {
            Log.w("VolPuente", "Volumen guardado temporalmente inaccesible", e);
        }
    }

    void iniciar() { recuperar(false); }

    void salidaCambiada() { recuperar(true); }

    void dormir() {
        dormido = true;
        ciclo++;
        cola.execute(() -> {
            cancelar();
            pulsos.limpiar();
        });
    }

    void despertar() {
        dormido = false;
        recuperar(true);
    }

    private void cancelar() {
        revision++;
        recuperarHasta = 0;
        if (aviso != null) aviso.cancel(false);
    }

    private void recuperar(boolean despertar) {
        long turno = ciclo;
        cola.execute(() -> proteger(() -> {
            if (dormido || ciclo != turno) return;
            cancelar();
            long version = revision;
            long inicio = SystemClock.elapsedRealtime();
            recuperarHasta = inicio + REPASOS[REPASOS.length - 1];
            for (long demora : REPASOS) {
                // En reposo el firmware suma y resta un paso. No intervenir entre esos dos pasos.
                Runnable comprobar = () -> proteger(() -> {
                    if (version != revision || dormido || ciclo != turno) return;
                    cargar();
                    Altavoz canal = canal();
                    boolean ultimo = demora == REPASOS[REPASOS.length - 1];
                    boolean verificado = objetivo != null && (!despertar || demora >= 750)
                            && objetivo.restaurar(canal);
                    observado = canal.leer();
                    if (demora == 0) Inicio.marca("Audio listo " + observado.nivel
                            + ", silencio=" + observado.silencio);
                    if (ultimo && objetivo != null) {
                        Inicio.marca((verificado ? "Volumen confirmado " : "Volumen pendiente ")
                                + objetivo.nivel + ", silencio=" + objetivo.silencio);
                    }
                });
                if (demora == 0) comprobar.run();
                else cola.schedule(comprobar, demora, TimeUnit.MILLISECONDS);
            }
        }));
    }

    void observar() {
        long ahora = SystemClock.elapsedRealtime();
        long turno = ciclo;
        cola.execute(() -> proteger(() -> {
            if (dormido || turno != ciclo || ahora < recuperarHasta) return;
            if (aviso != null) aviso.cancel(false);
            aviso = cola.schedule(() -> proteger(() -> {
                if (dormido || turno != ciclo) return;
                Altavoz canal = canal();
                Volumen lectura = canal.leer();
                if (observado != null && !observado.coincide(lectura)) {
                    mostrar(lectura, canal, ahora, "sistema");
                }
                observado = lectura;
            }), 500, TimeUnit.MILLISECONDS);
        }));
    }

    // Ráfaga «orgánica» por radio (debajo de la sábana): el control manda el volumen como un toque aunque se mantenga pulsado, así que
    // los toques seguidos aceleran. Solo en la cola de audio. Toque nº k de una racha (≤650 ms entre toques, misma tecla): 1,1,2,2,3,3,4 pasos (tope 4).
    private static final long RACHA_MS = 650;
    private long ultimoToqueRadio;
    private String ultimaOrdenRadio = "";
    private double emaGapRadio = -1;   // media móvil del tiempo entre toques seguidos (ms); -1 = sin racha

    /** Pasos por toque, proporcional a qué tan rápido se está tocando (no solo cuántos toques van).
     *  Un toque cada ~600 ms o más lento siempre da 1 paso; tocar más rápido sube suave, sin saltos de golpe. */
    private int pasosPorRacha(String orden, int via, long ahora) {
        if (via != Pulsos.RADIO || !("UP".equals(orden) || "DOWN".equals(orden))) return 1;
        boolean sigueRacha = orden.equals(ultimaOrdenRadio) && ahora - ultimoToqueRadio <= RACHA_MS;
        if (sigueRacha) {
            long brecha = ahora - ultimoToqueRadio;
            emaGapRadio = emaGapRadio < 0 ? brecha : emaGapRadio * 0.55 + brecha * 0.45;
        } else {
            emaGapRadio = -1;
        }
        ultimoToqueRadio = ahora;
        ultimaOrdenRadio = orden;
        if (emaGapRadio < 0) return 1;
        int pasos = (int) Math.round(600.0 / Math.max(emaGapRadio, 70));
        return Math.max(1, Math.min(5, pasos));
    }

    void pulsar(String orden, boolean local, long inicio) {
        pulsar(orden, local, inicio, inicio + 750, resultado -> {});
    }

    void pulsar(String orden, int via, long inicio) {
        pulsar(orden, via, inicio, inicio + 750, resultado -> {});
    }

    void pulsar(String orden, boolean local, long inicio, long vence, Consumer<Character> respuesta) {
        pulsar(orden, local ? Pulsos.IR : Pulsos.RADIO, inicio, vence, respuesta);
    }

    private void pulsar(String orden, int via, long inicio, long vence, Consumer<Character> respuesta) {
        long turno = ciclo;
        cola.execute(() -> {
            char resultado = 'F';
            boolean registrado = false;
            try {
                long ahora = SystemClock.elapsedRealtime();
                if (dormido || turno != ciclo || ahora >= vence || cola.isShutdown()) return;
                if (!pulsos.primero(orden, via, inicio)) {
                    resultado = 'D';
                    return;
                }
                registrado = true;
                cargar();
                Altavoz canal = canal();
                boolean altavoz = canal.altavozRegulable();
                boolean recuperando = ahora < recuperarHasta;
                if (fijo || dormido || turno != ciclo || SystemClock.elapsedRealtime() >= vence) return;
                if (altavoz && recuperando && objetivo != null && !objetivo.restaurar(canal)) {
                    Log.w("VolPuente", "No se pudo recuperar el nivel antes de la tecla");
                }
                Volumen antes = canal.leer();
                if (dormido || turno != ciclo || SystemClock.elapsedRealtime() >= vence) return;
                if (altavoz && antes.silencio && objetivo != null && objetivo.silencio
                        && objetivo.nivel > 0 && "MUTE".equals(orden)) {
                    // El índice oculto de Android pudo cambiar durante el reposo.
                    if (!new Volumen(objetivo.nivel, false).restaurar(canal)) return;
                } else {
                    int pasos = pasosPorRacha(orden, via, ahora);
                    for (int i = 0; i < pasos; i++) canal.ajustar(orden);
                }
                cancelar();
                observado = canal.leer();
                resultado = 'A';
                if (altavoz && canal.altavozRegulable()) {
                    Volumen elegido = Volumen.elegido(orden, antes, observado, objetivo);
                    if (elegido != null) {
                        objetivo = elegido;
                        if (guardado != null) guardado.guardar(elegido);
                        if (recuperando) verificarEleccion(elegido, turno, revision);
                    }
                }
                mostrar(observado, canal, inicio, via == Pulsos.IR ? "IR" : via == Pulsos.CEC ? "CEC" : "Fire");
            } catch (RuntimeException e) {
                Log.w("VolPuente", "Fallo al aplicar la tecla de audio", e);
            } finally {
                if (registrado && resultado == 'F') pulsos.fallido();
                respuesta.accept(resultado);
            }
        });
    }

    private void verificarEleccion(Volumen elegido, long turno, long version) {
        // Una tecla puede caer entre el +1 y el -1 del firmware. Solo se repasa su nuevo valor.
        recuperarHasta = SystemClock.elapsedRealtime() + 750;
        cola.schedule(() -> proteger(() -> {
            if (revision != version || ciclo != turno || dormido || objetivo != elegido) return;
            Altavoz canal = canal();
            if (elegido.restaurar(canal)) observado = canal.leer();
        }), 750, TimeUnit.MILLISECONDS);
    }

    private void mostrar(Volumen lectura, Altavoz canal, long inicio, String origen) {
        indicador.mostrar(lectura.nivel, canal.maximo(), lectura.silencio, inicio, origen);
    }

    void detener() {
        dormido = true;
        ciclo++;
        cola.shutdownNow();
    }
}
