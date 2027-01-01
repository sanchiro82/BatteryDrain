# BatteryDrain

BatteryDrain muestra **qué te está gastando la batería de verdad** y ayuda a arreglarlo. Lee los
mismos datos que usa el sistema (`dumpsys batterystats`, `dumpsys cpuinfo`), los convierte en un diagnóstico
legible y propone arreglos concretos. Todo arreglo se puede deshacer.

Es un fork de [BatteryWatch](https://github.com/FoxSoftware-code/BatteryWatch), de **Piotr Foks**, usado bajo
licencia MIT. El autor original conserva sus créditos; los cambios que se listan abajo son míos.

> **Sin permiso de internet.** Todas las medidas y el historial se quedan en el teléfono. Sin anuncios, sin
> rastreadores, sin que nada salga del dispositivo.

La interfaz está en **inglés** y **español** y sigue el idioma del sistema. En Android 13 o posterior también
se puede elegir por aplicación: Ajustes → Aplicaciones → BatteryDrain → Idioma, o dentro de la app, en Acciones.

## Qué añade este fork

- **Historial de batería sin límite.** El original podaba las muestras a 30 días; este las conserva. Las
  muestras de carga (una cada 10 s) sí se podan al año, para que la base no crezca sin freno.
- **Exportación a CSV**: muestras del historial, un resumen diario (horas de pantalla, ritmo con pantalla
  apagada, batería bajada, cargas, temperatura máxima, reposo profundo, horas con datos y las tres apps que más
  gastaron con la pantalla apagada), sesiones de carga, las muestras de una sesión concreta y la tabla de apps
  de Diagnóstico. Los botones: **Exportar CSV** y **Exportar resumen diario** en Historial, **Exportar sesiones
  (CSV)** y **Exportar esta sesión (CSV)** en Carga, **Exportar tabla de apps (CSV)** en Diagnóstico. Esa
  pantalla tiene además **Exportar registro del sistema (TXT)**, que guarda el informe de batería del propio
  móvil en texto plano. El nombre del fichero lleva el rango elegido (`batterydrain-history-7d-2026-12-21.csv`),
  y el separador y los decimales siguen el idioma de la interfaz: ";" y coma en español, para que Excel en
  español lo abra bien, "," y punto en inglés. Las muestras del historial y las de carga llevan la marca de
  tiempo en milisegundos (`timestamp_ms`), para cruzarlas con otros programas.
- **Informe del ciclo**: al desenchufar mide lo que gastó la batería desde el enchufe anterior y lo compara con
  tu media de los últimos cinco ciclos. Si desenchufas de noche espera a las 08:00; con el interruptor de
  Historial apagado no avisa y el muestreo sigue igual.
- **Temas de color**: colores del sistema (Material You), verde, ámbar o violeta, cada uno en claro y oscuro.
- **Traducción completa al español**, incluidas las conclusiones del diagnóstico y las cabeceras del CSV.
- El tiempo de pantalla se reparte ahora de forma proporcional en cada intervalo, en vez de exigir que el
  intervalo entero esté encendido o apagado, y el estado inicial sale de la muestra anterior.

## Requisitos

- Android 12 (API 31) o posterior.
- Algunas funciones leen datos del sistema que necesitan permisos concedidos una vez por ADB, o a través de
  [Shizuku](https://shizuku.rikka.app/) si prefieres no usar un ordenador. La app muestra los comandos exactos
  y puede concederlos ella misma con Shizuku.

## Compilar

- Kotlin 2.4.0, Android Gradle Plugin 9.2.1, Gradle 9.4.1 (lo descarga el wrapper).
- JDK 21 y Android SDK build-tools 36.0.0. `compileSdk` y `targetSdk` 36, `minSdk` 31.

```
./gradlew testDebugUnitTest assembleDebug
```

El APK de release necesita un `keystore.properties` en la raíz del proyecto (fuera del repositorio) con
`storeFile`, `storePassword`, `keyAlias` y `keyPassword`. En máquinas con poca memoria el lint del release se
queda sin RAM; saltarlo funciona:

```
./gradlew assembleRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease -x lintVitalRelease
```

## Capturas

| En vivo | Diagnóstico | Carga |
|---|---|---|
| ![En vivo](docs/screenshots/live.jpg) | ![Diagnóstico](docs/screenshots/diagnosis.jpg) | ![Carga](docs/screenshots/charging.jpg) |

| Historial | Acciones |
|---|---|
| ![Historial](docs/screenshots/history.jpg) | ![Acciones](docs/screenshots/actions.jpg) |

Tema claro, interfaz en inglés. La pestaña Carga no cabe en una pantalla: en la tabla va el resumen de la
sesión, y la [pantalla completa](docs/screenshots/charging-full.jpg) tiene las gráficas de nivel, corriente,
temperatura y voltaje y el historial de cargas.

## Licencia y créditos

MIT. Ver [LICENSE](LICENSE), que conserva el aviso de copyright de Piotr Foks y añade el mío para los cambios.

Proyecto original: https://github.com/FoxSoftware-code/BatteryWatch

Terceros: AndroidX y Jetpack Compose (Apache 2.0), Shizuku API de RikkaW (MIT).
