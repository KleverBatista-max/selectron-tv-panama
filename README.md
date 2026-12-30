<div align="center">

# Selectron TV Panamá · Parche JK

**Para televisores Selectron con software Wisdom Share.**
Un solo control para todo, arranque nuevo y el volumen como debió venir.

<img src="docs/img/arranque.gif" width="480" alt="Arranque JK">

### [⬇️ Descargar](../../releases) · [📖 Tutorial paso a paso](TUTORIAL.md)

</div>

> [!WARNING]
> **Versión beta.** Este parche cambia archivos del sistema del televisor. Guarda lo original y se puede deshacer, pero úsalo bajo tu propio riesgo. No es un producto oficial de Selectron, Wisdom Share, CVTE, Samsung ni Amazon.

## Qué hace

| | Antes | Con el parche |
|---|---|---|
| **Control del Fire TV** | No sube el volumen ni apaga el televisor | Volumen, silencio, encendido y entradas |
| **Arranque** | Logo del fabricante | Animación JK |
| **Volumen** | Barra redonda en medio de la pantalla | Barra fina a un lado |
| **Silencio** | — | Silencia también lo que entra por HDMI |
| **Consola en HDMI 3** | La apagas y el televisor se queda encendido | El televisor se apaga solo |
| **Fire TV en HDMI 1** | Se duerme y queda «Sin señal» | El televisor se apaga solo |

El truco: el televisor aprende los códigos infrarrojos de un **Samsung**. Cualquier aparato cuyo control se pueda poner en «TV Samsung» debería servir. Probado con Fire TV; con Roku y Apple TV todavía no.

<img src="docs/img/evolucion.png" alt="Evolución del indicador de volumen">

## ¿Sirve para el mío?

| Televisor | Qué se instala |
|---|---|
| Selectron **S4K-50E03** con el mismo software | Todo |
| Otro televisor Wisdom Share | Solo los controles Samsung y el arranque |
| Cualquier otro | Nada: la app lo detecta y no toca nada |

## Las dos apps

- **Parche-JK-Selectron.apk** va en el televisor. Es la importante y funciona sola.
- **Parche-JK-FireTV.apk** va en el Fire TV y es opcional. Manda el volumen por Bluetooth, así funciona **aunque el control esté debajo de la sábana**.

## Si algo sale mal

- **El control se prueba antes de seguir.** Si en 90 segundos nadie confirma que responde, el televisor vuelve solo a su tabla original.
- **Tu respaldo sale de tu propio televisor.** «Dejar como de fábrica» lo devuelve todo.
- **Nunca te quedas sin volumen.** Si la app JK se cae, el control original vuelve a funcionar como antes.
- **No deja puertas abiertas.** Al terminar, la app te ofrece apagar la depuración.

## Cómo llegamos aquí

1. **La pista falsa.** Decían que era un Tizen de la familia Samsung. No: es Android con una placa CVTE.
2. **La tabla.** Los códigos del control viven en un archivo, `key.xml`, con espacio libre para un segundo control. Ahí entraron los de Samsung.
3. **El mute que no silenciaba.** El televisor usa el silencio *maestro* de Android, no el de la música. Por eso el HDMI seguía sonando.
4. **Medio segundo tarde.** Android esperaba 500 ms para aplicar el volumen. Ahora la orden va directo al chip.
5. **Debajo de la sábana.** Fire OS descarta las teclas de volumen, pero antes las anota en su registro. La app las lee de ahí y las manda por Bluetooth.
6. **Quién despierta a quién.** Encender el televisor despertaba la consola equivocada. Ahora decide la entrada según quién lo encendió.

<details>
<summary><b>Detalles técnicos</b></summary>

- `instalador/`: app del televisor. Habla con el ADB del propio aparato (`127.0.0.1:5555`), sin computadora.
- `sistema/parche.sh`: revisa, respalda, instala y restaura. Cada archivo se copia al lado, se compara y se cambia de golpe.
- `sistema/jkguardia.sh`: termina la instalación tras el reinicio y vigila que la app siga viva.
- `apps/`: código de las apps del televisor y del Fire TV.
- `ir/samsung.xml`: los códigos (TC9012, dirección `0x0707`).
- `pruebas/simulacro.sh`: corre el parche real sobre una réplica del disco del televisor.

Compilar: `ANDROID_HOME=… JAVA_HOME=… ./build.sh`

</details>

## Licencia

[MIT](LICENSE). Hecho en Panamá 🇵🇦
