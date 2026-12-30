package com.john.volpuente.tv;

import android.accessibilityservice.AccessibilityService;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.util.regex.Pattern;
import static com.john.volpuente.tv.SignalGate.Signal;

/** El Selectron identifica HDMI 3 con source 11 y receptor físico 0. */
final class HdmiSleep {
    private static final String TAG="JK-HDMI";
    private static final Pattern PORT=Pattern.compile("work_port\\s*:\\s*0\\s*\\|");
    private static final Pattern LOST=Pattern.compile("cur_port_state\\s*:\\s*no signal\\s*\\|");
    private final Teclas service;
    private final PowerManager power;
    private final HandlerThread thread = new HandlerThread("JK-HDMI", android.os.Process.THREAD_PRIORITY_BACKGROUND);
    private final Handler principal=new Handler(Looper.getMainLooper());
    private volatile Object ciclo=new Object();
    private Handler handler;
    private final SignalGate gate=new SignalGate();
    private final Ps5Apagada apagada=new Ps5Apagada();
    private final FireApagado fireApagado=new FireApagado();
    private static final Pattern PUERTO_FIRE=Pattern.compile("cur_port\\s*:\\s*port2\\s*\\|.*work_port\\s*:\\s*2\\s*\\|");
    private Entradas.Fija fija;
    private static final Pattern STABLE=Pattern.compile("cur_port_state\\s*:\\s*stable\\s*\\|");
    private static final Pattern OFF=Pattern.compile("5v_det_port0\\s*:\\s*off\\s*\\|");
    private static final Pattern ON=Pattern.compile("5v_det_port0\\s*:\\s*on\\s*\\|");
    private volatile boolean running;

    private String state="", estadoFire="";
    HdmiSleep(Teclas service){
        this.service=service;
        power=service.getSystemService(PowerManager.class);
    }
    void start(){
        if(running)return;
        running=true;
        try{ arrancar(); }catch(RuntimeException e){ running=false; Log.e(TAG,"el vigilante HDMI no arrancó",e); throw e; }
    }
    private void arrancar(){
        fija=new Entradas.Fija(service);
        fija.conectar();
        // Almacenamiento PROTEGIDO DEL DISPOSITIVO: la app arranca antes de desbloquear el normal (directBootAware) y leerlo
        // lanzaba una excepción que dejaba el vigilante HDMI SIN ARRANCAR tras reiniciar (bug de v57, hallado 16 dic 12:30).
        try{fuenteReal=prefs().getInt("real",9);}catch(RuntimeException e){fuenteReal=9;Log.w(TAG,"leer real",e);}
        thread.start();
        handler=new Handler(thread.getLooper());
        Object inicial=ciclo;
        handler.post(()->{
            com.john.volpuente.Inicio.marca("Vigilante HDMI listo");
            if(ARRANQUE_NEUTRO)handler.postDelayed(()->{
                if(vigente(inicial)&&fuenteActual()==MEDIA1)seleccionar(fuenteReal-8,inicial,true);
            },3000);
            tick();
        });
        android.content.IntentFilter f=new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_ON);
        f.addAction(android.content.Intent.ACTION_SCREEN_OFF);
        service.registerReceiver(alEncender,f);
    }
    private android.content.SharedPreferences prefs(){
        return service.createDeviceProtectedStorageContext().getSharedPreferences("hdmi",android.content.Context.MODE_PRIVATE);
    }
    void stop(){running=false;if(fija!=null)fija.soltar();try{service.unregisterReceiver(alEncender);}catch(RuntimeException ignored){}thread.quitSafely();}
    private Signal receiver() throws IOException {
        try(BufferedReader r=new BufferedReader(new FileReader("/proc/msp/hdmirx0"),2048)){
            boolean stable=false,lost=false;
            for(int i=0;i<10;i++){
                String line=r.readLine();
                if(line==null)break;
                if(line.contains("cur_port_state")){
                    if(!PORT.matcher(line).find())return Signal.OTHER;
                    stable=STABLE.matcher(line).find();
                    lost=LOST.matcher(line).find();
                }
                if(line.contains("5v_det_port0")){
                    if(stable && ON.matcher(line).find())return Signal.STABLE;
                    if(lost)return OFF.matcher(line).find()?Signal.OFF:Signal.LOST;
                    return Signal.NEGOTIATING;
                }
            }
        }
        return Signal.OTHER;
    }
    /** Receptor del Fire (puerto físico 2 = HDMI 1, source 9). Cada puerto tiene su archivo: el del Fire es hdmirx2
     *  (hdmirx0 es el de la PS5 y con el Fire dice siempre «no signal», medido 26 dic). OTRO si no se está viendo ese puerto. */
    private FireApagado.Estado receptorFire() throws IOException {
        try(BufferedReader r=new BufferedReader(new FileReader("/proc/msp/hdmirx2"),2048)){
            for(int i=0;i<10;i++){
                String line=r.readLine();
                if(line==null)break;
                if(line.contains("cur_port_state")){
                    if(!PUERTO_FIRE.matcher(line).find())return FireApagado.Estado.OTRO;
                    if(STABLE.matcher(line).find())return FireApagado.Estado.ESTABLE;
                    return LOST.matcher(line).find()?FireApagado.Estado.SIN_SENAL:FireApagado.Estado.NEGOCIANDO;
                }
            }
        }
        return FireApagado.Estado.OTRO;
    }
    /** 5 V del puerto de la PS5 (receptor 0), sin importar qué entrada se esté viendo. */
    private boolean cincoVoltios() throws IOException {
        try(BufferedReader r=new BufferedReader(new FileReader("/proc/msp/hdmirx0"),2048)){
            for(int i=0;i<10;i++){
                String line=r.readLine();
                if(line==null)break;
                if(line.contains("5v_det_port0"))return ON.matcher(line).find();
            }
        }
        return true;
    }
    /** Duerme el TV SIN cambiar de entrada (cambiarla al dormir puede hacer que el Fire lo despierte por CEC: John, 16 dic). */
    /** Entrada de ARRANQUE del middleware (MwSourceManager::SetBootSource, DBO 0x114). Cambiarla NO cambia lo que se ve.
     *  Al dormir se fija en MEDIA1 (13, el inicio del propio TV: sin CEC hacia el Fire ni la PS5) para que ningún despertar
     *  por CEC abra la última entrada y despierte a otro aparato (carrera de fábrica del MW, 16 dic). Al despertar se decide
     *  y se devuelve la de verdad. Nunca un HDMI «neutro»: si se conecta algo ahí se rompe (John). */
    static final int MEDIA1=13;
    /** v59: encendido otra vez + doble selección (ver «segunda»). Historia — v58: con arranque MEDIA1 la capa Java de CVTE restaura después persist.sys.last.source.id con Routing normal
     *  y puede ENCENDER la PS5 (prueba de John 10:45). Hasta resolver esa capa se deja el arranque de fábrica (17 = última). */
    static final boolean ARRANQUE_NEUTRO=true;
    private volatile int fuenteReal=-1;
    private static Object fuentes() throws Exception {
        Class<?> g=Class.forName("com.huanglong.android.tvapi.TvMwManager");
        Object mw=g.getMethod("getInstance").invoke(null);
        return mw.getClass().getMethod("getSourceManager").invoke(mw);
    }
    private static int arranque(Object sm) throws Exception { return (Integer)sm.getClass().getMethod("getBootSource").invoke(sm); }
    private static int fijarArranque(Object sm,int id) throws Exception { return (Integer)sm.getClass().getMethod("setBootSource",int.class).invoke(sm,id); }
    private static int actual(Object sm) throws Exception { return (Integer)sm.getClass().getMethod("getCurSourceId",int.class).invoke(sm,0); }
    /** Llamar ANTES de que el MW suspenda (SCREEN_OFF o antes de LOCK_SCREEN). */
    private synchronized void arranqueNeutro(String por){
        if(!ARRANQUE_NEUTRO)return;
        try{
            Object sm=fuentes();
            int cur=actual(sm), boot=arranque(sm);
            if(cur>=9&&cur<=12)fuenteReal=cur; else if(fuenteReal<0&&boot>=9&&boot<=12)fuenteReal=boot;
            if(boot==MEDIA1){Log.i(TAG,"arranque ya neutro ("+por+"), real="+fuenteReal);return;}
            int rc=fijarArranque(sm,MEDIA1);
            Log.i(TAG,"arranque neutro ("+por+"): rc="+rc+" boot "+boot+"->"+arranque(sm)+" actual="+cur+" real="+fuenteReal);
        }catch(Throwable e){Log.w(TAG,"arranque neutro",e);}
    }
    private boolean vigente(Object turno){
        return running && turno==ciclo && power.isInteractive();
    }
    private boolean seleccionar(int hdmi,Object turno,boolean soloNeutra){
        java.util.function.BooleanSupplier valido=()->vigente(turno)&&(!soloNeutra||fuenteActual()==MEDIA1);
        if(!valido.getAsBoolean())return false;
        boolean ok=fija.seleccionar(hdmi);
        return ok||Entradas.abrir(service.getApplicationContext(),principal,hdmi,valido);
    }
    /** CVTE restaura persist.sys.last.tv.source.id ~0.5 s después de despertar (al quitar el mute de la ventana). Escribirla
     *  con el destino ANTES de seleccionar hace que esa restauración no cambie nada. SELinux del TV está en permisivo de
     *  fábrica; si el sistema lo rechaza se registra y queda la segunda selección como respaldo. */
    private static boolean fijarUltima(int id){
        try{
            Class<?> sp=Class.forName("android.os.SystemProperties");
            sp.getMethod("set",String.class,String.class).invoke(null,"persist.sys.last.tv.source.id",String.valueOf(id));
            int leida=(Integer)sp.getMethod("getInt",String.class,int.class).invoke(null,"persist.sys.last.tv.source.id",-1);
            Log.i(TAG,"última TV fijada en "+id+" (leída "+leida+")");
            return leida==id;
        }catch(Throwable e){Log.w(TAG,"fijar última",e);return false;}
    }
    static int fuenteActual() {
        try{
            Class<?> sp=Class.forName("android.os.SystemProperties");
            return (Integer)sp.getMethod("getInt",String.class,int.class).invoke(null,"persist.sys.current.source.id",-1);
        }catch(Throwable e){return -1;}
    }
    /** El MW copia la entrada de arranque al EMPEZAR a suspender (antes de que nos llegue SCREEN_OFF, medido 16 dic 10:39),
     *  así que se mantiene en MEDIA1 TODO el tiempo que el TV está encendido y se reafirma si CVTE la reescribe al cambiar de
     *  entrada. La entrada real se lleva aparte (fuenteReal) y se guarda para el arranque en frío. */
    private long ultimaRevision; private int fuenteRevisada=-2;
    private void mantenerArranque(long ahora){
        int cur=fuenteActual();
        if(cur>=9&&cur<=12&&cur!=fuenteReal){fuenteReal=cur;guardarReal(cur);}
        if(!ARRANQUE_NEUTRO){
            if(fuenteRevisada==-2){fuenteRevisada=-3;try{Object sm=fuentes();if(arranque(sm)==MEDIA1)Log.i(TAG,"arranque de fábrica restaurado rc="+fijarArranque(sm,17));}catch(Throwable e){Log.w(TAG,"restaurar arranque",e);}}
            return;
        }
        if(cur==fuenteRevisada&&ahora-ultimaRevision<10000)return;
        fuenteRevisada=cur;ultimaRevision=ahora;
        try{Object sm=fuentes();int b=arranque(sm);if(b!=MEDIA1){int rc=fijarArranque(sm,MEDIA1);Log.i(TAG,"arranque "+b+"->"+MEDIA1+" rc="+rc+" (real="+fuenteReal+")");}}
        catch(Throwable e){Log.w(TAG,"mantener arranque",e);ultimaRevision=ahora+60000;}
    }
    private void guardarReal(int id){
        try{prefs().edit().putInt("real",id).apply();}catch(RuntimeException e){Log.w(TAG,"guardar real",e);}
    }

    /** Al despertar, CVTE guarda en un mensaje diferido persist.sys.last.tv.source.id (leída ~0.3 s tras SCREEN_ON, ANTES de
     *  que nuestra app reciba SCREEN_ON a ~1.8 s) y luego la selecciona con Set Stream Path: si era HDMI 3 y despertó el Fire,
     *  ENCIENDE LA PS5 (16 dic 11:26). Al dormir se deja en MEDIA1: esa restauración no toca ningún HDMI y decide la app. */
    private synchronized void ultimaVigente(Object turno,int id){
        if(vigente(turno))fijarUltima(id);
    }
    private synchronized void ultimaNeutra(Object turno){
        if(!ARRANQUE_NEUTRO)return;
        fijarUltima(MEDIA1);
        // el MW copia la actual en last.tv al pasar a MEDIA1 al suspender: reescribir por si llegó después
        principal.postDelayed(()->{if(running&&turno==ciclo&&!power.isInteractive())fijarUltima(MEDIA1);},400);
    }
    private void dormir(String motivo){
        if(!running||!power.isInteractive())return;
        arranqueNeutro(motivo);
        boolean ok=service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
        Log.i(TAG,motivo+": reposo "+ok);
    }

    private final android.content.BroadcastReceiver alEncender=new android.content.BroadcastReceiver(){
        private int alDormir=-1;
        @Override public void onReceive(android.content.Context c,android.content.Intent i){
            service.vigilarVentana(android.content.Intent.ACTION_SCREEN_ON.equals(i.getAction()));
            Object anterior=ciclo, turno=new Object();
            ciclo=turno;
            handler.removeCallbacksAndMessages(anterior);
            if(android.content.Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
                arranqueNeutro("pantalla apagada");
                alDormir=fuenteReal;
                ultimaNeutra(turno);
                handler.post(()->{apagada.reiniciar();gate.reset();fireApagado.reiniciar();
                    try{ps5AlDormir=cincoVoltios();}catch(IOException e){ps5AlDormir=true;}
                    Log.i(TAG,"se apagó: 5V PS5="+ps5AlDormir);});
                return;
            }
            long inicio=SystemClock.uptimeMillis();
            int previa=alDormir<0?fuenteReal:alDormir;
            handler.postAtTime(()->{
                apagada.reiniciar();gate.reset();fireApagado.reiniciar();
                decidido=dudoso=false; destino=previa;
                despertar=cambioVisto=inicio; fuenteVista=-1; ultimoPedido=0; h3Desde=-1;
            },turno,inicio);
            for(long ms=0;ms<=30000;ms+=ms<1000?700:1000)
                handler.postAtTime(()->inicioAlEncender(turno),turno,inicio+ms);
        }
    };
    /** ¿Lo despertó un mensaje CEC (Fire o PS5)? hdmirx0 lo marca en `cec_wake_up`. Con el botón normal de encender (IR o panel) es «no»
     *  y el TV debe quedar donde se apagó, sin tocar nada (decisión de John, 16 dic). */
    private boolean despertoPorCec() throws IOException {
        try(BufferedReader r=new BufferedReader(new FileReader("/proc/msp/hdmirx0"),2048)){
            for(int i=0;i<10;i++){
                String line=r.readLine();
                if(line==null)break;
                if(line.contains("cec_wake_up"))return Pattern.compile("cec_wake_up\\s*:\\s*yes").matcher(line).find();
            }
        }
        return false;
    }
    /** 5 V de la PS5 cuando se apagó la pantalla: si estaban apagados y al despertar por CEC están encendidos, lo despertó la PS5. */
    private volatile boolean ps5AlDormir=true;
    private boolean decidido;
    private long ultimoPedido, despertar, cambioVisto, h3Desde;
    private int fuenteVista=-1;
    private void inicioAlEncender(Object turno){
        try{
            if(!vigente(turno))return;
            int cur=fuenteActual();
            if(!decidido){
                boolean cec=despertoPorCec(), v5=cincoVoltios();
                decidido=true;
                // IR/panel conserva la entrada capturada al recibir SCREEN_ON.
                if(cec){
                    if(!v5)destino=9;
                    else if(!ps5AlDormir)destino=11;
                    else dudoso=true;
                }
                if(destino<9||destino>12)destino=9;
                Log.i(TAG,"encendió: CEC="+cec+" 5V PS5="+v5+" (antes "+ps5AlDormir+") actual="+cur+" real="+fuenteReal+" -> "+destino+" ("+(SystemClock.uptimeMillis()-despertar)+" ms)");
            }
            long t=SystemClock.uptimeMillis();
            if(!vigente(turno))return;
            // En duda manda cualquier HDMI que tome el MW, incluso si coincide con la previa.
            if(dudoso && cur>=9 && cur<=12 && cur!=fuenteVista){
                destino=cur; h3Desde=-1; ultimaVigente(turno,cur);
            }
            int dest=destino;
            if(cur!=fuenteVista){fuenteVista=cur;cambioVisto=t;}
            if(cur==dest){
                if(h3Desde<0)h3Desde=t;
                if(t-h3Desde>=6000){handler.removeCallbacksAndMessages(turno);Log.i(TAG,"entrada "+dest+" estable");}
                return;
            }
            h3Desde=-1;
            if(dudoso){
                if(cur!=MEDIA1 || t-despertar<4000)return;
                // Sin reclamación nunca enviar Set Stream Path 3000 al posible despertar del Fire.
                dest=9;
            }
            if(ultimoPedido==0 || (t-cambioVisto>=5000 && t-ultimoPedido>=5000)){
                ultimoPedido=t;
                ultimaVigente(turno,dest);
                Log.i(TAG,"a la entrada "+dest+" ("+seleccionar(dest-8,turno,dudoso)+", "+(t-despertar)+" ms)");
                if(dudoso)return; // No insistir sobre una reclamación CEC tardía.
                // Al «desmutear» la pantalla CVTE (HisiScreenVendorManager.localeventScreenWindowMute) restaura, con un mensaje
                // diferido, persist.sys.last.tv.source.id = la entrada de ANTES de dormir (encendió la PS5 el 16 dic 10:45).
                // TvSourceManager.selectSource copia la actual a last.tv salvo si es MEDIA1: una 2.ª selección de la misma
                // entrada deja last.tv = destino y esa restauración ya no cambia nada.
                // Se hace EN SEGUIDA (no con postDelayed: el hilo puede ir atrasado y la restauración de CVTE llega a ~1.8 s).
                for(int i=0;i<25&&fuenteActual()!=dest;i++)SystemClock.sleep(20);
                if(vigente(turno)&&fuenteActual()==dest)Log.i(TAG,"segunda selección "+dest+" ("+fija.seleccionar(dest-8)+", "+(SystemClock.uptimeMillis()-despertar)+" ms)");
            }
        }catch(Exception e){Log.w(TAG,"inicio al encender",e);}
    }
    private int destino=9;
    private boolean dudoso;
    private void tick(){
        if(!running)return;
        long delay=500;
        try{
            boolean awake=power.isInteractive();
            Signal next=awake?receiver():Signal.OTHER;
            if(!next.name().equals(state)){
                Log.i(TAG,next.name());
                // Ya no se apaga la PS5 sola al volver al Fire (John, 15 dic): ahora se apaga con su propio
                // control, navegando por CEC con el control del Fire. Esto solo actualiza el estado.
                state=next.name();
            }
            delay=!awake?2000:next==Signal.OTHER?600:250;
            long ahora=SystemClock.elapsedRealtime();
            if(awake && running)mantenerArranque(ahora);
            // Ley: si la PS5 se apaga estando en HDMI 3, el TV se apaga solo (sin cambiar de entrada). Ver Ps5Apagada.
            if(awake && apagada.muestra(next==Signal.STABLE,next==Signal.LOST||next==Signal.NEGOTIATING,cincoVoltios(),ahora)){
                dormir("PS5 apagada");
            }
            // Regla del Fire (26 dic): dormido el Fire con el TV en HDMI 1 -> el TV se apaga a los 5 s. Ver FireApagado.
            FireApagado.Estado fire=awake&&fuenteActual()==9?receptorFire():FireApagado.Estado.OTRO;
            if(fire!=FireApagado.Estado.OTRO&&!fire.name().equals(estadoFire))Log.i(TAG,"Fire "+fire);
            estadoFire=fire.name();
            if(awake && fireApagado.muestra(fire,Teclas.pantallaPropia&&!Teclas.soloBarra,ahora) && fuenteActual()==9 && power.isInteractive() && running){
                dormir("Fire apagado en HDMI 1");
            }
            // Respaldo: sigue en HDMI 3 sin señal y sin 5 V durante 5 s.
            if(gate.sample(next,ahora) && fuenteActual()==11 && receiver()==Signal.OFF && power.isInteractive() && running){
                dormir("HDMI 3 sin señal y sin 5 V");
            }
        }catch(Exception e){
            gate.reset();
            if(!"error".equals(state))Log.w(TAG,"Lectura cancelada",e);
            state="error";delay=2000;
        }
        if(running)handler.postDelayed(this::tick,delay);
    }
}
