package com.john.volpuente.fire;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.SystemClock;
import android.util.Log;

import com.john.volpuente.Clasico;
import com.john.volpuente.Firma;
import com.john.volpuente.Inicio;
import com.john.volpuente.Provision;
import com.john.volpuente.Radio;
import com.john.volpuente.Trama;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;

/** Un escritor por radio. Solo se retira la cabeza confirmada o caducada. */
final class Cliente extends Radio {
    private final Object cambio = new Object();
    private final Buzon buzon = new Buzon();
    private Sesion actual;
    private Thread escritor, red;
    private Udp udp;
    private byte[] enviar, recibir;
    private boolean dormido;
    private final Runnable suspenderLector;
    private Context contexto;

    Cliente(Runnable suspenderLector) { this.suspenderLector = suspenderLector; }

    private static final class Sesion {
        final BluetoothSocket socket;
        final long reto;
        final OutputStream salida;
        long negociarHasta, ultimoAviso, pantallaHasta;
        boolean ampliada, responder, probar;

        Sesion(BluetoothSocket socket, long reto) throws IOException {
            this.socket = socket;
            this.reto = reto;
            salida = socket.getOutputStream();
        }
    }

    @Override public synchronized void iniciar(Context contexto) {
        if (escritor != null) return;
        this.contexto = contexto.getApplicationContext();
        byte[] raiz = Provision.leer(contexto);
        if (raiz != null) {
            enviar = Firma.derivar(raiz, "bt/fire");
            recibir = Firma.derivar(raiz, "bt/tv");
            udp = new Udp(raiz);
        }
        super.iniciar(contexto);
        escritor = Inicio.interactivo("JK-Envio").newThread(this::escribirPendientes);
        escritor.start();
        if (udp != null) {
            red = new Thread(this::respaldo, "JK-UDP");
            red.start();
        }
    }

    /** Dirección Bluetooth del TV: la escribe el instalador del Fire. La de respaldo es la que traen de fábrica estas placas. */
    private String direccion() {
        String d = android.provider.Settings.Global.getString(contexto.getContentResolver(), "jk_tv_bt");
        return BluetoothAdapter.checkBluetoothAddress(d) ? d : "22:22:55:66:77:88";
    }

    @Override protected void sesion(BluetoothAdapter adaptador) throws Exception {
        try (BluetoothSocket socket = adaptador.getRemoteDevice(direccion())
                .createInsecureRfcommSocketToServiceRecord(Clasico.CANAL)) {
            usar(socket, 8000);
            socket.connect();
            if (!vigente(socket)) return;
            usar(socket, 3000);
            DataInputStream entrada = new DataInputStream(socket.getInputStream());
            long reto = Clasico.leerSaludo(entrada);
            Sesion s = new Sesion(socket, reto);
            // El TV antiguo ignora el identificador de un latido P. No enviarle extensiones.
            if (recibir != null) {
                escribir(socket, s.salida, Clasico.mensaje(reto, Clasico.NEGOCIAR, 'P'));
                s.negociarHasta = SystemClock.elapsedRealtime() + 180;
            }
            contacto(socket, 19000, false); // El servidor de 2fd8a02 pulsa cada 15 segundos.
            synchronized (cambio) {
                actual = s;
                Buzon.Orden primera = buzon.primera(SystemClock.elapsedRealtime());
                if (primera != null) primera.enviado = 0;
                cambio.notifyAll();
            }
            Inicio.marca("RFCOMM conectado y autenticado");
            while (vigente(socket)) {
                int primero = entrada.readUnsignedByte();
                Trama t = primero == 'P' ? null : Trama.leer(entrada, primero, recibir, reto);
                synchronized (cambio) {
                    if (!vigente(socket) || actual != s) return;
                    if (t == null) {
                        if (s.ampliada) continue;
                        s.responder = true;
                    } else if (t.tipo == 'V') {
                        s.ampliada = true;
                        s.probar = true;
                        Inicio.marca("Acuses RFCOMM VP2");
                    } else if (!s.ampliada) {
                        throw new IOException("Sin negociación VP2");
                    } else if (t.tipo == 'P') {
                        if (t.origen == 0) {
                            s.responder = true;
                            // El latido antiguo ('P') no informa de la ventana. Ignorar repeticiones.
                            if (t.id > s.ultimoAviso && (t.codigo == 'T' || t.codigo == 'N')) {
                                s.ultimoAviso = t.id;
                                s.pantallaHasta = t.codigo == 'T' ? SystemClock.elapsedRealtime() + 600000 : 0;
                            }
                        }
                    } else {
                        confirmar(t, reto);
                    }
                    contacto(socket, s.ampliada ? 10500 : 19000, s.ampliada);
                    cambio.notifyAll();
                }
            }
        } finally {
            synchronized (cambio) {
                actual = null;
                cambio.notifyAll();
            }
        }
    }

    boolean pantallaTv(long ahora) {
        synchronized (cambio) {
            return actual != null && vigente(actual.socket) && ahora < actual.pantallaHasta;
        }
    }

    boolean enviar(char codigo) {
        synchronized (cambio) {
            if (!activa() || dormido) return false;
            if (!buzon.agregar(codigo, SystemClock.elapsedRealtime())) {
                Log.w("VolPuente", "Cola de volumen llena");
                return false;
            }
            cambio.notifyAll();
        }
        despertar();
        return true;
    }

    private void confirmar(Trama respuesta, long reto) {
        long ahora = SystemClock.elapsedRealtime();
        if (buzon.confirmar(buzon.primera(ahora), respuesta, reto, ahora)) {
            if (respuesta.tipo == 'F') Log.w("VolPuente", "Orden rechazada " + respuesta.id);
            cambio.notifyAll();
        }
    }

    private void esperar(long demora) {
        try { cambio.wait(demora); } catch (InterruptedException ignored) {}
    }

    private void escribirPendientes() {
        while (activa()) {
            Sesion s;
            Buzon.Orden orden;
            Trama paquete = null;
            synchronized (cambio) {
                if (!activa()) return;
                s = actual;
                long ahora = SystemClock.elapsedRealtime();
                orden = buzon.primera(ahora);
                if (s == null || !vigente(s.socket)) {
                    esperar(0);
                    continue;
                }
                if (s.probar || s.responder) {
                    orden = null;
                    if (s.ampliada) {
                        paquete = s.probar ? buzon.ping(s.reto)
                                : new Trama('P', s.reto, 0, 0, 'P', 0);
                    }
                    s.probar = s.responder = false;
                } else if (orden == null || dormido) {
                    esperar(0);
                    continue;
                } else if (!s.ampliada && (ahora < s.negociarHasta || orden.requiereAcuse)) {
                    esperar(Math.max(1, Math.min(orden.vence, orden.requiereAcuse
                            ? orden.vence : s.negociarHasta) - ahora));
                    continue;
                } else if (orden.enviado != 0 && ahora - orden.enviado < 180) {
                    esperar(Math.min(orden.vence - ahora, orden.enviado + 180 - ahora));
                    continue;
                } else if (s.ampliada) {
                    paquete = buzon.trama(orden, 'O', s.reto, ahora);
                    orden.requiereAcuse = true;
                    orden.enviado = ahora;
                }
            }
            try {
                byte[] datos;
                if (paquete != null) {
                    byte[] prefijo = Clasico.mensaje(s.reto, Clasico.DATOS, 'P');
                    datos = ByteBuffer.allocate(prefijo.length + Trama.TAMANO)
                            .put(prefijo).put(paquete.codificar(enviar)).array();
                } else {
                    datos = orden == null ? Clasico.mensaje(s.reto, 0, 'P')
                            : Clasico.mensaje(s.reto, (int) orden.id, orden.codigo);
                }
                synchronized (cambio) {
                    if (actual != s || (orden != null
                            && orden != buzon.primera(SystemClock.elapsedRealtime()))) continue;
                }
                if (paquete != null && paquete.origen != 0) {
                    // Una escritura aceptada por la pila local no prueba que el TV siga escuchando.
                    esperarRespuesta(s.socket, 350);
                }
                escribir(s.socket, s.salida, datos);
                if (orden != null && paquete == null) {
                    // La versión anterior no dispone de acuses de orden.
                    synchronized (cambio) {
                        buzon.enviadoClasico(orden);
                        cambio.notifyAll();
                    }
                }
            } catch (Exception e) {
                if (activa()) Log.w("VolPuente", "Fallo de escritura RFCOMM", e);
                cerrar(s.socket);
            }
        }
    }

    private boolean pendiente(Buzon.Orden orden) {
        synchronized (cambio) {
            return activa() && !dormido && buzon.primera(SystemClock.elapsedRealtime()) == orden;
        }
    }

    private void respaldo() {
        while (activa()) {
            Buzon.Orden orden;
            Trama consulta;
            synchronized (cambio) {
                if (!activa()) return;
                long ahora = SystemClock.elapsedRealtime();
                orden = buzon.primera(ahora);
                if (orden == null || dormido) {
                    esperar(0);
                    continue;
                }
                // Bluetooth tiene preferencia. UDP trabaja en su propio hilo solo si falta respuesta.
                if (actual != null && vigente(actual.socket)
                        && (orden.enviado == 0 || ahora - orden.enviado < 110)) {
                    esperar(Math.min(orden.vence - ahora, 110));
                    continue;
                }
                consulta = buzon.trama(orden, 'C', 0, ahora);
            }
            try {
                udp.intentar(consulta, orden.vence, () -> pendiente(orden), reto -> {
                    synchronized (cambio) {
                        if (!pendiente(orden)) return null;
                        orden.requiereAcuse = true;
                        return buzon.trama(orden, 'O', reto, SystemClock.elapsedRealtime());
                    }
                }, respuesta -> {
                    synchronized (cambio) { confirmar(respuesta, respuesta.reto); }
                });
            } catch (Exception e) {
                if (activa()) Log.w("VolPuente", "Respaldo UDP no disponible", e);
            }
            synchronized (cambio) {
                if (pendiente(orden)) esperar(100);
            }
        }
    }

    @Override protected void pantalla(boolean encendida) {
        synchronized (cambio) {
            dormido = !encendida;
            if (dormido) buzon.limpiar();
            else if (actual != null && actual.ampliada) actual.probar = true;
            cambio.notifyAll();
        }
        if (!encendida) {
            if (udp != null) udp.cerrar();
            suspenderLector.run();
        }
    }

    @Override public synchronized void detener(Context contexto) {
        super.detener(contexto);
        synchronized (cambio) {
            buzon.limpiar();
            cambio.notifyAll();
        }
        if (udp != null) udp.cerrar();
        terminar(escritor);
        terminar(red);
    }
}
