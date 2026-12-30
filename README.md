<div align="center">

# Wisdom Share

**Para televisores Selectron, y probablemente cualquier otro con Wisdom Share.**

Un solo control para todo.

### [⬇️ Descargar](https://kleverbatista-max.github.io/tv) · [📖 Tutorial paso a paso](TUTORIAL.md)

</div>

> [!WARNING]
> **Versión beta.** Este parche cambia archivos del sistema del televisor. Guarda lo original y se puede deshacer, pero **la instalación completa solo se ha probado en simulación**, todavía no de principio a fin en un televisor. Úsalo bajo tu propio riesgo. No es un producto oficial de Selectron, Wisdom Share, CVTE, Samsung ni Amazon.

## Qué hace

| | Antes | Con el parche |
|---|---|---|
| **Control del Fire TV** | No sube el volumen ni apaga el televisor | Volumen, silencio, encendido y entradas |
| **Volumen** | Barra redonda en medio de la pantalla | Barra fina a un lado |
| **Silencio** | — | Silencia también lo que entra por HDMI |
| **Consola en HDMI 3** | La apagas y el televisor se queda encendido | El televisor se apaga solo |
| **Fire TV en HDMI 1** | Se duerme y queda «Sin señal» | El televisor se apaga solo |

El truco: el televisor aprende los códigos infrarrojos de un **Samsung**. Cualquier aparato cuyo control se pueda poner en «TV Samsung» debería servir. Probado con Fire TV; con Roku y Apple TV todavía no.

<img src="docs/img/barra.png" width="640" alt="La barra de volumen">

## ¿Sirve para el mío?

| Televisor | Qué se instala |
|---|---|
| Selectron **S4K-50E03** | Todo |
| Otro Wisdom Share con el mismo sistema Android | Probablemente todo |
| Wisdom Share con un sistema distinto | Solo lo básico: la app lo detecta sola |
| Cualquier otro | No funciona. La app lo detecta y no toca nada |

## Una sola app

**Parche-JK-Selectron.apk** va en el televisor y lo hace todo. Puedes ponerla con una memoria USB, o abrirla en tu Fire TV y ella misma se manda al televisor por WiFi. Si tienes Fire TV, desde ahí mismo instala por WiFi la parte del Fire TV, que es opcional: manda el volumen por Bluetooth, sin tener que apuntar. La WiFi solo se usa para instalar; después funciona sin ella.

## Si algo sale mal

- **El control se prueba antes de seguir.** Si en 90 segundos nadie confirma que responde, el televisor vuelve solo a su tabla original.
- **Tu respaldo sale de tu propio televisor.** «Dejar como de fábrica» lo devuelve todo.
- **Nunca te quedas sin volumen.** Si la app JK se cae, el control original vuelve a funcionar como antes.
- **No deja puertas abiertas.** Al terminar, la app te ofrece apagar la depuración.

## Cómo llegamos aquí

1. **La tabla.** Los códigos del control viven en un archivo, `key.xml`, con espacio libre para un segundo control. Ahí entraron los de Samsung.
2. **El mute que no silenciaba.** El televisor usa el silencio *maestro* de Android, no el de la música. Por eso el HDMI seguía sonando.
3. **Medio segundo tarde.** Android esperaba 500 ms para aplicar el volumen. Ahora la orden va directo al chip.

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
