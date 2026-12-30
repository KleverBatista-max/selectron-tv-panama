package com.john.volpuente.tv;

/** Solo se arma tras una sesión estable, nunca al abrir una entrada vacía. */
final class SignalGate {
    enum Signal { OTHER, STABLE, NEGOTIATING, LOST, OFF }
    private long stableSince=-1, lostSince=-1, last=-1;
    private boolean armed;
    void reset(){stableSince=lostSince=last=-1;armed=false;}
    boolean sample(Signal signal,long now){
        if(last>=0 && now-last>1500)reset();
        last=now;
        if(signal==Signal.OTHER){reset();return false;}
        if(signal==Signal.STABLE){
            lostSince=-1;
            if(stableSince<0)stableSince=now;
            if(now-stableSince>=2000)armed=true;
            return false;
        }
        stableSince=-1;
        if(!armed || signal==Signal.NEGOTIATING){lostSince=-1;return false;}
        if(lostSince<0)lostSince=now;
        if(signal!=Signal.OFF || now-lostSince<5000)return false;
        reset();
        return true;
    }
}
