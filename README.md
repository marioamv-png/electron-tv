# Electron TV — Reproductor de Música para Android TV / Smart TV

**Creado por Mario Muñoz — Versión 1.1.1**

Versión nativa para **Android TV / Google TV / Smart TV** de **Electron**, diseñada para manejarse al 100% con el **control remoto (D-Pad)** desde el sofá y reproducir música almacenada en el TV o en **memorias USB / discos duros externos**.

## Funciones principales para Smart TV

- **Usabilidad estilo VLC for Android TV**:
  - **Pantalla de Inicio con carruseles horizontales** (*Continuar escuchando*, *Explorar*, *Álbumes*, *Favoritas* y *Añadidas recientemente*).
  - **Buscador Global TV (`Buscar` / tecla `SEARCH` del control remoto)**: teclado alfanumérico D-Pad integrado en pantalla (sin pop-ups lentos), **búsqueda por voz** (micrófono del control remoto), historial de búsquedas recientes y resultados instantáneos agrupados por **Álbumes, Artistas, Carpetas/USB y Canciones**.
  - **Temporizador de apagado (Sleep Timer)** (`15 / 30 / 45 / 60 min`), control rápido de velocidad, acceso directo al Ecualizador, pestaña **Info del medio**, **Red / Radio Online** (abrir flujos URL estilo VLC) y protección **doble-Atrás** para no salir por accidente.
- **Interfaz 10-foot Jetpack Compose for TV**: tarjetas grandes con foco luminoso al mover el control remoto (`↑ ↓ ← →`, `OK`, `Atrás`) y respuesta global a los botones físicos multimedia del control remoto (`Play/Pause`, `Siguiente`, `Anterior`, `Stop`, `±10s`).
- **Modo Cine (En reproducción)**: fondo difuminado con la carátula del álbum, **Visualizador de espectro 4K** (Barras, Espejo, Onda, Circular), **Letras sincronizadas estilo Karaoke** (`.lrc` local o descarga automática desde **LRCLIB** con caché), valoración `★`, favoritas `♥` y cola interactiva.
- **Biblioteca completa y USB**:
  - **Álbumes** (cuadrícula grande + vista detalle multi-disco)
  - **Artistas** (omisión de prefijos `The `, `Los `, etc.)
  - **Géneros**
  - **Canciones** (lista virtualizada `LazyColumn` con buscador)
  - **Listas y Listas Inteligentes** (Favoritas, Mejor valoradas, Más escuchadas, Recientes + listas personalizadas)
  - **Carpetas / USB** (detección de almacenamiento interno y pendrives USB montados en `/storage/`)
- **Motor de audio audiófilo (Media3 ExoPlayer + MediaSessionService)**: MP3, FLAC, WAV, OGG, OPUS, M4A/AAC, WMA; velocidad `0.75x–2.0x`; **Ecualizador hardware** con 10 preajustes (incluyendo *Cinema TV*), **BassBoost** y **Virtualizer** controlables con flechas del control remoto.
- **Estudio Mp3tag TV**: edición individual o por álbum completo, Convertidor `Archivo → Tag`, **Asistente de Autonumeración**, **Acciones rápidas en lote** (Tipo Título, `_` → espacio, normalizar `feat.`, Artista → Artista del álbum, Intercambiar Artista/Título) y **MusicBrainz + Cover Art Archive** para descargar etiquetas y portadas oficiales directamente en el Smart TV.
- **8 Temas** (Dopamine, Zune, Beats, Manjaro, Nord, Dracula, Catppuccin, Windows 11 Fluent) y scrobbling para **Last.fm** (incluyendo pistas `< 30s`) y **ListenBrainz**.

## Cómo compilar el APK e instalarlo en tu Smart TV

### Opción A: Con Android Studio (más rápida)
1. Abre la carpeta `electron-tv` en **Android Studio**.
2. Espera a que sincronice Gradle y ejecuta **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. Encontrarás el instalador en `app/build/outputs/apk/debug/app-debug.apk`.

### Opción B: Desde PowerShell (sin abrir Android Studio)
1. Asegúrate de tener **JDK 17** y **Android SDK (API 35)** instalados (por ejemplo con `winget install EclipseAdoptium.Temurin.17.JDK` y `android sdk install platforms/android-35 build-tools/35.0.0 platform-tools`).
2. Ejecuta:
   ```powershell
   .\compilar-apk.ps1
   ```
3. Para instalar directamente en tu Smart TV por Wi-Fi (activando *Depuración USB / Red* en Opciones de desarrollador del TV):
   ```powershell
   .\compilar-apk.ps1 -TvIp 192.168.1.50
   ```

### Instalación en el Smart TV vía USB
1. Copia `app-debug.apk` en una memoria USB.
2. Conecta el USB al Smart TV y ábrelo con un explorador de archivos (como *File Manager+* o *Send Files to TV*).
3. Instala el APK; aparecerá directamente en el launcher de Android TV con su banner **Electron**.
