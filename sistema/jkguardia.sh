#!/system/bin/sh
# 1) Primer arranque tras el parche: permisos, clave, accesibilidad, barra nativa y un segundo reinicio.
# 2) Siempre: si la app JK no está viva Y captando las teclas, devuelve la tabla IR con teclas de volumen normales.
D=/data/jk; P=com.john.volpuente.tv; IR=/cdata/project_id/1/ir/key.xml
ESPERA=${JK_ESPERA:-60}
nota() { log -t JK-Guardia "$1"; echo "$(date '+%F %T') $1" >> $D/guardia.log; }

poner_ir() {  # copia atómica; solo escribe si la tabla cambia
    cmp -s "$1" $IR && return 0
    mount -o remount,rw /cdata || return 1
    cp "$1" $IR.nuevo && chmod 644 $IR.nuevo && cmp -s "$1" $IR.nuevo && mv $IR.nuevo $IR && restorecon $IR 2>/dev/null
    r=$?
    sync; mount -o remount,ro /cdata
    [ $r = 0 ] && setprop ctl.restart vendor.ir_user
    return $r
}

# Viva no basta: sin el servicio de teclas enlazado, F10-F12 no harían nada.
responde() { pidof $P >/dev/null && dumpsys activity service $P/.PuenteService 2>/dev/null | grep -q 'Teclas enlazada=true'; }

primera_vez() {
    pm path $P >/dev/null || { nota "Android no registró la app: queda la tabla IR normal"; poner_ir $D/ir-normal.xml; echo error-app > $D/fase; return; }
    for x in BLUETOOTH_CONNECT BLUETOOTH_SCAN POST_NOTIFICATIONS; do pm grant $P android.permission.$x; done
    cmd appops set $P SYSTEM_ALERT_WINDOW allow
    content write --uri content://$P.provision/pareja < $D/pareja.bin
    content call --uri content://$P.provision/pareja --method activar >/dev/null
    dumpsys deviceidle whitelist +$P >/dev/null
    am force-stop $P
    am start -n $P/.StartActivity
    s=$(settings get secure enabled_accessibility_services)
    case ":$s:" in
        *":$P/.Teclas:"*|*":$P/$P.Teclas:"*) ;;
        :null:|::) settings put secure enabled_accessibility_services $P/.Teclas ;;
        *) settings put secure enabled_accessibility_services "$s:$P/.Teclas" ;;
    esac
    settings put secure accessibility_enabled 1
    cmd overlay enable --user 0 com.john.jksinbarra || nota "no se activó el paquete que oculta la barra nativa"
    echo listo > $D/fase; sync
    nota "primera vez terminada; segundo reinicio"
    sleep 5; reboot
}

[ -f $D/fase ] || exit 0
[ "$(cat $D/fase)" = pendiente ] && primera_vez
[ "$(cat $D/fase)" = listo ] || exit 0
faltas=0
while [ -f $D/fase ]; do
    if responde; then
        faltas=0; poner_ir $D/ir-jk.xml
    else
        faltas=$((faltas+1)); am start -n $P/.StartActivity >/dev/null 2>&1
        [ $faltas = 3 ] && { nota "JK caída: volumen normal"; poner_ir $D/ir-normal.xml; }
    fi
    if [ -f $D/sin-compartir ]; then
        for a in com.cvte.dssshare.dlna com.screenshare.platform com.maxhub.screenshare.server.tv com.huanglong.miracast; do
            pidof $a >/dev/null && { pm disable-user --user 0 $a; am force-stop $a; } >/dev/null 2>&1
        done
    fi
    [ -n "$JK_UNA" ] && exit 0
    sleep $ESPERA
done
