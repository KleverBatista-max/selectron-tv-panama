#!/bin/bash
# Réplica del disco del televisor dentro de bwrap: corre el parche REAL con órdenes de Android simuladas.
# Uso: simulacro.sh CARPETA_TRABAJO GLOBALUI.apk KEY.XML_ORIGINAL IR_NORMAL IR_JK
set -u; W=$1; G=$2; K=$3; N=$4; J=$5; R=$(cd "$(dirname "$0")/.." && pwd); fallos=0
ok(){ if eval "$2"; then echo "OK    $1"; else echo "FALLA $1"; fallos=$((fallos+1)); fi; }
nuevo(){ rm -rf $W; mkdir -p $W/{cdata/project_id/1/{ir,logo,bootanimation,menu_config_xml},system/{bin,etc/{init,permissions},priv-app},vendor/app/LiteTvGlobalUI,data/{local/tmp/jk-parche,system/package_cache/1},stub}
 cp $K $W/cdata/project_id/1/ir/key.xml; echo logo-fabrica >$W/cdata/project_id/1/logo/logo.jpg; echo anim-fabrica >$W/cdata/project_id/1/bootanimation/bootanimation.zip
 printf 'a=1\nenable_function_show_back_light_bar=false\nshow_signal_fragment_delay_time=2500\nz=9\n' >$W/cdata/project_id/1/menu_config_xml/setting.properties
 cp $G $W/vendor/app/LiteTvGlobalUI/LiteTvGlobalUI.apk; touch $W/system/bin/uinput; chmod +x $W/system/bin/uinput
 T=$W/data/local/tmp/jk-parche; cp $R/sistema/* $R/arranque/{logo.jpg,bootanimation.zip} $T/; cp $N $T/ir-normal.xml; cp $J $T/ir-jk.xml; echo tv >$T/puente-tv.apk; echo barra >$T/sin-barra.apk; head -c32 /dev/urandom >$T/pareja.bin
 cat > $W/stub/android <<'X'
#!/bin/sh
n=${0##*/}; echo "$n $*" >> /data/registro
case "$n $*" in
 "getprop ro.product.model") echo S4K-50E03;; "getprop ro.boot.selinux") echo permissive;; "getprop sys.boot_completed") echo 1;;
 "id -u") echo 0;; "settings get"*) cat /data/acc 2>/dev/null || echo null;; "settings put secure enabled"*) echo "$4" >/data/acc;; "settings delete"*) rm -f /data/acc;;
 "content write"*) cat >/dev/null;; "pm path"*) [ -f /system/priv-app/PuenteTv/PuenteTv.apk ];; pidof*volpuente*) [ -f /data/viva ];; "dumpsys activity service"*) [ -f /data/sorda ] || echo "Teclas enlazada=true";; pidof*) exit 1;; esac
X
 chmod +x $W/stub/android; for c in getprop setprop id mount restorecon log pm am cmd content settings dumpsys reboot pidof; do ln -s android $W/stub/$c; done
 (cd $W && find cdata system vendor -type f -exec md5sum {} + | sort) > $W.antes; }
tv(){ bwrap --ro-bind /usr /usr --symlink usr/bin /bin --symlink usr/lib /lib --symlink usr/lib64 /lib64 --proc /proc --dev /dev --bind $W/cdata /cdata --bind $W/system /system --ro-bind $W/vendor /vendor --bind $W/data /data --ro-bind $W/stub /stub ${EXTRA:-} --setenv PATH /stub:/usr/bin --setenv JK_ESPERA_IR ${E_IR:-2} --setenv JK_UNA "${UNA:-}" --setenv JK_ESPERA 0 dash "$@"; }
p(){ tv /data/local/tmp/jk-parche/parche.sh "$@"; }
igual(){ (cd $W && find cdata system vendor -type f -exec md5sum {} + | sort) | cmp -s - $W.antes; }
ro(){ [ "$(grep '^mount.* /cdata$' $W/data/registro | tail -1)" = "mount -o remount,ro /cdata" ]; }
I=$W/cdata/project_id/1/ir/key.xml
echo "== nadie confirma el control"; nuevo; p revisar | grep -q parche=completo; ok "detecta firmware conocido" "[ $? = 0 ]"
p instalar >/dev/null 2>&1; ok "se niega a instalar sin confirmar el control" "[ $? != 0 ] && igual"
UNA= tv -c 'sh(){ dash "$@"; }; dash /data/local/tmp/jk-parche/parche.sh ir; sleep 4' >/dev/null; ok "la tabla original vuelve sola" "igual && ro"
echo "== instalación completa"; nuevo
E_IR=5 tv -c 'S=/data/local/tmp/jk-parche/parche.sh; dash $S ir && cmp -s /data/jk/ir-normal.xml /cdata/project_id/1/ir/key.xml && dash $S confirmar && dash $S instalar; r=$?; sleep 6; exit $r'; ok "instala" "[ $? = 0 ]"
ok "volumen normal hasta que la app viva" "cmp -s $N $I"; ok "arranque JK puesto" "cmp -s $R/arranque/bootanimation.zip $W/cdata/project_id/1/bootanimation/bootanimation.zip"
ok "solo cambia una línea de ajustes" "[ \$(diff $W/data/jk/original/setting.properties $W/cdata/project_id/1/menu_config_xml/setting.properties | grep -c '^>') = 1 ]"
ok "no deja ADB con root al arrancar" "! grep -rq 'adb.root' $W/system"
touch $W/data/viva; UNA=1 tv /system/bin/jkguardia.sh; ok "primer arranque: permisos, clave, accesibilidad y segundo reinicio" "grep -q '^content call' $W/data/registro && grep -q Teclas $W/data/acc && grep -q '^reboot' $W/data/registro && [ \$(cat $W/data/jk/fase) = listo ]"
ok "con la app viva entra la tabla JK" "cmp -s $J $I && ro"
rm $W/data/viva; timeout 2 bash -c "$(declare -f tv); W=$W; tv /system/bin/jkguardia.sh"; ok "si la app muere vuelve el volumen normal" "cmp -s $N $I"
touch $W/data/viva; UNA=1 tv /system/bin/jkguardia.sh; cmp -s $J $I; ok "app recuperada: vuelve la tabla JK" "[ $? = 0 ]"
touch $W/data/sorda; timeout 2 bash -c "$(declare -f tv); W=$W; tv /system/bin/jkguardia.sh"; ok "app viva pero sin captar teclas: volumen normal" "cmp -s $N $I"; rm $W/data/sorda
UNA=1 tv /system/bin/jkguardia.sh; cp $W/data/jk/original/key.xml $W.o; : >$W/data/registro
E_IR=5 tv -c 'S=/data/local/tmp/jk-parche/parche.sh; dash $S ir && dash $S confirmar && dash $S instalar; r=$?; sleep 6; exit $r' >/dev/null; r=$?; ok "reinstalar encima: para la guardia y conserva el respaldo de fábrica" "[ $r = 0 ] && grep -q 'ctl.stop jkguardia' $W/data/registro && cmp -s $W.o $W/data/jk/original/key.xml"
E_IR=1 tv -c 'dash /data/local/tmp/jk-parche/parche.sh ir; sleep 3' >/dev/null; ok "reinstalar sin confirmar: la guardia vuelve a arrancar" "grep -q 'ctl.start jkguardia' $W/data/registro"
p restaurar >/dev/null; ok "restaurar deja TODO idéntico byte a byte" "[ $? = 0 ] && igual && ro"; ok "accesibilidad limpia" "[ ! -s $W/data/acc ]"
echo "== otro Wisdom Share"; nuevo; echo otro > $W/vendor/app/LiteTvGlobalUI/LiteTvGlobalUI.apk; (cd $W && find cdata system vendor -type f -exec md5sum {} + | sort) > $W.antes
E_IR=5 tv -c 'S=/data/local/tmp/jk-parche/parche.sh; dash $S ir && dash $S confirmar && dash $S instalar; sleep 6' >/dev/null; ok "solo IR y arranque, nada en /system" "[ \$(cat $W/data/jk/fase) = basico ] && [ \$(find $W/system -type f | wc -l) = 1 ] && cmp -s $N $I"
p restaurar >/dev/null; ok "también se restaura" igual
echo "== disco lleno a mitad"; nuevo; rm $W/data/local/tmp/jk-parche/puente-tv.apk
E_IR=5 tv -c 'S=/data/local/tmp/jk-parche/parche.sh; dash $S ir && dash $S confirmar && dash $S instalar; r=$?; sleep 6; exit $r' >/dev/null 2>&1; ok "falla a mitad: avisa y devuelve lo original" "[ $? != 0 ] && igual"
echo "== no es Wisdom Share"; nuevo; rm $I; ok "no toca nada" "p revisar | grep -q incompatible"
echo; [ $fallos = 0 ] && echo "TODO BIEN" || { echo "$fallos FALLAS"; exit 1; }
