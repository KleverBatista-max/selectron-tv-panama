# Tutorial paso a paso

No necesitas saber de computadoras. Haz los pasos **en orden** y compara tu pantalla con cada foto.

**Tiempo:** unos 30 minutos.
**Necesitas:** el televisor, **el control que vino con él** y una de estas tres cosas: un Fire TV, una memoria USB o WiFi en el televisor.

| Paso | Qué haces |
|---|---|
| [1](#paso-1--prepara-el-televisor) | Preparas el televisor |
| [2](#paso-2--pon-la-app-en-el-televisor) | Pones la app |
| [3](#paso-3--instala-el-parche) | Instalas el parche |
| [4](#paso-4--pon-tu-control-en-modo-samsung) | Pones tu control en modo Samsung |
| [5](#paso-5--volumen-sin-apuntar-opcional-solo-fire-tv) | Opcional: volumen sin apuntar, solo Fire TV |
| [6](#paso-6--cierra-la-puerta) | Cierras la puerta |

> [!CAUTION]
> No desenchufes el televisor mientras diga «Instalando» o se esté reiniciando.

---

## Paso 1 · Prepara el televisor

**1.** Toma el control que vino con el televisor y presiona estas teclas:

<img src="docs/img/teclas.png" width="620" alt="Menú, 1, 1, 4, 7">

> [!CAUTION]
> Se abre el menú de fábrica y el cursor queda sobre **SHIPPING INIT**. **No le des OK ahí**: puede borrar tu configuración. No toques nada que no diga este paso.

**2.** Presiona **abajo 6 veces**. Debe quedar marcado **DEBUG**, como en la foto. Dale **OK**.

<img src="docs/img/menu-1.png" width="420" alt="DEBUG marcado">

**3.** Presiona **abajo 2 veces**, hasta **ADB ENABLE**. Si dice OFF, presiona **derecha** para que diga **ON**.

<img src="docs/img/menu-2.png" width="420" alt="ADB ENABLE en ON">

**4.** Presiona **Atrás** hasta que se cierre el menú.

---

## Paso 2 · Pon la app en el televisor

Elige **un solo** camino:

<img src="docs/img/caminos.png" width="760" alt="Tres caminos: Fire TV, USB o navegador">

- [Camino A: tengo Fire TV](#camino-a--con-fire-tv)
- [Camino B: tengo una memoria USB](#camino-b--con-memoria-usb)
- [Camino C: el televisor tiene WiFi](#camino-c--desde-el-navegador-del-televisor)

### Camino A · Con Fire TV

**A1.** Conecta el **televisor** a la misma WiFi que tu Fire TV: **Ajustes** → **Red** → **Inalámbrico**.

<img src="docs/img/tv-red.png" width="560" alt="Ajustes de red del televisor">

> ¿La WiFi no llega al televisor? Conecta el televisor y el Fire TV al **hotspot de tu teléfono**. Solo hace falta durante la instalación.

**A2.** En el **Fire TV**, sube a la barra de arriba y entra a la **lupa**. Escribe `downloader`.

<img src="docs/img/fire-lupa.png" width="620" alt="Lupa del Fire TV">

**A3.** Abre **Downloader** y dale a **Get** o **Download** (Obtener o Descargar). Es gratis. Cuando ya está instalada se ve así, con **Open app**:

<img src="docs/img/fire-tienda.png" width="620" alt="Downloader en la tienda">

**A4.** Ahora dale permiso. Entra a **Settings** (Configuración) → **My Fire TV** (Mi Fire TV) → **About** (Acerca de). Sobre **Fire TV**, el primero de la lista, presiona **OK 7 veces**.

<img src="docs/img/fire-1.png" width="420" alt="About con Fire TV marcado">

**A5.** Presiona **Atrás**. Entra a **Developer Options** (Opciones para desarrolladores) → **Install unknown apps** (Instalar apps desconocidas) y pon **Downloader** en **ON**.

<img src="docs/img/fire-desconocidas.png" width="420" alt="Downloader en ON">

**A6.** Abre **Downloader**. Entra a la barra blanca de arriba, escribe esta dirección y dale a **Next** (Siguiente):

### `kleverbatista-max.github.io/tv`

<img src="docs/img/descargar-1.png" width="420" alt="Dirección escrita">

**A7.** Mueve el círculo rojo hasta el botón de descarga y dale **OK**.

<img src="docs/img/descargar-2.png" width="620" alt="Página de descarga">

**A8.** Cuando pregunte, dale a **Install** (Instalar) y después a **Open** (Abrir). Verás esto. Dale a **Buscar mi televisor**:

<img src="docs/img/fire-enviar.png" width="620" alt="Enviar la app al televisor">

**A9.** Elige tu televisor en la lista. Si el televisor pregunta **«¿Permitir depuración?»**, dale a **Permitir**.

La app se abre sola en el televisor. **Sigue en el [paso 3](#paso-3--instala-el-parche).**

### Camino B · Con memoria USB

**B1.** En una computadora abre **`kleverbatista-max.github.io/tv`** y descarga el archivo.

**B2.** Copia el archivo **Parche-JK-Selectron.apk** a la memoria USB. Conéctala al televisor.

**B3.** En el inicio del televisor ve a **Favorito** y abre **Multimedia**.

<img src="docs/img/tv-multimedia.png" width="620" alt="Multimedia en el inicio del televisor">

**B4.** Elige tu memoria USB a la izquierda y abre el archivo que dice **APK**.

<img src="docs/img/tv-archivo.png" width="560" alt="Archivo APK">

**B5.** El cursor empieza en **Cancelar**. Presiona **izquierda** y dale a **Instalar**.

<img src="docs/img/tv-instalar.png" width="480" alt="Instalar">

**B6.** Dale a **Abrir**. **Sigue en el [paso 3](#paso-3--instala-el-parche).**

<img src="docs/img/tv-abrir.png" width="480" alt="Abrir">

### Camino C · Desde el navegador del televisor

**C1.** Conecta el televisor a la WiFi: **Ajustes** → **Red** → **Inalámbrico**.

**C2.** Abre el navegador del televisor (**Open Browser**) y escribe **`kleverbatista-max.github.io/tv`**.

**C3.** Dale al botón de descarga y abre el archivo cuando termine. Si te pide permiso para instalar, acéptalo.

**C4.** Dale a **Instalar** y luego a **Abrir**. Si no se abre solo, búscalo en **Multimedia**, carpeta **Download**, como en el camino B.

---

## Paso 3 · Instala el parche

> <img src="docs/img/icono.png" width="56" align="left" alt="Icono"> Si cerraste la app, está en el inicio del televisor, en **Mis Aplicaciones**. Se llama **Parche JK** y tiene este icono.

<br>

**1.** Con el **control del televisor**, dale a **Instalar todo**.

<img src="docs/img/1-inicio.png" width="620" alt="Instalar todo">

Si sale una ventana que pregunta **«¿Permitir depuración?»**, marca **Permitir siempre** y dale a **Permitir**.

**2.** La app pregunta si el control responde. Con el **control original**, dale OK a **Sí, funciona**.

<img src="docs/img/2-control.png" width="620" alt="¿Responde el control?">

> **¿No responde?** No hagas nada. Cuando la cuenta llegue a cero, el televisor vuelve solo a como estaba.

**3.** Dale a **Reiniciar ahora**. El televisor se reinicia **dos veces** y tarda unos 3 minutos. Es normal.

<img src="docs/img/3-listo.png" width="620" alt="Reiniciar ahora">

**4.** Sube el volumen. Si ves esta barra fina a la derecha, **quedó listo**:

<img src="docs/img/barra.png" width="620" alt="Barra de volumen nueva">

> En otros modelos Wisdom Share la barra puede seguir siendo la de siempre. También está bien: lo importante es que el control funcione.

---

## Paso 4 · Pon tu control en modo Samsung

### Fire TV

**1.** Entra a **Settings** (Configuración) → **Equipment Control** (Control de equipos) → **Manage Equipment** (Administrar equipos) → **TV**.

<img src="docs/img/fire-samsung-1.png" width="620" alt="Manage Equipment, TV">

**2.** Entra a **Change TV** (Cambiar TV), confirma y elige **Samsung**. Al final debe decir **Current TV: Samsung**.

<img src="docs/img/fire-samsung-2.png" width="620" alt="Current TV: Samsung">

**3.** Apunta al televisor y prueba volumen, silencio y apagado.

### Roku, Apple TV u otro

Busca en sus ajustes el control del televisor y elige **Samsung**. Si ofrece varios códigos, prueba uno por uno. Todavía no lo hemos probado con estos aparatos: si te funciona, cuéntanos en [Issues](../../issues).

---

## Paso 5 · Volumen sin apuntar (opcional, solo Fire TV)

Así el volumen funciona aunque el control no apunte al televisor. Va por **Bluetooth**: la WiFi solo se usa para instalar.

**1.** En el **Fire TV** entra a **Settings** → **My Fire TV** → **Developer Options** y pon **ADB Debugging** en **ON**. Si no ves Developer Options, haz antes el paso **A4**.

<img src="docs/img/fire-2.png" width="620" alt="ADB Debugging en ON">

**2.** En el **televisor** abre **Parche JK** → **Instalar en el Fire TV** → **Buscar mi Fire TV**, y elígelo.

<img src="docs/img/fire-6.png" width="620" alt="Buscar mi Fire TV">

**3.** Con el control del televisor, **cambia a la entrada del Fire TV**. Tienes 3 minutos.

**4.** Sale esta ventana. Marca **Always allow** (Permitir siempre) y dale a **Allow** (Permitir).

<img src="docs/img/fire-7.png" width="620" alt="Allow USB debugging">

**5.** Espera un minuto. Tapa la punta del control con la mano y sube el volumen. Si sube, quedó.

---

## Paso 6 · Cierra la puerta

Cuando ya todo funcione, apaga lo que encendiste. El parche sigue funcionando igual.

- **Televisor:** **Parche JK** → **Apagar depuración**.
- **Fire TV:** **Developer Options** → **ADB Debugging** en **OFF**.

---

## Problemas comunes

| Qué pasa | Qué hacer |
|---|---|
| «La depuración está apagada» | Repite el paso 1 |
| «No encontré el televisor» | Los dos en la misma WiFi y **ADB ENABLE** en ON. Si no, usa el camino B |
| «No encontré ningún Fire TV» | Los dos en la misma WiFi y **ADB Debugging** en ON |
| «Este televisor no es Wisdom Share» | No es compatible. No se cambió nada |
| «No da permisos de administrador» | Tu software no lo permite. No se cambió nada |
| El control no hace nada | Revisa que diga **Samsung** (paso 4) y apunta de cerca |
| Tras un corte de luz no enciende | Enciéndelo una vez con el control original |
| Quiero volver atrás | **Parche JK** → **Dejar como de fábrica** → Reiniciar |

¿Sigue sin funcionar? Abre un [Issue](../../issues) con el modelo del televisor y el mensaje exacto que te salió.
