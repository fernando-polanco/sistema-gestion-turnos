# Revisión Final de Calidad, Estándar de Codificación y Oportunidades de Refactorización — SGT v1.0.0 (`SCRUM-55`, `RNF-M02`, `RNF-M05`)

## 1. Verificación de criterios de aceptación global

1. **Operaciones disponibles desde la interfaz gráfica:** Cumplido mediante [`sgt-principal.fxml`](../src/main/resources/mx/uady/interfaz/sgt-principal.fxml) y [`SgtController`](../src/main/java/mx/uady/interfaz/SgtController.java), verificados en [`SgtControllerTest`](../src/test/java/mx/uady/interfaz/SgtControllerTest.java). *Nota:* La asignación de ventanilla pasó a ser automática por prioridad `V01 > V02 > V03` (desviación respecto a la asignación manual original de la ERS; ver [MATRIZ_TRAZABILIDAD.md](MATRIZ_TRAZABILIDAD.md#5-incumplimientos-conocidos-y-desviaciones-respecto-a-la-ers)).
2. **Consistencia FIFO e invariantes con 3 ventanillas activas:** Cumplido en [`GestorTurnos`](../src/main/java/mx/uady/dominio/GestorTurnos.java) y verificado en `GestorTurnosTest` e `IntegracionSistemaTest`.
3. **Supervivencia ante cierre normal y arranque seguro (`RD-01`–`RD-03`):** Cumplido en [`RepositorioTurnosCsv`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java) sobre `datos/turnos.csv` y `datos/secuencia.csv`, incluyendo inicialización en primera ejecución y protección ante CSV dañados.
4. **Batería automatizada ejecutable con JUnit 6 y Maven Surefire:** Cumplido con `mvn test` (**47 pruebas** en 10 suites, 0 fallos; detalle en [PRUEBAS.md](PRUEBAS.md)).
5. **Separación de capas y trazabilidad:** Verificado mediante [`ArquitecturaCapasTest`](../src/test/java/mx/uady/arquitectura/ArquitecturaCapasTest.java) y [MATRIZ_TRAZABILIDAD.md](MATRIZ_TRAZABILIDAD.md).
6. **Respeto estricto al alcance excluido:** No se agregaron prioridades de atención, gestión dinámica de ventanillas, autenticación, roles, datos personales, métricas ni acceso multiusuario remoto.

---

## 2. Estándar de codificación identificado: Google Java Style Guide (`RNF-M02`)

El estándar de referencia para el código Java del proyecto es **Google Java Style Guide**. Al auditar los **37 archivos `.java`** del repositorio (`27` en `src/main/java` y `10` en `src/test/java`) se obtuvieron los siguientes hallazgos:

### Aspectos cumplidos
- **Nomenclatura (§5):** `UpperCamelCase` en clases, registros y enumeraciones (`GestorTurnos`, `EstadoPersistido`, `IdVentanilla`), `lowerCamelCase` en métodos, campos y parámetros, y `UPPER_SNAKE_CASE` en constantes `static final` (`POR_SECUENCIA`, `ENCABEZADOS_TURNOS`, `FORMATO_FECHA_UI`).
- **Caracteres y estructura básica (§2–§4):** `0` tabuladores (`\t`) en todo `src/`, codificación UTF-8 uniforme, llave de apertura en la misma línea (estilo K&R) y una sola clase/tipo público de nivel superior por archivo.
- **Importaciones sin comodines (§3.3.1):** `0` `import` con comodín (`*`).

### Incumplimientos y brechas respecto al estándar
1. **Indentación de bloque (§4.2):** Google Java Style exige **2 espacios** por nivel de sangría (+4 en continuación). **33 de 37 archivos** usan **4 espacios** por nivel (los 4 restantes son `package-info.java` sin bloques anidados).
2. **Límite de 100 columnas (§4.4):** Se detectaron **197 líneas** que exceden 100 caracteres (`75` en `src/main/java`, máximo `113` caracteres en [`TurnoService.java`](../src/main/java/mx/uady/aplicacion/TurnoService.java#L342); `122` en `src/test/java`, máximo `133` caracteres en [`IntegracionSistemaTest.java`](../src/test/java/mx/uady/integracion/IntegracionSistemaTest.java#L202)). La mayor concentración en producción está en [`RepositorioTurnosCsv.java`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java) (28 líneas) y [`TurnoService.java`](../src/main/java/mx/uady/aplicacion/TurnoService.java) (13 líneas).
3. **Orden y agrupación de `import` (§3.3.3):** Google Java Style exige todas las importaciones estáticas en un bloque, seguidas de una línea en blanco, y todas las no estáticas en un **único bloque alfabético** sin líneas en blanco intermedias. En **8 clases principales** ([`EstadoSistema`](../src/main/java/mx/uady/aplicacion/EstadoSistema.java), [`MensajesAplicacion`](../src/main/java/mx/uady/aplicacion/MensajesAplicacion.java), [`TurnoService`](../src/main/java/mx/uady/aplicacion/TurnoService.java), [`SgtApplication`](../src/main/java/mx/uady/interfaz/SgtApplication.java), [`SgtController`](../src/main/java/mx/uady/interfaz/SgtController.java), [`EstadoPersistido`](../src/main/java/mx/uady/persistencia/EstadoPersistido.java), [`RepositorioTurnosCsv`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java) y [`TurnoRepository`](../src/main/java/mx/uady/persistencia/TurnoRepository.java)) se separan en dos grupos (`mx.uady.*`/terceros y luego `java.*`, estilo por defecto de IntelliJ IDEA).
4. **Cobertura de Javadoc (§7):** Las clases, registros y enumeraciones públicas cuentan con buena documentación general, pero faltan bloques Javadoc en los 20 métodos públicos de [`MensajesAplicacion`](../src/main/java/mx/uady/aplicacion/MensajesAplicacion.java) y en los manejadores `@FXML` públicos de [`SgtController`](../src/main/java/mx/uady/interfaz/SgtController.java) (`initialize`, `alRegistrarTurno`, `alFinalizarV01`–`V03`, `alCancelarTurno`, etc.). Adicionalmente, [`aplicacion/package-info.java`](../src/main/java/mx/uady/aplicacion/package-info.java#L5-L8) contiene asteriscos duplicados (`*  *`) dentro del texto del comentario.
5. **Sin verificación automática en compilación:** [`pom.xml`](../pom.xml) no incluye `maven-checkstyle-plugin` (con `google_checks.xml`) ni `spotless-maven-plugin` para detectar o corregir desviaciones de estilo durante `mvn test` o `mvn verify`.

---

## 3. Revisión final de calidad: hallazgos orientados a código y oportunidades de refactorización (sin implementar)

Los siguientes hallazgos describen mejoras reales de diseño, mantenibilidad y limpieza detectadas en el código fuente actual. **No se han implementado** en esta entrega para mantener estable y verificada la versión `1.0.0`.

### Capa de dominio (`mx.uady.dominio`)
1. **Reordenamiento repetido en consultas de [`GestorTurnos`](../src/main/java/mx/uady/dominio/GestorTurnos.java):**
   - *Hallazgo:* `consultarFilaEspera()`, `obtenerSiguienteEnEspera()`, `consultarTurnos()` y `consultarHistorialTerminales()` recorren y ordenan todos los valores de `turnosPorId` en cada invocación; además, `asignarAutomaticamenteDisponibles()` llama a `obtenerSiguienteEnEspera()` dentro de un bucle por ventanilla libre y `estaAsignadoEnAlgunaVentanilla(String)` realiza un stream lineal sobre `ventanillas`.
   - *Oportunidad de refactorización:* Mantener un `ArrayDeque<String>` o `TreeSet<Turno>` sincronizado para la fila pendiente y delegar la construcción de vistas a una única instantánea ordenada reduciría el costo de $O(n \log n)$ repetido a $O(1)$/`O(log n)` cuando crezca el historial.
2. **Validación asimétrica de identificadores entre [`Turno`](../src/main/java/mx/uady/dominio/Turno.java), [`GestorTurnos`](../src/main/java/mx/uady/dominio/GestorTurnos.java#L408-L422) y [`RepositorioTurnosCsv`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java#L430-L438):**
   - *Hallazgo:* `GestorTurnos.validarIdEntrada` rechaza caracteres de control ISO (`\n`, `\r`, `\0`) y recorta espacios, `RepositorioTurnosCsv.validarId` rechaza espacios extremos no normalizados y `\n`/`\r`/`\0`, mientras el constructor compacto de `Turno` solo comprueba `null`/`isBlank()`.
   - *Oportunidad de refactorización:* Centralizar la normalización y reglas de formato del identificador en una única función o tipo valor (`TurnoId`) dentro de `mx.uady.dominio`.
3. **Contrato interno de `finalizarAtencionYAsignar` ([`GestorTurnos.java`](../src/main/java/mx/uady/dominio/GestorTurnos.java#L269-L296)):**
   - *Hallazgo:* Tras liberar una sola ventanilla (`idVentanilla`), llama al método general `asignarAutomaticamenteDisponibles()` (que retorna `List<Turno>`) y toma `asignados.getFirst()`, asumiendo implícitamente que como máximo se asignará uno.
   - *Oportunidad de refactorización:* Extraer `asignarSiguienteSiHayEspera(IdVentanilla)` que retorne directamente `Optional<Turno>` para expresar la semántica de la operación sin asumir invariantes sobre una lista.

### Capa de aplicación (`mx.uady.aplicacion`)
4. **Respaldo completo en memoria por cada escritura en [`TurnoService.ejecutarOperacionPersistente`](../src/main/java/mx/uady/aplicacion/TurnoService.java#L326-L350):**
   - *Hallazgo:* Antes de ejecutar cualquier mutación en `gestor`, copia todos los turnos mediante `EstadoPersistido.desde(gestor)` y, ante fallo de guardado, reconstruye un nuevo `GestorTurnos` desde cero (`restaurarMemoria`).
   - *Oportunidad de refactorización:* Evolucionar el motor de dominio hacia un estado inmutable (o producir un nuevo `GestorTurnos` candidato) para confirmar la referencia solo después de que `repositorio.guardar(...)` tenga éxito, eliminando copias y reconstrucciones defensivas.
5. **Superficie redundante de constructores y sobrecargas en [`TurnoService`](../src/main/java/mx/uady/aplicacion/TurnoService.java):**
   - *Hallazgo:* Coexisten constructores públicos (`new TurnoService(...)`, que lanzan `ExcepcionPersistencia`) con fábricas estáticas (`TurnoService.iniciar(...)`, que devuelven `ResultadoOperacion<TurnoService>`), además de sobrecargas `(IdVentanilla)` y `(String)` para `consultarVentanilla` y `finalizarAtencion`. En `consultarTurno` (línea 283) se llama `idTurno.strip()` confiando implícitamente en que `gestor.consultarTurno(idTurno)` ya validó nulidad.
   - *Oportunidad de refactorización:* Unificar el punto de entrada en `TurnoService.iniciar(...)` (dejando el constructor como `private` o package-private) y normalizar `idTurno` mediante un auxiliar compartido antes de construir mensajes.

### Capa de persistencia (`mx.uady.persistencia`)
6. **Alta concentración de responsabilidades en [`RepositorioTurnosCsv`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java) (728 líneas):**
   - *Hallazgo:* La clase agrupa inicialización de primera ejecución, validación de encabezados y campos CSV, serialización, comparación (`POR_SECUENCIA` duplicado de `GestorTurnos`), gestión de temporales/respaldos y lógica de rollback. Además, `guardar(...)` reescribe ambos CSV completos en cada operación.
   - *Oportunidad de refactorización:* Separar en clases colaboradoras internas de paquete (`MapeadorCsvTurnos` para parseo/serialización y `EscritorAtomicoArchivos` para `.tmp`/`.bak`/reversión) y compartir `Comparator` desde `Turno`; a mediano plazo, si el historial supera miles de turnos, implementar una alternativa transaccional (p. ej. SQLite) detrás del puerto [`TurnoRepository`](../src/main/java/mx/uady/persistencia/TurnoRepository.java).

### Capa de interfaz (`mx.uady.interfaz` y `resources`)
7. **Repetición de tarjetas de ventanilla en [`SgtController`](../src/main/java/mx/uady/interfaz/SgtController.java#L70-L92) y [`sgt-principal.fxml`](../src/main/resources/mx/uady/interfaz/sgt-principal.fxml#L68-L106):**
   - *Hallazgo:* Se declaran campos independientes `cardV01`–`cardV03`, `lblEstadoV01`–`lblEstadoV03`, `lblTurnoV01`–`lblTurnoV03`, tres manejadores `alFinalizarV01`–`V03` y un `switch` manual en `actualizarTarjetaVentanilla(...)`. Adicionalmente, el texto `"Modulos:"` en [`sgt-principal.fxml`](../src/main/resources/mx/uady/interfaz/sgt-principal.fxml#L43) carece de tilde, y la etiqueta inicial del banner difiere entre FXML (`"INFORMACIÓN"`) e `initialize()` (`"INICIO"`).
   - *Oportunidad de refactorización:* Extraer un componente reutilizable (`VentanillaCard`) o indexar las tarjetas en un `EnumMap<IdVentanilla, TarjetaVentanilla>` usando `userData` en FXML para un único manejador `alFinalizarVentanilla`.
8. **Doble llamada al servicio y encapsulación de `@FXML` en [`SgtController`](../src/main/java/mx/uady/interfaz/SgtController.java#L250-L270):**
   - *Hallazgo:* `alCancelarTurno()` llama primero a `servicio.consultarTurno(idIngresado)`, evalúa en la vista si `estado == EN_ESPERA` para pedir confirmación, y después vuelve a invocar `servicio.cancelarTurno(idIngresado)`. Por otro lado, los 14 métodos `@FXML` son `public` aunque `FXMLLoader` soporta métodos `private`.
   - *Oportunidad de refactorización:* Encapsular la consulta+confirmación mediante un flujo dedicado o pasar la confirmación como estrategia al caso de uso, y restringir a `private` los manejadores `@FXML` (ajustando `SgtControllerTest` para disparar `fire()` sobre los botones en lugar de invocar métodos del controlador).
9. **Inyección estática y ruta fija en [`Main`](../src/main/java/mx/uady/Main.java) y [`SgtApplication`](../src/main/java/mx/uady/interfaz/SgtApplication.java#L37):**
   - *Hallazgo:* `SgtApplication` depende de un campo estático mutable `proveedorServicio` y `Main` fija `new RepositorioTurnosCsv()` sobre `datos/` sin permitir ruta configurable por argumento o propiedad del sistema.
   - *Oportunidad de refactorización:* Permitir `--datos=<ruta>` o `-Dsgt.datos=<ruta>` en `Main` para pruebas manuales aisladas y empaquetado futuro con `jpackage`.

### Suite de pruebas (`src/test`)
10. **Duplicación de configuración de reloj y verificación implícita de tiempos individuales:**
    - *Hallazgo:* Las constantes `ZONA` y `RELOJ_FIJO` se repiten literalmente en 7 clases de prueba (`GestorTurnosTest`, `TurnoServiceTest`, `EstadoPersistidoTest`, `RepositorioTurnosCsvTest`, `IntegracionSistemaTest`, `RendimientoSistemaTest`, `SgtControllerTest`). Además, [`RendimientoSistemaTest`](../src/test/java/mx/uady/integracion/RendimientoSistemaTest.java) valida el bloque completo bajo 2 segundos, sin medir por separado el peor caso individual.
    - *Oportunidad de refactorización:* Extraer una clase de soporte `DatosPrueba` en `src/test/java` y añadir aserciones o registro por operación individual en `RendimientoSistemaTest`.
