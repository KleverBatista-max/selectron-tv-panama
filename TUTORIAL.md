# Tutorial paso a paso

No necesitas saber de computadoras. Lee cada paso completo **antes** de hacerlo.

**Necesitas:** el televisor, **el control que vino con él** y WiFi **o** una memoria USB. Calcula media hora.

> [!CAUTION]
> No desenchufes el televisor mientras diga «Instalando» o esté reiniciando.

## Parte 1 · El televisor

### 1. Activa la depuración

> [!CAUTION]
> Este es el menú de fábrica. Al abrirse, el cursor queda sobre **SHIPPING INIT**. **No le des OK ahí**: puede borrar tu configuración. Tampoco toques nada que no diga este paso.

1. Con el control original presiona **Menú** y luego **1 1 4 7**. Se abre «Factory Menu».
2. Presiona **abajo 6 veces**, hasta **DEBUG**. Fíjate que quede marcado como en la foto y dale **OK**.

   <img src="docs/img/menu-1.png" width="420" alt="Factory Menu con DEBUG marcado">

3. Presiona **abajo 2 veces**, hasta **ADB ENABLE**. Si dice OFF, presiona **derecha** para que diga **ON**.

   <img src="docs/img/menu-2.png" width="420" alt="ADB ENABLE en ON">

4. Sal con **Atrás** hasta que se cierre el menú.

### 2. Instala la app en el televisor

1. En el **televisor** abre **Play Store**, busca **Downloader** (es gratis, icono naranja) e instálala.
2. Ábrela y acepta los permisos. En la barra de arriba escribe esta dirección y dale a **Next** (Siguiente):

   **`kleverbatista-max.github.io/tv`**

   <img src="docs/img/descargar-1.png" width="420" alt="Dirección escrita en Downloader">

3. Lleva el círculo rojo hasta **Descargar para el televisor** y dale **OK**.

   <img src="docs/img/descargar-2.png" width="560" alt="Página de descarga">

4. Cuando termine, dale a **Install** (Instalar) y luego a **Open** (Abrir).
5. Si dice que no se permiten apps desconocidas, entra a **Ajustes** desde ese mismo aviso, activa **Downloader** y repite el paso 3.

**¿Sin WiFi o sin Downloader? Usa una memoria USB:**

1. En una computadora abre `kleverbatista-max.github.io/tv` y descarga el archivo.
2. Cópialo a la memoria USB y conéctala al televisor.
3. Ábrelo desde **Multimedia** o el explorador de archivos del televisor y dale a **Instalar**.

El parche del televisor no necesita internet: la app ya trae todo adentro.

### 3. Dale a «Instalar todo»

<img src="docs/img/1-inicio.png" width="640" alt="Pantalla de inicio">

Puede salir una ventana que pregunta **«¿Permitir depuración?»**. Si sale, marca **Permitir siempre** y dale a **Permitir**.

### 4. Confirma que el control responde

<img src="docs/img/2-control.png" width="640" alt="Prueba del control">

Con el **control original**, dale OK a **Sí, funciona**.

**¿No responde?** No hagas nada. Espera a que la cuenta termine: el televisor vuelve solo a como estaba.

### 5. Reinicia

<img src="docs/img/3-listo.png" width="640" alt="Listo">

Dale a **Reiniciar ahora**. El televisor se reinicia **dos veces** y tarda unos 3 minutos. Es normal.

Cuando termine, sube el volumen: si ves la barra fina a la derecha, quedó listo.

## Parte 2 · Pon tu aparato en modo Samsung

**Fire TV.** Los nombres salen en inglés o en español, según tu idioma:

1. Entra a **Settings** (Configuración) → **Equipment Control** (Control de equipos) → **Manage Equipment** (Administrar equipos) → **TV**.

   <img src="docs/img/fire-samsung-1.png" width="560" alt="Manage Equipment con TV marcado">

2. Entra a **Change TV** (Cambiar TV), confirma y elige **Samsung**. Al terminar debe decir **Current TV: Samsung**, como en la foto.

   <img src="docs/img/fire-samsung-2.png" width="560" alt="Change TV con Samsung">

3. Apunta al televisor y prueba volumen, silencio y apagado.

**Otro aparato (Roku, Apple TV…):** busca en sus ajustes el control del televisor y elige **Samsung**. Si ofrece varios códigos, prueba uno por uno.

## Parte 3 · Volumen sin apuntar (opcional, solo Fire TV)

El propio televisor lo instala en tu Fire TV.

> [!NOTE]
> **La WiFi solo se usa para instalar.** Después el volumen va por **Bluetooth**, aunque no haya internet ni WiFi.
> Durante la instalación los dos deben estar en la misma red. Si la WiFi no llega bien al televisor, conecta los dos al **hotspot de tu teléfono** unos minutos.

### 1. Prepara el Fire TV

1. Entra a **Settings** (Configuración) → **My Fire TV** (Mi Fire TV) → **About** (Acerca de).
2. Sobre **Fire TV**, el primero de la lista, presiona **OK 7 veces**. Dirá que ya eres desarrollador.

   <img src="docs/img/fire-1.png" width="420" alt="About con Fire TV marcado">

3. Regresa con **Atrás**, entra a **Developer Options** (Opciones para desarrolladores) y pon **ADB Debugging** en **ON**.

   <img src="docs/img/fire-2.png" width="560" alt="ADB Debugging en ON">

### 2. Instálalo desde el televisor

1. En el **televisor** abre **Parche JK** → **Instalar en el Fire TV** → **Buscar mi Fire TV**.

   <img src="docs/img/fire-6.png" width="560" alt="Instalar en el Fire TV">

2. Elige tu Fire TV de la lista. Si salen varios, su dirección está en **About** → **Network** (Red).
3. Con el control del televisor, **cambia a la entrada del Fire TV**. Tienes 3 minutos.
4. Ahí sale esta ventana. Marca **Always allow** (Permitir siempre) y dale a **Allow** (Permitir).

   <img src="docs/img/fire-7.png" width="560" alt="Ventana Allow USB debugging">

5. Espera un minuto. Tapa la punta del control con la mano y sube el volumen. Si sube, quedó.
6. En el Fire TV vuelve a poner **ADB Debugging** en **OFF**.

## Parte 4 · Cierra la puerta

Cuando todo funcione, abre **Parche JK** → **Apagar depuración**. El parche sigue funcionando igual.

## Problemas comunes

| Qué pasa | Qué hacer |
|---|---|
| «La depuración está apagada» | Repite el paso 1 |
| «Este televisor no es Wisdom Share» | No es compatible. No se cambió nada |
| «No encontré ningún Fire TV» | Revisa que los dos estén en la misma WiFi y que **ADB Debugging** diga ON |
| «No da permisos de administrador» | Tu software no lo permite. No se cambió nada |
| El control del Fire TV no hace nada | Revisa que diga **Samsung** (parte 2) y apunta de cerca |
| Después de un corte de luz no enciende con el Fire TV | Enciéndelo una vez con el control original |
| Quiero volver atrás | **Parche JK** → **Dejar como de fábrica** → Reiniciar |

¿Sigue sin funcionar? Abre un [Issue](../../issues) con el modelo del televisor y el mensaje exacto que te salió.
