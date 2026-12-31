# Cómo instalar Layby

**Otros idiomas:** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Français](INSTALL.fr.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

> 🚘 **¿Tu coche no tiene Android Auto** (Tesla, Volvo, Polestar…)? No hay que instalar nada: abre **[getlayby.com/car](https://getlayby.com/car)** en el navegador del coche.

Esta guía te acompaña paso a paso: desde preparar el móvil hasta ver Layby en la pantalla del coche. Se tarda unos 10 minutos.

> **Solo con el coche parado.** Layby oculta los vídeos y las páginas web en cuanto el coche se mueve (el sonido sigue). No se puede desactivar: es a propósito.

---

## Qué necesitas

- Un móvil con **Android 8.0 o posterior** y **Android Auto** (con cable o inalámbrico).
- Conexión a internet para descargar el archivo (unos 25 MB).
- Una app "instaladora" que haga que Android Auto acepte Layby (ver paso 2). Las más usadas son **AA Enabler**, **UnknownAuto** y **KingInstaller**.

### ¿Por qué hace falta un instalador especial?

Android Auto solo muestra las apps que parecen instaladas desde Play Store. Layby no está en Play Store (Google no acepta por ahora apps de vídeo y web para Android Auto en móviles). Si instalas el archivo tocándolo sin más, Layby funciona en el móvil pero **no aparece en el coche**. Los instaladores de arriba la instalan de forma que Android Auto la acepte.

> **La corrección de Layby (experimental).** ¿Ya instalaste Layby tocando el archivo? Ábrela: si un aviso amarillo dice **Android Auto está ocultando Layby**, toca **Corregir ahora**. Layby se reinstala sola como Android Auto espera, conservando tus ajustes. Es una vía nueva y alternativa, no la más habitual: funciona en muchos teléfonos pero no en todos (algunos Xiaomi, Honor y realme la ignoran). Si después Layby dice que no funcionó, usa uno de los instaladores de abajo. Tus ajustes se conservan en cualquier caso.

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
| **AAAI** | gratis | recomendado: código abierto, tiene Layby en su catálogo y avisa de las actualizaciones |
| **AA Enabler** | de pago | muy usado, sencillo |
| **UnknownAuto** | gratis | funciona en la mayoría de móviles |
| **KingInstaller** | gratis | pruébalo si los otros no funcionan (su modo Shizuku funciona en más móviles) |

> **Con AAAI puedes saltarte el paso 3:** abre AAAI, busca **Layby** en la lista (filtro **AA**) y toca **Instalar**. Cuando sale una nueva versión de Layby, AAAI te avisa y la actualiza sin perder nada. Descárgalo desde su [página de versiones](https://github.com/pablosguajardo/AAAI/releases/latest).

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

## Actualizaciones automáticas con Obtainium (opcional)

[Obtainium](https://github.com/ImranR98/Obtainium) instala Layby directamente desde GitHub y lo actualiza solo. Android Auto solo muestra Layby si parece instalado por Google Play, así que Obtainium debe instalar mediante **Shizuku** con su opción para **instalar como Google Play** activada (Obtainium › Ajustes). Sin ella, Android Auto oculta Layby.

1. Instala Obtainium y [Shizuku](https://shizuku.rikka.app), y arranca Shizuku.
2. En Obtainium › Ajustes, elige Shizuku como método de instalación y activa la instalación como Google Play.
3. En el móvil, abre [este enlace](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) (o añade `https://github.com/macchinina/layby` en Obtainium) e instala.

Cuando Obtainium ha instalado Layby, Layby le deja los avisos de actualización.
## Arreglar con Shizuku (desde 4.1.0-beta6)

En los móviles Pixel, Xiaomi, Motorola, OPPO, OnePlus, Nothing, Nubia, realme y Oukitel Android suele ignorar **Corregir ahora**, así que Layby muestra primero **Arreglar con Shizuku**. Instala la app gratuita [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) e iníciala con **Depuración inalámbrica** (Shizuku muestra los pasos; las opciones de desarrollador se activan en Ajustes › Información del teléfono › toca 7 veces **Número de compilación**). Luego toca **Arreglar con Shizuku** en Layby y permite Layby en Shizuku: Layby se reinstala como espera Android Auto y tus ajustes se conservan. En Xiaomi activa también los ajustes de la sección siguiente.

## Móviles Xiaomi, Redmi y POCO

Xiaomi esconde algunos ajustes que necesitan los instaladores. Prueba primero **Corregir ahora** en Layby (funciona en la mayoría de los Xiaomi); si Layby sigue sin aparecer en el coche, usa uno de estos métodos.

**Con un instalador que usa Shizuku (UnknownAuto, KingInstaller, Obtainium)**

1. Activa las opciones de desarrollador: Ajustes › Sobre el teléfono › toca 7 veces **Versión del SO** (o **Versión de MIUI**).
2. En Ajustes › Ajustes adicionales › **Opciones de desarrollador** activa **Depuración USB**, **Depuración inalámbrica** y **Depuración USB (ajustes de seguridad)**. La última es el paso propio de Xiaomi: sin ella Shizuku no puede instalar. Xiaomi pide iniciar sesión con una **cuenta Xiaomi** y, a veces, una SIM en el móvil.
3. En MIUI antiguas, si al final de las opciones de desarrollador aparece **Activar optimización de MIUI**, desactívala.
4. Después sigue el paso 4 con el instalador, eligiendo instalar como Google Play.

**Desde un ordenador (ADB), sin app instaladora**

1. En el móvil, en **Opciones de desarrollador**, activa **Depuración USB**, **Instalar vía USB** y **Depuración USB (ajustes de seguridad)** (sin las dos últimas, Xiaomi lo rechaza con `INSTALL_FAILED_USER_RESTRICTED`).
2. En el ordenador, descarga las [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) de Google y descomprímelas, y descarga **Layby.apk** (paso 3).
3. Conecta el móvil con el cable USB y toca **Permitir** en "¿Permitir depuración USB?". En un terminal en la carpeta platform-tools, `./adb devices` debe mostrar el móvil como `device` (en Windows escribe `adb` en vez de `./adb`).
4. Instala Layby como si viniera de Google Play (usa la ruta donde guardaste el APK) y confirma en el móvil si Xiaomi lo pide:

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. Debe responder `Success`. Reinicia Android Auto (o vuelve a conectar el coche) y Layby aparece. Si el comando se rechaza, copia el APK al móvil e instálalo desde ahí:

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

Si Layby desaparece de Android Auto tras una actualización, repite el comando de instalación. Después puedes desactivar la depuración USB.

**Después:** Xiaomi cierra las apps en segundo plano de forma agresiva. En Ajustes › Aplicaciones › Layby activa **Inicio automático** y pon **Ahorro de batería** en **Sin restricciones**, para que Layby no se cierre en el coche y las grabaciones de TV programadas empiecen.

## Móviles con root: LSPosed o Vector (desde la 4.1.0-beta1)

Si tu móvil tiene root con LSPosed o Vector, puedes prescindir de la app instaladora:

1. Instala Layby como cualquier app (desde el APK).
2. En LSPosed (o Vector) › Módulos, activa **Layby** y marca **Android Auto** en su ámbito.
3. Fuerza la detención de Android Auto (Ajustes › Aplicaciones › Android Auto › Forzar detención) y conecta el coche.

Android Auto mostrará Layby sin importar cómo se instaló, y las actualizaciones se instalan como en cualquier app. Solo dentro de Android Auto, y solo para Layby, la respuesta a "quién lo instaló" pasa a ser Google Play. La *Comprobación de configuración* de Layby indica cuándo el módulo está activo.

## Actualizaciones

- Layby te avisa cuando sale una versión nueva.
- Dentro de Layby también puedes tocar **Instalar** en el aviso de actualización: instala la actualización igual que **Corregir ahora**, así Android Auto sigue mostrando Layby (en los teléfonos donde la corrección funciona).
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

**Páginas web en negro en el coche, pero los botones de Layby funcionan**
En algunos teléfonos la pantalla tras el volante le quita recursos a la página web. En Layby › **Ayuda y ajustes** pon **Pantalla tras el volante** en *Pedir al coche: no*, desactiva el fondo animado y vuelve a conectar el coche.

**El botón siguiente del volante salta dentro del vídeo en vez de pasar al siguiente**
En **Ayuda y ajustes** › **Botones siguiente/anterior en vídeos** elige *Siguiente vídeo*. Funciona en YouTube; en otros sitios sigue saltando 30 segundos.

---

## Privacidad

Layby es gratis, no tiene anuncios y no necesita cuenta. Envía estadísticas de uso **anónimas** (sin nombre, email ni dirección IP), que puedes desactivar en **Ayuda y ajustes**. Los detalles están en la [página de privacidad](PRIVACY.md) (en inglés).

¿Te gusta Layby? Puedes invitarme a un café en [Ko-fi](https://ko-fi.com/macchinina), pero seguirá siendo gratis de todos modos.
