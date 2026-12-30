package com.john.volpuente.tv;

/** Preferencia del altavoz. El índice audible se conserva aunque Android lea cero en silencio. */
final class Volumen {
    final int nivel;
    final boolean silencio;

    Volumen(int nivel, boolean silencio) {
        this.nivel = nivel;
        this.silencio = silencio;
    }

    boolean coincide(Volumen lectura) {
        return silencio == lectura.silencio && (silencio || nivel == lectura.nivel);
    }

    interface Canal {
        Volumen leer();
        void fijar(int nivel);
        void silenciar(boolean silencio);
        boolean altavozRegulable();
        int minimo();
        int maximo();
    }

    // No recortar ni trasladar el volumen de los altavoces a otra escala o a auriculares.
    boolean restaurar(Canal canal) {
        if (nivel < canal.minimo() || nivel > canal.maximo() || !canal.altavozRegulable()) {
            return false;
        }
        Volumen actual = canal.leer();
        if (!coincide(actual)) {
            if (silencio) {
                canal.silenciar(true);
            } else {
                if (actual.silencio || actual.nivel != nivel) canal.fijar(nivel);
                if (nivel > 0 && canal.leer().silencio) canal.silenciar(false);
            }
        }
        return coincide(canal.leer()) && canal.altavozRegulable();
    }

    static Volumen elegido(String tecla, Volumen antes, Volumen despues, Volumen objetivo) {
        if ("MUTE".equals(tecla) && antes.silencio == despues.silencio) return null;
        if (!antes.silencio && !despues.silencio) {
            // No adoptar una lectura ajena en sentido contrario al de la tecla.
            int paso = despues.nivel - antes.nivel;
            if (("UP".equals(tecla) && paso < 0) || ("DOWN".equals(tecla) && paso > 0)) return null;
        }
        if (despues.silencio) {
            if ("DOWN".equals(tecla) && !antes.silencio && antes.nivel == 1) {
                return new Volumen(0, true);
            }
            int audible = !antes.silencio ? antes.nivel
                    : objetivo != null ? objetivo.nivel : antes.nivel;
            if (audible == 0 && antes.silencio && objetivo == null) return null;
            return new Volumen(audible, true);
        }
        return despues;
    }
}
