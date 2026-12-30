# Tutorial paso a paso

No necesitas saber de computadoras. Lee cada paso completo **antes** de hacerlo.

**Necesitas:** el televisor, **el control que vino con él** y una memoria USB. Calcula media hora.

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

### 2. Instala la app

1. En una computadora o teléfono, descarga **Parche-JK-Selectron.apk** desde [Descargas](../../releases).
2. Cópiala a la memoria USB y conéctala al televisor.
3. Ábrela desde el explorador de archivos del televisor.
4. Si dice que no se permiten apps desconocidas, entra a **Ajustes**, permítelo y vuelve a abrirla.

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

**Fire TV:** Configuración → Control de equipos → Administrar equipos → TV → Cambiar TV → **Samsung**.

Apunta al televisor y prueba volumen, silencio y apagado.

**Otro aparato (Roku, Apple TV…):** busca en sus ajustes el control del televisor y elige **Samsung**. Si ofrece varios códigos, prueba uno por uno.

## Parte 3 · Volumen sin apuntar (opcional, solo Fire TV)

1. En el **televisor** abre **Parche JK** → **Código para el Fire TV**. Anota el código y la dirección.

   <img src="docs/img/4-codigo.png" width="640" alt="Código">

2. En el **Fire TV** ve a Configuración → Mi Fire TV → Acerca de, y presiona 7 veces el nombre del equipo. Regresa, entra a **Opciones para desarrolladores** y enciende **Depuración ADB**.
3. Instala ahí **Parche-JK-FireTV.apk**.
4. Ábrela, escribe el código y la dirección, y dale a **Instalar**.

   <img src="docs/img/5-fire.png" width="640" alt="App del Fire TV (captura real)">

5. Tapa la punta del control con la mano y sube el volumen. Si sube, quedó.

## Parte 4 · Cierra la puerta

Cuando todo funcione, abre **Parche JK** → **Apagar depuración**. El parche sigue funcionando igual.

## Problemas comunes

| Qué pasa | Qué hacer |
|---|---|
| «La depuración está apagada» | Repite el paso 1 |
| «Este televisor no es Wisdom Share» | No es compatible. No se cambió nada |
| «No da permisos de administrador» | Tu software no lo permite. No se cambió nada |
| El control del Fire TV no hace nada | Revisa que diga **Samsung** (parte 2) y apunta de cerca |
| Después de un corte de luz no enciende con el Fire TV | Enciéndelo una vez con el control original |
| Quiero volver atrás | **Parche JK** → **Dejar como de fábrica** → Reiniciar |

¿Sigue sin funcionar? Abre un [Issue](../../issues) con el modelo del televisor y el mensaje exacto que te salió.
