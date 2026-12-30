#!/system/bin/sh
# Teclado virtual del puente: crea un dispositivo de teclado real (uinput) que Android
# trata como un control físico, sin necesitar ningún permiso de firma. Arrancado por el
# servicio init `puenteteclado` (ver puenteteclado.rc), como root, una sola vez por arranque.
set -e
FIFO=/data/local/tmp/teclado.fifo
umask 077
rm -f "$FIFO"
mkfifo "$FIFO"
# Solo root y la app del puente pueden escribir (grupo = uid de la app); si no se puede saber, solo root.
g=$(stat -c %g /data/user_de/0/com.john.volpuente.tv 2>/dev/null || true)
if [ -n "$g" ] && chown 0:"$g" "$FIFO" 2>/dev/null; then chmod 620 "$FIFO"; else chmod 600 "$FIFO"; fi
# Mantener un escritor en el propio lector evita EOF entre órdenes y no deja hijos.
# mksh cierra los fd >2 al hacer exec: el sostenedor es un proceso hijo con la tuberia abierta lectura+escritura
# (nunca hay EOF, y lo que se escriba antes de que uinput abra queda en el buffer).
sleep 2147483647 <>"$FIFO" &
# Registrar el dispositivo AQUI (cada arranque del servicio), no a mano: queda en el buffer de la tuberia.
printf '%s\n' '{"id":1,"command":"register","name":"PuenteTeclado","vid":"0x5a5a","pid":"0x0001","bus":"usb","configuration":[{"type":"UI_SET_EVBIT","data":["EV_KEY"]},{"type":"UI_SET_KEYBIT","data":["KEY_UP","KEY_DOWN","KEY_LEFT","KEY_RIGHT","KEY_ENTER","KEY_BACK","KEY_HOME","KEY_MENU"]}]}' >"$FIFO"
exec uinput "$FIFO"
