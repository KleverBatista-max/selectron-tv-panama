package com.john.volpuente.tv;

/** El aviso CEC trae un entero de la tabla MW_CEC_UI del firmware (EnumCecUICommand). */
final class CecOrden {
    static char tecla(int orden) {
        switch (orden) {
            case 8: return 'U';
            case 9: return 'D';
            case 10: return 'M';
            case 21: // conmutar
            case 23: return 'P'; // apagar
            default: return 0;
        }
    }
}
