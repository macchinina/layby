# Cómo instalar Layby

**Otros idiomas:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

Esta guía te acompaña paso a paso: desde preparar el móvil hasta ver Layby en la pantalla del coche. Se tarda unos 10 minutos.

> **Solo con el coche parado.** Layby oculta los vídeos y las páginas web en cuanto el coche se mueve (el sonido sigue). No se puede desactivar: es a propósito.

---

## Qué necesitas

- Un móvil con **Android 8.0 o posterior** y **Android Auto** (con cable o inalámbrico).
- Conexión a internet para descargar el archivo (unos 25 MB).
- Una app "instaladora" que haga que Android Auto acepte Layby (ver paso 2). Las más usadas son **AA Enabler**, **UnknownAuto** y **KingInstaller**.

### ¿Por qué hace falta un instalador especial?

Android Auto solo muestra las apps que parecen instaladas desde Play Store. Layby no está en Play Store (Google no acepta por ahora apps de vídeo y web para Android Auto en móviles). Si instalas el archivo tocándolo sin más, Layby funciona en el móvil pero **no aparece en el coche**. Los instaladores de arriba la instalan de forma que Android Auto la acepte.

---

## Paso 1 · Permite que el móvil instale apps descargadas

Por seguridad, Android bloquea las apps que no vienen de Play Store. Solo tienes que dar permiso a la app con la que abres el archivo (normalmente el instalador del paso 2, o Chrome, o Archivos).

**En casi todos los móviles:**
1. Abre **Ajustes**.
2. Ve a **Aplicaciones** › **Acceso especial de aplicaciones** (en algunos móviles está en el menú **⋮** de arriba a la derecha).
3. Toca **Instalar aplicaciones desconocidas**.
4. Elige la app con la que vas a instalar (por ejemplo *UnknownAuto*, *Chrome* o *Archivos*) y activa **Permitir de esta fuente**.

**En Samsung:** Ajustes › **Aplicaciones** › **⋮** › **Acceso especial** › **Instalar aplicaciones desconocidas**.

> No te preocupes si no lo encuentras enseguida: al intentar instalar, Android muestra un aviso con un botón **Ajustes** que te lleva al sitio correcto.

---

## Paso 2 · Instala la app instaladora

Elige **una**:

| Instalador | Precio | Notas |
|---|---|---|
| **AA Enabler** | de pago | muy usado, sencillo |
| **UnknownAuto** | gratis | funciona en la mayoría de móviles |
| **KingInstaller** | gratis | pruébalo si los otros no funcionan (su modo Shizuku funciona en más móviles) |

Búscalo en Play Store o en la web de su desarrollador e instálalo como cualquier otra app.

---

## Paso 3 · Descarga Layby

En el móvil, abre este enlace: **[Descargar la última versión de Layby](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

O ve a la página [Releases](https://github.com/macchinina/layby/releases/latest) y toca **Layby.apk**.

- Espera a que la descarga **termine** (unos 25 MB) antes de abrirla.
- Si Chrome avisa de que el archivo "puede ser dañino", toca **Descargar de todos modos**: es el aviso estándar para cualquier archivo APK.

---

## Paso 4 · Instala Layby con el instalador

1. Abre el instalador que elegiste (AA Enabler, UnknownAuto o KingInstaller).
2. Elige **Layby.apk** en la carpeta **Descargas**.
3. Confirma la instalación.

Si **Google Play Protect** dice "App no segura" o "App desconocida", toca **Más detalles** › **Instalar de todos modos**. Pasa con todas las apps que no vienen de Play Store. Layby es de código abierto: todo su código está aquí en GitHub.

---

## Paso 5 · Activa "Fuentes desconocidas" en Android Auto

1. Abre los ajustes de **Android Auto**:
   - en muchos móviles: Ajustes › **Dispositivos conectados** › **Preferencias de conexión** › **Android Auto**;
   - en Samsung: Ajustes › **Dispositivos conectados** › **Android Auto**;
   - o busca "Android Auto" en Ajustes.
2. Baja hasta el final y toca **Versión** **10 veces** seguidas. Toca **Aceptar** cuando pregunte si quieres activar los ajustes para desarrolladores.
3. Toca **⋮** arriba a la derecha › **Ajustes para desarrolladores**.
4. Activa **Fuentes desconocidas**.

---

## Paso 6 · Haz que Layby aparezca en el coche

1. En los mismos ajustes de Android Auto, toca **Personalizar menú de aplicaciones**.
2. Marca **Layby** y, si quieres, súbela arriba.
3. Conecta el móvil al coche (o vuelve a conectarlo si ya lo estaba).

---

## Paso 7 · Primera configuración en el móvil

Abre **Layby en el móvil**. Está en español si el móvil está en español; puedes cambiar el idioma en **Ayuda y ajustes** › **Idioma**. Desde Layby 3.2.1 los ajustes técnicos (VPN, sincronía de sonido, bloqueo de anuncios, Controles sencillos), la comprobación de configuración y las preguntas y respuestas están en **Ayuda y ajustes** › **Ajustes avanzados y ayuda**; en versiones anteriores, directamente en **Ayuda y ajustes**.

1. **Servicios de streaming:** la primera vez, Layby muestra los servicios de tu país. Toca **Añadir** junto a los que uses (más adelante: **Editar servicios de streaming**).
2. **Inicia sesión una sola vez** en cada servicio desde el móvil: el coche usa las mismas sesiones.
3. Opcional:
   - **Música en el coche:** en **Ayuda y ajustes** activa **Música en el coche** y concede el "acceso a notificaciones".
   - **Vídeos del móvil en el coche:** toca **Permitir** para ver en el coche los vídeos guardados en el móvil.
   - **Mis equipos:** elige equipos o competiciones (fútbol, F1, NBA…) para ver sus próximos partidos en el coche.
   - **Sonido e imagen sincronizados:** si en el coche el sonido llega antes que la imagen, pon un pequeño retraso en **Ayuda y ajustes** › **Ajustes avanzados y ayuda**.

¡Listo! En el coche, parado, abre **Layby** desde el menú de apps de Android Auto.

---

## Actualizaciones

- Layby te avisa cuando sale una versión nueva.
- Instala la actualización **con el mismo instalador** (AA Enabler, UnknownAuto o KingInstaller), encima de la versión que ya tienes.
- **No desinstales antes**, o perderás las sesiones y los ajustes. Todas las versiones están firmadas con la misma clave, así que se instalan una encima de otra.
- No uses apps como Obtainium para actualizar: Android Auto ocultaría Layby.
- Abre el archivo descargado **con el instalador**. No lo toques desde la notificación, Chrome o Archivos: Android Auto ocultaría Layby. Si pasa, Layby te lo dice en el móvil (**Android Auto está ocultando Layby**, desde 3.1.4).
- ¿Quieres probar las novedades antes? Activa **Ayuda y ajustes** › **Versiones beta**.

---

## Problemas frecuentes

**Layby no aparece en Android Auto**
- Comprueba que está marcada en *Personalizar menú de aplicaciones* (paso 6).
- En Layby › **Ayuda y ajustes** › **Ajustes avanzados y ayuda**, mira la **Comprobación de configuración**: si pone **Android Auto podría ocultar Layby**, no se instaló de la forma correcta.
- Primero, vuelve a instalar el mismo archivo de Layby **con el instalador, encima de la versión que tienes**: no hace falta desinstalar, no se pierde nada. Casi siempre basta con esto.
- Solo si sigue sin aparecer: desinstala Layby, ve a Ajustes › Aplicaciones › Android Auto › Almacenamiento y toca **Borrar caché**, y vuelve a instalarla con el instalador (paso 4). Si sigue sin aparecer, prueba **KingInstaller**.

**"Error al analizar el paquete" / "Android no puede analizar este APK"**
El archivo está incompleto. Descárgalo de nuevo, espera a que termine (unos 25 MB) y ábrelo desde la carpeta Descargas.

**Hay sonido pero la pantalla está negra**
Abre Layby una vez en el móvil y vuelve a conectar el coche.

**La imagen desaparece cuando arranco**
Es a propósito: la imagen solo se ve con el coche parado. El sonido y los botones del volante siguen funcionando.

**Un servicio no se reproduce o va en baja calidad**
Algunos servicios limitan la reproducción dentro de las apps. No depende de Layby.

**Mi coche no tiene pantalla táctil (solo mando giratorio o touchpad)**
Activa **Ayuda y ajustes** › **Ajustes avanzados y ayuda** › **Controles sencillos** en Layby en el móvil (Layby 3.1 o posterior) y vuelve a abrir Layby en el coche. Un recuadro azul se mueve por los botones de Layby y dentro de las webs: **▲ ▼** lo mueven una fila, **◀ ▶** hacia los lados, **✓** abre lo resaltado y el botón de lista muestra las listas de Android Auto (TV en directo, Vídeos del móvil). Para moverlo solo girando el mando, elige primero el botón mover (cuatro flechas) y púlsalo. Los juegos y el Modo nave espacial siguen necesitando pantalla táctil.

**Layby se ha cerrado sola**
Ábrela en el móvil: muestra el error con el botón **Copiar el error**. Pégalo en una [incidencia de GitHub](https://github.com/macchinina/layby/issues), o usa **Ayuda y ajustes** › **Informar de un problema**, que rellena por ti los datos del móvil.

---

## Privacidad

Layby es gratis, no tiene anuncios y no necesita cuenta. Envía estadísticas de uso **anónimas** (sin nombre, email ni dirección IP), que puedes desactivar en **Ayuda y ajustes**. Los detalles están en la [página de privacidad](PRIVACY.md) (en inglés).

¿Te gusta Layby? Puedes invitarme a un café en [Ko-fi](https://ko-fi.com/macchinina), pero seguirá siendo gratis de todos modos.
