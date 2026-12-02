# Plan de Ejecución, Resultados y Evidencias de Pruebas — SGT

Documento de verificación (`RNF-M03`, `RNF-M04`, `v1.0.0`) que describe cómo ejecutar la batería automatizada con JUnit 6 y Maven Surefire, los resultados observados y las evidencias por tipo de caso (**normal**, **inválido** y **límite**).

---

## 1. Instrucciones para ejecutar las pruebas

### Requisitos previos
- **JDK 21** o superior (el proyecto compila con `<maven.compiler.release>21</maven.compiler.release>`).
- **Apache Maven 3.9+** (`mvn`).
- Soporte gráfico de escritorio para la ejecución de [`SgtControllerTest`](../src/test/java/mx/uady/interfaz/SgtControllerTest.java), que inicializa el toolkit JavaFX mediante `Platform.startup(...)`.

### Comandos de ejecución
1. **Compilar y ejecutar toda la batería de pruebas:**
   ```bash
   mvn clean test
   ```
2. **Ejecutar sin limpiar `target/`:**
   ```bash
   mvn test
   ```
3. **Ejecutar una clase o paquete específico:**
   ```bash
   mvn test -Dtest=GestorTurnosTest
   mvn test -Dtest="mx.uady.persistencia.*"
   ```
4. **Consultar reportes generados:**
   - Texto plano: `target/surefire-reports/*.txt`
   - XML estructurado: `target/surefire-reports/TEST-*.xml`

---

## 2. Resultados de la ejecución verificada

Ejecución realizada con `mvn test` sobre el código actual (`Apache Maven 3.10.0`, `JDK 25.0.5.1` con `--release 21`, `macOS 27.2.1 aarch64`):

- **Total de pruebas:** `47`
- **Exitosas:** `47`
- **Fallos:** `0`
- **Errores:** `0`
- **Omitidas:** `0`
- **Resultado:** `BUILD SUCCESS` (`3.553 s` tiempo total de Maven)

| Suite de prueba | Capa / Alcance | Pruebas | Fallos / Errores / Omitidas | Tiempo | Archivo |
|---|---|---:|---:|---:|---|
| `TurnoTest` | Dominio (modelo y estados) | 4 | 0 / 0 / 0 | 0.006 s | [TurnoTest.java](../src/test/java/mx/uady/dominio/TurnoTest.java) |
| `IdVentanillaYVentanillaTest` | Dominio (ventanillas fijas) | 3 | 0 / 0 / 0 | 0.005 s | [IdVentanillaYVentanillaTest.java](../src/test/java/mx/uady/dominio/IdVentanillaYVentanillaTest.java) |
| `GestorTurnosTest` | Dominio (motor FIFO y reglas) | 10 | 0 / 0 / 0 | 0.016 s | [GestorTurnosTest.java](../src/test/java/mx/uady/dominio/GestorTurnosTest.java) |
| `EstadoPersistidoTest` | Persistencia (instantánea) | 2 | 0 / 0 / 0 | 0.002 s | [EstadoPersistidoTest.java](../src/test/java/mx/uady/persistencia/EstadoPersistidoTest.java) |
| `RepositorioTurnosCsvTest` | Persistencia (CSV atómico) | 12 | 0 / 0 / 0 | 0.059 s | [RepositorioTurnosCsvTest.java](../src/test/java/mx/uady/persistencia/RepositorioTurnosCsvTest.java) |
| `TurnoServiceTest` | Aplicación (casos de uso) | 4 | 0 / 0 / 0 | 0.006 s | [TurnoServiceTest.java](../src/test/java/mx/uady/aplicacion/TurnoServiceTest.java) |
| `IntegracionSistemaTest` | Integración E2E sin GUI | 5 | 0 / 0 / 0 | 0.054 s | [IntegracionSistemaTest.java](../src/test/java/mx/uady/integracion/IntegracionSistemaTest.java) |
| `RendimientoSistemaTest` | Rendimiento (`RNF-P01`) | 1 | 0 / 0 / 0 | 0.401 s | [RendimientoSistemaTest.java](../src/test/java/mx/uady/integracion/RendimientoSistemaTest.java) |
| `SgtControllerTest` | Interfaz JavaFX + FXML | 2 | 0 / 0 / 0 | 0.647 s | [SgtControllerTest.java](../src/test/java/mx/uady/interfaz/SgtControllerTest.java) |
| `ArquitecturaCapasTest` | Arquitectura (`RNF-M01`) | 4 | 0 / 0 / 0 | 0.009 s | [ArquitecturaCapasTest.java](../src/test/java/mx/uady/arquitectura/ArquitecturaCapasTest.java) |

> **Nota de entorno para `RNF-P01`:** Además del tiempo medido en esta ejecución (`0.401 s` en `RendimientoSistemaTest` sobre macOS), el `README.md` registra una medición previa en Windows 11 / JDK 21 de `~1.1–1.2 s`, ambas por debajo del umbral de `2 s`.

---

## 3. Evidencias por categoría: casos normales, inválidos y límite

### 3.1 Disciplina FIFO y cola única (`RN-01`, `RN-02`, `RF-03`)

| Tipo de caso | Escenario verificado | Evidencia en pruebas | Resultado esperado / verificado |
|---|---|---|---|
| **Normal** | Turnos registrados se encolan y atienden estrictamente por orden creciente de `secuencia`. | `GestorTurnosTest#ordenFifoDependeDeSecuenciaYExcluyeCanceladosYColaVacia`, `TurnoServiceTest#flujoCompletoCasosDeUso` | `T-010` (sec. 4), `T-020` (sec. 5) y `T-030` (sec. 6) salen en ese orden aun con la misma marca de tiempo (`LocalDateTime`). |
| **Inválido** | Reconstrucción con secuencia duplicada (`T-001` y `T-002` con secuencia `1`) o secuencia mayor que `ultimaSecuencia`, o secuencia `<= 0`. | `GestorTurnosTest#reconstruirValidaIntegridadYNoReutilizaSecuencias`, `TurnoTest#rechazaInvariantesInvalidasEnConstruccion` | Lanza `ExcepcionDominio` sin construir un gestor inconsistente. |
| **Límite** | Cola vacía al consultar fila o siguiente turno; mismo timestamp en múltiples turnos (`mismaHora`) y ordenamiento por `secuencia` independiente del orden alfabético del `id` (`T-010`, `T-020`, `T-030` insertados desordenados). | `GestorTurnosTest#ordenFifoDependeDeSecuenciaYExcluyeCanceladosYColaVacia` | `consultarFilaEspera()` y `obtenerSiguienteEnEspera()` devuelven vacío sin error; `reconstruir` ordena por secuencia y al registrar drena la fila pendiente antes de encolar. |

### 3.2 Asignación múltiple y ventanillas fijas (`RN-03`–`RN-06`, `RF-01`, `RF-04`, `CV-01`, `CV-03`, `CV-04`)

| Tipo de caso | Escenario verificado | Evidencia en pruebas | Resultado esperado / verificado |
|---|---|---|---|
| **Normal** | Al registrar turnos con ventanillas libres, se asignan automáticamente respetando `V01 > V02 > V03`; al finalizar en `V02` con fila pendiente, `V02` toma el siguiente turno FIFO. | `GestorTurnosTest#registrarTurnosAsignaAutomaticamentePorPrioridadYEncolaSiOcupadas`, `GestorTurnosTest#prioridadEntreVentanillasLibresRespetaOrdenV01V02V03`, `SgtControllerTest#cargaFxmlYEjecutaFlujoAutomaticoCompletoConConfirmacionYRechazos` | `T-001 -> V01`, `T-002 -> V02`, `T-003 -> V03`. Con `V01` y `V03` libres, el siguiente turno entra a `V01`; con `V02` y `V03` libres, entra a `V02`. |
| **Inválido** | Conflicto de dos turnos `EN_ATENCION` en la misma ventanilla al reconstruir; asignar un turno nulo o ya asignado a otra ventanilla; códigos de ventanilla inválidos (`"V04"`, `"1"`, `""`, `null`). | `IdVentanillaYVentanillaTest#validaConversionDesdeTexto`, `IdVentanillaYVentanillaTest#ventanillaValidaIntegridadConTurno`, `GestorTurnosTest#reconstruirValidaIntegridadYNoReutilizaSecuencias`, `TurnoServiceTest#rechazosYValidacionDeEntradas` | Lanza `ExcepcionDominio` o devuelve `Rejected` con mensaje claro en español; no se crea una 4.ª ventanilla. |
| **Límite** | Saturación de las 3 ventanillas (`V01`–`V03` ocupadas): los turnos 4.º y 5.º (`T-004`, `T-005`) quedan `En espera` (`CV-03`); liberación de múltiples ventanillas (`V03` y `V01`) y vaciado total dejando todas libres; prueba UI verificando ausencia de botones manuales `btnAsignarV01`–`V03`. | `GestorTurnosTest#finalizarAtencionLiberaVentanillaYAsignaAutomaticamenteElSiguienteTurno`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest#cargaFxmlYEjecutaFlujoAutomaticoCompletoConConfirmacionYRechazos` | Nunca supera 3 atenciones simultáneas; al vaciar todas las ventanillas sin fila, las tres quedan `Libre`. |

### 3.3 Estados y transiciones del ciclo de vida (`RN-07`–`RN-09`, `RF-06`, `RF-07`)

| Tipo de caso | Escenario verificado | Evidencia en pruebas | Resultado esperado / verificado |
|---|---|---|---|
| **Normal** | Ciclo válido `EN_ESPERA -> EN_ATENCION -> ATENDIDO` y `EN_ESPERA -> CANCELADO`, preservando inmutabilidad (`assertNotSame`) y etiquetas en español. | `TurnoTest#transicionesValidasPreservanInmutabilidad`, `GestorTurnosTest#consultarHistorialCompletoYTerminales` | Cada transición crea una nueva instancia `Turno` sin mutar la anterior; historial distingue todos los estados y terminales (`Atendido`, `Cancelado`). |
| **Inválido** | Finalizar atención en una ventanilla libre o `null`; transiciones prohibidas (`EN_ESPERA -> ATENDIDO`, `EN_ATENCION -> EN_ATENCION`, `EN_ATENCION -> CANCELADO`, cualquier transición desde `ATENDIDO` o `CANCELADO`, destino `null`); `Turno` con combinación inválida estado/ventanilla (`EN_ESPERA` con ventanilla o `EN_ATENCION` sin ventanilla). | `TurnoTest#rechazaInvariantesInvalidasEnConstruccion`, `TurnoTest#rechazaTransicionesInvalidas`, `GestorTurnosTest#rechazarFinalizacionInvalidaSinAlterarEstado`, `TurnoServiceTest#rechazosYValidacionDeEntradas` | Lanza `ExcepcionDominio` / devuelve `Rejected` mencionando la ventanilla o el turno implicado; las demás ventanillas y la cola no cambian. |
| **Límite** | Estados terminales (`ATENDIDO` y `CANCELADO`) verificados con `esTerminal() == true` e irreversibilidad frente a todas las operaciones posibles (`iniciarAtencion`, `finalizarAtencion`, `cancelar`). | `TurnoTest#rechazaTransicionesInvalidas` | Todas las operaciones posteriores sobre estados terminales lanzan `ExcepcionDominio`. |

### 3.4 Cancelación de turnos (`RF-08`, `RF-09`, `RNF-U04`, `CV-05`, `CV-06`)

| Tipo de caso | Escenario verificado | Evidencia en pruebas | Resultado esperado / verificado |
|---|---|---|---|
| **Normal** | Cancelar un turno `EN_ESPERA` (con confirmación explícita en UI) lo pasa a `CANCELADO`, limpia su ventanilla (`null`), lo retira de la fila FIFO y lo mantiene consultable en el historial. | `GestorTurnosTest#cancelarTurnoEnEsperaLoExcluyeDeFilaYLoConservaEnHistorial`, `TurnoServiceTest#flujoCompletoCasosDeUso`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest#cargaFxmlYEjecutaFlujoAutomaticoCompletoConConfirmacionYRechazos` | `T-005` cancelado es saltado al liberar ventanillas (`T-004` y `T-006` pasan a atención) y aparece en `consultarHistorialTerminales()`. |
| **Inválido** | Cancelar ID `null`, blanco (`"   "`), con caracteres de control (`"T-001\n"`), inexistente (`"T-999"`), en estado `EN_ATENCION` (`CV-06`), ya `ATENDIDO` o ya `CANCELADO`. | `GestorTurnosTest#rechazarCancelacionesInvalidasSinAlterarEstado`, `TurnoServiceTest#rechazosYValidacionDeEntradas`, `SgtControllerTest#cargaFxmlYEjecutaFlujoAutomaticoCompletoConConfirmacionYRechazos` | Lanza `ExcepcionDominio` / devuelve `Rejected` con el ID del turno o ventanilla en el mensaje; fila, ventanillas e historial permanecen idénticos. |
| **Límite** | ID con espacios laterales (`" T-005 "`) normalizado al cancelar; rechazo del operador en el diálogo de confirmación modal (`confirmarCancelacion.set(false)`) aborta la cancelación en UI (`CANCELACIÓN ABORTADA`) sin invocar el cambio de estado. | `GestorTurnosTest#cancelarTurnoEnEsperaLoExcluyeDeFilaYLoConservaEnHistorial`, `SgtControllerTest#cargaFxmlYEjecutaFlujoAutomaticoCompletoConConfirmacionYRechazos` | El primer caso normaliza y cancela; el segundo conserva los 2 turnos en la tabla de espera y consulta el turno correcto al confirmador. |

### 3.5 Persistencia CSV, arranque, fallos y rendimiento (`RF-11`, `RF-12`, `RD-01`–`RD-03`, `CV-07`–`CV-10`, `RNF-P01`)

| Tipo de caso | Escenario verificado | Evidencia en pruebas | Resultado esperado / verificado |
|---|---|---|---|
| **Normal** | Primera ejecución sin carpeta `datos/` (o con carpeta vacía) crea `turnos.csv` y `secuencia.csv` vacíos en UTF-8; guardado y recarga tras cierre recuperan los 4 estados, asignaciones vigentes en `V01`–`V03`, fila FIFO e historial; nuevo registro tras reinicio continúa con la siguiente secuencia (`T-005`, `T-006`). | `RepositorioTurnosCsvTest#primeraEjecucionCreaCarpetaYArchivosBaseVacios`, `RepositorioTurnosCsvTest#guardaYRecuperaTodosLosEstadosYVentanillas`, `RepositorioTurnosCsvTest#conservaSecuenciaYEvitaReutilizacionDeIdsTrasReinicio`, `IntegracionSistemaTest#verificaPrimeraEjecucionCreaEstructuraBaseYArrancaNormalmente`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10` | Estado recuperado idéntico al previo al cierre; cero archivos `.tmp` o `.bak` residuales. |
| **Inválido** | Falta uno de los dos CSV mientras el otro existe; archivos vacíos (0 bytes); encabezados incorrectos o reordenados; `secuencia.csv` vacío, con > 1 fila o valores inválidos (`"-1"`, `"abc"`, `"+1"`, `" 1 "`, `""`); número erróneo de columnas; campos corruptos (`secuencia = 0`, fecha `dd/MM/yyyy`, estado `"En espera"`, ventanilla `"V04"`, comilla sin cerrar); archivo reemplazado por un directorio; invariantes rotas (duplicados, conflicto en `V01`, secuencia `> ultima_secuencia`); argumentos nulos o estado inconsistente al guardar. | `EstadoPersistidoTest#validaEntradasAlConstruir`, `RepositorioTurnosCsvTest#rechazaArchivoFaltanteSinSobrescribirExistente`, `RepositorioTurnosCsvTest#rechazaCsvCorruptosOMalformadosSinSobrescribir`, `RepositorioTurnosCsvTest#rechazaInconsistenciasDeDominioAlCargar`, `RepositorioTurnosCsvTest#rechazaGuardadoDeEstadoInvalidoYRutasInvalidas`, `IntegracionSistemaTest#verificaArranqueSeguroAnteCsvDanadoRd03`, `TurnoServiceTest#inicializacionYResultadosTipados` | Lanza `ExcepcionPersistencia` o devuelve `PersistenceFailed` (`"No se sobrescribieron"`); los archivos dañados o incompletos en disco permanecen intactos byte a byte. |
| **Límite** | Interrupción controlada simulada en **cada** `EtapaGuardado` (`ANTES_DE_ESCRIBIR_TEMPORALES`, `DESPUES_DE_ESCRIBIR_TEMPORALES`, `DESPUES_DE_APLICAR_TURNOS`, `DESPUES_DE_APLICAR_SECUENCIA`), incluida interrupción durante el primer guardado / primera inicialización; fallo de persistencia en `TurnoService` y `SgtController` revirtiendo memoria y vistas; secuencia almacenada (`10`) mayor que turnos existentes (`0`) generando `T-011`; prueba de carga límite con **200 turnos** persistidos y recargados bajo cota estricta de `2 s`. | `RepositorioTurnosCsvTest#falloEnInicializacionDePrimeraEjecucionNoDejaArchivosHuerfanos`, `RepositorioTurnosCsvTest#interrupcionControladaRevierteCambiosSinEstadosParciales`, `RepositorioTurnosCsvTest#interrupcionEnPrimerGuardadoNoDejaArchivoHuerfano`, `RepositorioTurnosCsvTest#conservaSecuenciaYEvitaReutilizacionDeIdsTrasReinicio`, `RepositorioTurnosCsvTest#rendimientoConDoscientosTurnos`, `TurnoServiceTest#falloDePersistenciaRevierteEstadoEnMemoria`, `IntegracionSistemaTest#verificaInterrupcionControladaCv09`, `RendimientoSistemaTest#operacionesNormalesConDoscientosTurnosBajoDosSegundos`, `SgtControllerTest#falloDePersistenciaInformaErrorYConservaVistasConsistentes` | Reversión completa en disco y memoria sin archivos huérfanos, `.tmp` ni `.bak`, y sin mostrar confirmación falsa en UI (`ERROR DE PERSISTENCIA`). Operaciones y recarga con 200 turnos completan en `0.401 s` (muy por debajo de `2 s`). |

### 3.6 Separación de capas (`RNF-M01`)

- **Archivo:** [`ArquitecturaCapasTest.java`](../src/test/java/mx/uady/arquitectura/ArquitecturaCapasTest.java) (4 pruebas).
- **Mecanismo:** Inspección directa del `constant pool` (`CONSTANT_Class`) de los archivos `.class` compilados en `target/classes/mx/uady`, verificando que:
  1. `mx.uady.dominio` no referencia `aplicacion`, `persistencia`, `interfaz`, `javafx.*`, `org.apache.commons.*`, `java.io.*`, `java.nio.*` ni `java.net.*`.
  2. `mx.uady.persistencia` no referencia `aplicacion`, `interfaz` ni `javafx.*`.
  3. `mx.uady.aplicacion` no referencia `interfaz`, `javafx.*`, `org.apache.commons.*` ni `java.nio.file.*`.
  4. `mx.uady.interfaz` no referencia directamente `persistencia` ni `org.apache.commons.*`.
