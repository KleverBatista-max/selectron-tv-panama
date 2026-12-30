#!/system/bin/sh
# Parche Selectron / Wisdom Share. Corre como root en el propio televisor.
# Uso: parche.sh revisar | ir | confirmar | instalar | restaurar
# Todo lo que toca queda respaldado UNA vez en /data/jk/original, antes del primer cambio.
C=/cdata/project_id/1; IR=$C/ir/key.xml; LOGO=$C/logo/logo.jpg; ANIM=$C/bootanimation/bootanimation.zip
AJ=$C/menu_config_xml/setting.properties
D=/data/jk; O=$D/original; T=/data/local/tmp/jk-parche; P=com.john.volpuente.tv
GLOBAL=/vendor/app/LiteTvGlobalUI/LiteTvGlobalUI.apk
GLOBAL_OK=c7b2a3467d042fcf28b43f85b4a03644   # firmware en el que está probado el parche completo
ESPERA=${JK_ESPERA_IR:-90}

morir() { echo "ERROR: $1" >&2; exit 1; }
md5() { md5sum "$1" 2>/dev/null | cut -d' ' -f1; }
abrir() { mount -o remount,rw "$1" || morir "no se pudo abrir $1 para escritura"; }
cerrar() { sync; mount -o remount,ro "$1" 2>/dev/null || echo "$1 vuelve a solo lectura al reiniciar"; }

# poner ORIGEN DESTINO: copia al lado, compara y cambia de golpe. Un corte de luz no deja archivos a medias.
poner() {
    cp "$1" "$2.nuevo" && cmp -s "$1" "$2.nuevo" || { rm -f "$2.nuevo"; echo "ERROR: falló la copia a $2" >&2; return 1; }
    chmod 644 "$2.nuevo"; mv "$2.nuevo" "$2" && restorecon "$2" 2>/dev/null
}

completo() {
    [ "$(md5 $GLOBAL)" = $GLOBAL_OK ] && [ "$(getprop ro.boot.selinux)" = permissive ] &&
        [ -x /system/bin/uinput ] && grep -qx 'enable_function_show_back_light_bar=false' $AJ
}

revisar() {
    echo "modelo=$(getprop ro.product.model)"
    [ "$(id -u)" = 0 ] || { echo "estado=sin-root"; return; }
    for f in $IR $LOGO $ANIM; do [ -f $f ] || { echo "estado=incompatible"; echo "falta=$f"; return; }; done
    [ -d /system/priv-app/PuenteTv ] && [ ! -f $D/fase ] && { echo "estado=version-de-pruebas"; return; }
    [ -f $D/fase ] && { echo "estado=instalado"; echo "fase=$(cat $D/fase)"; }
    completo && echo "parche=completo" || echo "parche=basico"
}

respaldar() {
    [ -f $O/listo ] && return 0
    mkdir -p $O && chmod 700 $D || morir "no se pudo crear el respaldo"
    cp $IR $O/key.xml && cp $LOGO $O/logo.jpg && cp $ANIM $O/bootanimation.zip || morir "respaldo incompleto; no se cambió nada"
    [ -f $AJ ] && { cp $AJ $O/setting.properties || morir "respaldo incompleto; no se cambió nada"; }
    cmp -s $IR $O/key.xml && cmp -s $LOGO $O/logo.jpg && cmp -s $ANIM $O/bootanimation.zip || morir "el respaldo no coincide; no se cambió nada"
    sync; touch $O/listo
}

poner_ir() { abrir /cdata; poner "$1" $IR; r=$?; cerrar /cdata; [ $r = 0 ] && setprop ctl.restart vendor.ir_user; return $r; }

ir() {
    [ -s $T/ir-normal.xml ] && [ -s $T/ir-jk.xml ] || morir "faltan las tablas IR"
    respaldar
    cp $IR $D/ir-antes.xml || morir "sin copia de la tabla"
    cp $T/ir-normal.xml $T/ir-jk.xml $D/ || morir "sin espacio"
    rm -f $D/ir-confirmado
    # Al reinstalar, la guardia no debe cambiar la tabla a mitad de la prueba.
    [ -f $D/fase ] && setprop ctl.stop jkguardia
    # Red de seguridad: corre aparte, así que funciona aunque se cierre la app.
    setsid sh $T/parche.sh rescate >/dev/null 2>&1 </dev/null &
    poner_ir $D/ir-normal.xml || morir "no se cambió la tabla IR"
    echo "tabla de prueba puesta"
}

rescate() {
    i=0; while [ $i -lt $ESPERA ]; do [ -f $D/ir-confirmado ] && return 0; sleep 1; i=$((i+1)); done
    poner_ir $D/ir-antes.xml; log -t JK-Parche "nadie confirmó: tabla IR anterior restaurada"
    [ -f $D/fase ] && setprop ctl.start jkguardia
}

confirmar() {
    cmp -s $D/ir-normal.xml $IR || morir "la tabla de prueba ya no está puesta; repite la instalación"
    touch $D/ir-confirmado; echo "control confirmado"
}

instalar() {
    [ -f $O/listo ] && [ -f $D/ir-confirmado ] || morir "primero hay que confirmar el control"
    abrir /cdata
    poner $T/logo.jpg $LOGO && poner $T/bootanimation.zip $ANIM; r=$?
    if [ $r = 0 ] && completo; then
        if grep -q '^show_signal_fragment_delay_time=' $AJ; then
            sed 's/^show_signal_fragment_delay_time=.*/show_signal_fragment_delay_time=2000000000/' $AJ > $T/aj && poner $T/aj $AJ || r=1
        fi
        [ -d /cdata/overlay ] || touch $O/sin-overlay
        mkdir -p /cdata/overlay && chmod 755 /cdata/overlay
        [ "$(md5 $T/sin-barra.apk)" = "$(md5 /cdata/overlay/JKSinBarra.apk)" ] || poner $T/sin-barra.apk /cdata/overlay/JKSinBarra.apk || r=1
    fi
    cerrar /cdata
    [ $r = 0 ] || { deshacer; morir "no se pudo escribir en /cdata; se devolvió lo original"; }
    if ! completo; then echo basico > $D/fase; echo "parche básico instalado"; return; fi
    [ -f $D/pareja.bin ] || cp $T/pareja.bin $D/pareja.bin
    chmod 600 $D/pareja.bin
    # La tabla con F10-F12 no se pone aquí: la pone la guardia cuando la app ya está viva.
    echo pendiente > $D/fase
    abrir /
    mkdir -p /system/priv-app/PuenteTv && chmod 755 /system/priv-app/PuenteTv &&
    poner $T/privapp-permissions-puente-tv.xml /system/etc/permissions/privapp-permissions-puente-tv.xml &&
    poner $T/puente-tv.apk /system/priv-app/PuenteTv/PuenteTv.apk &&
    poner $T/puenteteclado.sh /system/bin/puenteteclado.sh &&
    poner $T/jkguardia.sh /system/bin/jkguardia.sh &&
    poner $T/puenteteclado.rc /system/etc/init/puenteteclado.rc &&
    poner $T/jkguardia.rc /system/etc/init/jkguardia.rc
    r=$?
    [ $r = 0 ] && restorecon /system/priv-app/PuenteTv 2>/dev/null
    cerrar /
    [ $r = 0 ] || { deshacer; morir "no se pudo escribir en /system; se devolvió lo original"; }
    rm -rf /data/system/package_cache/*
    echo "parche completo instalado"
}

deshacer() {
    [ -f $O/listo ] || morir "no hay respaldo en este televisor"
    r=0
    abrir /cdata
    poner $O/key.xml $IR || r=1
    poner $O/logo.jpg $LOGO || r=1
    poner $O/bootanimation.zip $ANIM || r=1
    [ -f $O/setting.properties ] && { poner $O/setting.properties $AJ || r=1; }
    rm -f /cdata/overlay/JKSinBarra.apk; [ -f $O/sin-overlay ] && rmdir /cdata/overlay 2>/dev/null
    cerrar /cdata
    abrir /
    rm -f /system/etc/init/jkguardia.rc /system/etc/init/puenteteclado.rc /system/bin/jkguardia.sh /system/bin/puenteteclado.sh
    rm -f /system/etc/permissions/privapp-permissions-puente-tv.xml; rm -rf /system/priv-app/PuenteTv
    cerrar /
    rm -rf /data/system/package_cache/*
    rm -f $D/fase
    return $r
}

restaurar() {
    [ -f $O/listo ] || morir "no hay respaldo en este televisor"
    if [ "$(cat $D/fase 2>/dev/null)" != basico ] && pm path $P >/dev/null 2>&1; then
        s=$(settings get secure enabled_accessibility_services)
        s=$(echo ":$s:" | sed "s#:$P/$P.Teclas:#:#; s#:$P/.Teclas:#:#; s#^:##; s#:\$##")
        [ -n "$s" ] && settings put secure enabled_accessibility_services "$s" || settings delete secure enabled_accessibility_services
        cmd overlay disable --user 0 com.john.jksinbarra
        for a in com.cvte.dssshare.dlna com.screenshare.platform com.maxhub.screenshare.server.tv com.huanglong.miracast; do
            [ -f $D/sin-compartir ] && pm enable $a
        done
        am force-stop $P
    fi >/dev/null 2>&1
    rm -f $D/sin-compartir
    setprop ctl.stop jkguardia
    deshacer || morir "algún archivo no volvió; no apagues el televisor y repite Restaurar"
    setprop ctl.restart vendor.ir_user
    echo "televisor como estaba"
}

case "$1" in
    revisar|ir|rescate|confirmar|instalar|restaurar) [ "$1" = revisar ] || [ "$(id -u)" = 0 ] || morir "hace falta root"; "$1" ;;
    *) morir "orden desconocida" ;;
esac
