# OMEGA v1.0.25

El arranque dentro de la partida busca el joystick por sus anillos incluso con cero iconos reconocidos. La salud visible permite identificar una escena en tierra y seguir buscando controles. El procesamiento de capturas excluye el panel de OMEGA.

# OMEGA v1.0.24

Aprendizaje en el teléfono. Los gestos usan recuentos descontados por acción y por contexto; las lecturas inciertas no entrenan la política. Una aproximación o alineación comprobada puede enseñar un descriptor binario local del joystick. La elección de destino incorpora el historial de coincidencias con el nombre observado en el minimapa al aterrizar. El diagnóstico registra las muestras y sus contextos.

# OMEGA v1.0.23

INICIAR IA y el panel flotante usan reconocimiento automático de lobby, vuelo y controles en tierra. Un joystick estable o dos controles estables permiten iniciar la navegación sin leer una etiqueta de entrenamiento.

# OMEGA v1.0.22

Selecciona Partida automática desde Iniciar IA para una sola partida en el modo Battle Royale seleccionado. La secuencia depende de textos, localidades y controles reconocibles en capturas reales. Elige una localidad cercana al indicador de avión cuando es legible o al centro del mapa. Envía el toque de destino, cierra el mapa y busca Saltar. Durante el descenso solo corrige la dirección cuando coinciden referencia visible, control aéreo y joystick estable. El campo de entrenamiento conserva su modo independiente.

# OMEGA v1.0.21

El adaptador puede centrar una referencia y verificar la alineación con dos observaciones nuevas. La elección de referencia combina confianza, posición y área. Una pérdida visual suspende el seguimiento hasta observar dos veces la referencia. Tras abandonar un objetivo por atasco, puede reconsiderarlo al cabo de doce segundos. El resumen registra alineaciones por sesión. Estas funciones requieren validación en el dispositivo.

# OMEGA v1.0.20

La revisión incorpora cinco fases experimentales al adaptador de entrenamiento de Free Fire.

1. **Percepción y verificación.** Combina muestras de escena y crecimiento de una referencia seguida por el detector. Un desplazamiento horizontal de la imagen se registra como posible giro. La entrega de un toque y el efecto observado tienen registros separados.
2. **Objetivo y memoria.** Selecciona referencias entre clases estáticas reconocibles por el modelo general. Mantiene la identidad mientras sigue visible, corrige el rumbo y estima llegada por crecimiento y centrado en dos lecturas tras un gesto. Recuerda hasta doce vistas distintas. Tras intentos repetidos sin progreso, abandona temporalmente la referencia.
3. **Decisión y controles.** Prioriza curación, oportunidades contextuales, recuperación y exploración. Puede retomar la referencia tras una interrupción si sigue visible. Los nuevos controles requieren texto exacto y estable en español o inglés. Recoger requiere una lectura de ocupación de mochila y se verifica con un aumento. Equipar e interactuar requieren un mensaje posterior explícito. Si la interfaz muestra otros textos, estos controles pueden quedar inactivos.
4. **Adaptación local.** Mantiene puntuaciones por gesto y presencia de referencia a partir de resultados observados. Guarda esas puntuaciones entre sesiones. Ajusta dentro de cada sesión el tiempo de espera por gesto según la demora de confirmaciones anteriores. Las observaciones inciertas se contabilizan por separado.
5. **Explicación y evaluación.** El panel muestra el motivo de la acción. El historial compara la sesión actual y la anterior por intentos, confirmaciones, esperas inciertas, metas visuales y bucles. Una meta visual es una estimación de aproximación, no una medición de posición del personaje.

Las pruebas del planificador y la memoria de ruta se ejecutan con bash scripts/test-training-host.sh en un entorno con Java 17 y Kotlin. El flujo Android del proyecto compila la aplicación y verifica el APK. Esta entrega contiene el código fuente. La eficacia en el juego y el rendimiento en un Galaxy A21s siguen pendientes de medición.

# OMEGA v1.0.19

El adaptador de entrenamiento usa el resultado observado para elegir el siguiente gesto. Si el movimiento produce un cambio visual sostenido, mantiene el rumbo una vez. Si el efecto queda sin confirmar, cambia de dirección y prioriza un salto si el HUD lo permite. Los gestos sin efecto confirmado tienen una pausa por control. La curación requiere salud baja y botiquín disponibles. La memoria del plan se reinicia al salir del juego.

# OMEGA v1.0.18 — fase correctiva 6

Consulta [informe de fase 6](docs/CORRECCIONES-FASE-06-v1.0.18.md). Compilación Android pendiente.

# OMEGA v1.0.17 — fase correctiva 5

Consulta [informe de fase 5](docs/CORRECCIONES-FASE-05-v1.0.17.md). La revisión local no ha sido compilada para Android.

# OMEGA v1.0.15 — fase correctiva 3

Consulta [informe de fase 3](docs/CORRECCIONES-FASE-03-v1.0.15.md), [fase 2](docs/CORRECCIONES-FASE-02-v1.0.14.md) y [fase 1](docs/CORRECCIONES-FASE-01-v1.0.13.md). La revisión local no ha sido compilada para Android. El texto que sigue es histórico.

# OMEGA v1.0.4 — núcleo integrado (candidato técnico)

Infraestructura Android y núcleo nativo para la futura IA agéntica de videojuegos Shooter 3D autorizados. Incluye adaptadores de modelos perceptivos preentrenados y un núcleo factorizado no entrenado. No hay política de juego entrenada ni adaptador real conectado. El código nativo y JNI se han probado en Linux; la compilación y las pruebas de Android requieren verificación.

## Función de esta versión

La pantalla tiene una sola función: iniciar/detener el núcleo. Iniciar crea una sesión nativa, un trabajador C++ y un registro SQLite. Detener cancela el trabajo y guarda estadísticas. No hay entrenador, simulador, minijuego, macros, inyección de entradas, selección de juegos ni pagos.

La captura MediaProjection está implementada pero desactivada: GameBinding.adapter es null hasta identificar un juego y una interfaz autorizada. No se inicia captura ni se abre otro juego por defecto. La captura exige consentimiento y un adaptador que confirme su alcance.

## Compilación

JDK 17, Gradle 8.9, Android SDK 35, build-tools 34.0.0, NDK 27.0.12077973, CMake 3.22.1. Android Gradle Plugin 8.7.3 y Kotlin 2.0.21. minSdk 26, targetSdk 35, ABI arm64-v8a inicialmente. No se incluye Gradle Wrapper JAR.

```sh
sdkmanager 'platforms;android-35' 'build-tools;34.0.0' 'ndk;27.0.12077973' 'cmake;3.22.1'
gradle :app:assembleDebug :app:lintDebug :app:testDebugUnitTest
```

El APK de depuración, si se compila, queda en app/build/outputs/apk/debug/app-debug.apk. El workflow de GitHub Actions publica el APK y su SHA-256 al superar las comprobaciones.

## Pruebas del núcleo

En Linux con CMake, C++17, JDK, Kotlin CLI y Python 3:

```sh
bash scripts/test-host.sh
```

Los pequeños buffers RGBA de prueba son exclusivamente comprobaciones de transporte de datos; no constituyen experiencias de entrenamiento ni un videojuego.

## Estructura

- app: actividad Android, servicio MediaProjection, persistencia y enlace autorizado.
- core-native: biblioteca C++, JNI, contratos y envoltorio Kotlin.
- config: manifiesto de arquitectura objetivo.
- tests y scripts: pruebas y validación de requisitos.
- .github/workflows: compilación automatizada.
- docs: hoja de ruta, resultados y dependencias.

La especificación PDF y el ZIP original se entregaron aparte; el conector GitHub utilizado permite escritura de texto, no carga directa de esos binarios. No se afirma instalación en Android ni funcionamiento de la IA en partidas.

## Fase 2: visión

El módulo `vision` implementa inferencia local con tres rutas: EfficientDet-Lite0, ML Kit OCR y Depth Anything V2 Small ONNX. Ejecuta `bash scripts/fetch-vision-models.sh` antes de compilar; CI realiza ese paso automáticamente. Las dependencias y pesos no fueron descargados en el entorno local sin acceso a red. No hay prueba Android ni validación en partida. Seguimiento IoU y preprocesamiento sí fueron probados en JVM. No se ha activado el adaptador de juego. Consulte `docs/FASE-2.md`.

## Fase 3: núcleo neuronal factorizado

858 módulos ejecutables con 16 capas de 2048 unidades, rango 4 compartido, parámetros FP32 inicializados aleatoriamente y adaptadores independientes. No son redes densas independientes ni modelos especializados entrenados. No hay política de juego ni aprendizaje por refuerzo. Prueba local: `bash scripts/test-neural-host.sh`. Véase `docs/FASE-3.md`.

## Fase 4: tablero cognitivo

160 roles ejecutables con el registro de roles del PDF, 16 equipos, asociaciones a los 824 módulos principales, rotación de módulos, validación de evidencia temporal y conflictos, propuestas de observación, memoria de trabajo de 32 rondas y fusión intermedia/final. Los roles comparten un evaluador general; la especialización semántica de cada dominio sigue pendiente. Se conectan ocho indicadores perceptivos; los demás roles requieren datos de fases futuras. Las salidas neuronales no entrenadas no determinan confianza ni acciones. Prueba local: `bash scripts/test-agents-host.sh`. Véase `docs/FASE-4.md`.

## Fase 5: modelo del mundo y memorias

WorldModel 2.5D relativo a la cámara, relaciones entre entidades visibles, hipótesis de lugares por firma, aristas temporales, memoria SQLite transaccional y recuperación contextual. Ocho categorías persistibles; cinco reciben observaciones automáticamente, tres esperan habilidades, estrategias y objetivos reales. El adaptador autorizado debe proporcionar ámbito de juego y versión. Prueba local JVM: `bash scripts/test-world-host.sh`; SQLite Android y validación en partida pendientes. Véase `docs/FASE-5.md`.

## Fase 6: razonamiento cognitivo

Razonador simbólico de cuatro valores, deducción acíclica, estimación beta, ranking abductivo, asociación estadística (no identificación causal), análisis hipotético y planificación de observaciones. No ejecuta acciones ni entrena pesos. Prueba local JVM: `bash scripts/test-reason-host.sh`. Véase `docs/FASE-6.md`.

## Fase 7: ejecutivo autónomo

Ciclo de selección de ofertas explícitamente autorizadas, recursos virtuales, validación de frescura, un comando pendiente y recibos. Contrato GamePort documentado, sin adaptador concreto; no toca otras apps ni ejecuta acciones por pantalla. Prueba JVM: `bash scripts/test-executive-host.sh`. Consulte `docs/FASE-7.md` y `docs/GAME-PORT.md`.

## Fase 8: aprendizaje incremental

Bandido contextual de 48 pesos (32 habilitados) sobre inventario y características F02 congeladas. Solo aprende de recibos confirmados del GamePort autorizado; no se han recibido experiencias reales. Checkpoint por juego/versión, SHA-256, reemplazo atómico, replay limitado y rechazo de actualizaciones degradantes. No hay PPO, SAC ni entrenamiento aparte. Véase `docs/FASE-8.md`.

## Fase 9: metacognición

Supervisor con cuatro perfiles de carga, latencia p95, tasa de fallos, telemetría pública Android, presupuesto dinámico, suspensión de aprendizaje y detención crítica. Pruebas y benchmark JVM: `bash scripts/test-meta-host.sh`. Métricas de teléfono, energía física y ejecución real pendientes. Véase `docs/FASE-9.md`.

## Fase 10: integración y empaquetado

Candidato técnico del núcleo integrado, no producto capaz de jugar por sí mismo. Comprobación explícita de conexión, autorización y frescura; prueba conjunta de inferencia, supervisor, ejecutivo y checkpoint. CI verifica APK de depuración, metadatos, modelos, JNI, SHA256 y archivo de fuentes exacto. Consulte `docs/FASE-10.md` y `docs/GAME-PORT.md`. Sin entrenador ni simulador.

## Free Fire (v1.0.1)

Apertura del cliente Android mediante el único botón cuando no existe adaptador. No se inicia captura ni aprendizaje por esta ruta. Véase `docs/FREE-FIRE.md`.

## Puente de accesibilidad (v1.0.2)

Transporte táctil Android experimental acotado a un adaptador de prueba privado y atestado. No habilitado en el cliente público. Véase `docs/ACCESSIBILITY.md`.

## Política táctica experimental

Contexto virtual confirmado por GamePort, cinco familias nuevas, política inicial y aprendizaje incremental con 88 pesos. No se conecta el cliente público. Véase `docs/TACTICAL.md`.

## Ampliación neuronal v1.0.4

Rango 17, ocho compuertas residuales independientes por módulo, 3.111.536 parámetros del núcleo más 88 de la política. Total 3.111.624 (+50,006 %). Ver `docs/RANK17.md`.

## Diagnóstico de accesibilidad v1.0.5

Enlace opcional a Ajustes con explicación de permisos y estados habilitado/conectado/armado separados. Sin adaptador, los gestos permanecen inactivos. Véase `docs/ACCESSIBILITY-UI.md`.

## Entrenamiento real experimental v1.0.6

Adaptador Free Fire con calibración visual de una captura elegida por el usuario, dos lecturas OCR de etiqueta exclusiva, captura local Android 11+ y gestos de movimiento/cámara. No está validado en un teléfono ni completa combate. Consulte `docs/TRAINING-LIVE.md`.

## HUD automático v1.0.7

Sin perfil ni calibración manual. Detección geométrica, OCR y seguimiento automático de candidatos; movimiento experimental, no validado en cliente físico. Véase `docs/AUTO-HUD.md`.

## Estabilidad y diagnóstico v1.0.8

Traza privada persistente de las fases reales, estado de cierre, captura en trabajador y recuperación breve de transiciones de ventana. Profundidad suspendida en la sesión experimental para priorizar HUD y OCR. Sin validación en dispositivo físico. Véase `docs/DIAGNOSTICS.md`.

## Reconocimiento de controles v1.0.10

Seis plantillas de luminancia de baja resolución, reconocimiento multiescala, dos fotogramas estables, evidencia contextual de campo de tiro y acciones de desplazamiento, carrera, salto, agacharse, tumbarse y curación condicionada a HP/inventario. Ver `docs/ICON-HUD.md`. No se incluye la captura original ni se garantiza cualquier HUD.

## Visión YOLOX v1.0.11

YOLOX-Nano oficial (COCO, ~0,91M parámetros) vía ONNX Runtime, decodificación de anclas y NMS por clase, seguimiento existente y EfficientDet de respaldo. Se conserva la separación de reconocimiento del HUD y alcance de ejecución. Ver `docs/YOLOX.md`.
