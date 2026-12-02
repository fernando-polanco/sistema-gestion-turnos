# Sistema de Gestión de Turnos Universitarios (SGT) — v1.0.0

Aplicación de escritorio local para administrar una cola única de turnos universitarios con disciplina **FIFO** y tres ventanillas lógicas fijas (`V01`, `V02` y `V03`), con persistencia local atómica en CSV.

## Integrantes del equipo
- Basto Chavarría Joel Humberto
- Basulto Camara José Luis
- Osorno Herrera José Alberto
- Polanco Casares Fernando

---

## Gestion de responsabilidades

Para desarrollar este proyecto nos apoyamos de la herramienta [Jira](https://construction-project.atlassian.net).

---

## Historial de control de versiones

Usamos Git/GitHub para el manejo de control de versiones.

Link al repositorio [sistema-gestion-turnos](https://github.com/fernando-polanco/sistema-gestion-turnos).

---

## Requisitos del entorno
- **JDK 21** (con soporte de escritorio para JavaFX 21)
- **Apache Maven 3.9+**

---

## Instalación, compilación, pruebas y ejecución

### 1. Compilar y ejecutar la batería completa de pruebas (JUnit 6 + Maven Surefire)
```bash
mvn clean test
```
Ejecuta las **47 pruebas automatizadas** distribuidas en 10 suites (dominio, persistencia, aplicación, integración, rendimiento, interfaz JavaFX y arquitectura). Consulta las instrucciones detalladas, resultados y evidencias de casos normales, inválidos y límite en [docs/PRUEBAS.md](docs/PRUEBAS.md).

### 2. Empaquetar la versión `1.0.0`
```bash
mvn clean package
```

### 3. Ejecutar la aplicación gráfica JavaFX
Mediante el plugin oficial de JavaFX:
```bash
mvn javafx:run
```
O mediante `exec-maven-plugin`:
```bash
mvn exec:java
```

---

## Estructura del proyecto por capas

- `mx.uady` ([`Main`](src/main/java/mx/uady/Main.java)): raíz de composición que conecta persistencia, servicio e interfaz.
- `mx.uady.dominio`: modelo inmutable (`Turno`, `Ventanilla`), estados (`EstadoTurno`), ventanillas fijas (`IdVentanilla`), cola única FIFO, validaciones del ciclo de vida y motor (`GestorTurnos`). Sin dependencias externas ni de JavaFX/E/S.
- `mx.uady.persistencia`: puerto `TurnoRepository`, contrato `ContratoCsv`, instantánea `EstadoPersistido` y adaptador `RepositorioTurnosCsv` con Apache Commons CSV.
- `mx.uady.aplicacion`: servicio `TurnoService`, resultados tipados (`Confirmed`, `Rejected`, `PersistenceFailed`), `EstadoSistema` y catálogo centralizado de mensajes en español (`MensajesAplicacion`).
- `mx.uady.interfaz`: aplicación JavaFX (`SgtApplication`), vista FXML y estilos CSS (`src/main/resources/mx/uady/interfaz/`), y controlador delgado (`SgtController`).

### Documentación técnica complementaria
- [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) — Arquitectura por capas e invariantes de dominio.
- [docs/CONTRATO_CSV.md](docs/CONTRATO_CSV.md) — Esquema CSV, validación estricta y atomicidad.
- [docs/MATRIZ_TRAZABILIDAD.md](docs/MATRIZ_TRAZABILIDAD.md) — Matriz de cumplimiento de requisitos (`RF`, `RN`, `RNF`, `RI`, `RD`, `RC` y `CV-01`–`CV-10`) e **incumplimientos conocidos**.
- [docs/PRUEBAS.md](docs/PRUEBAS.md) — Instrucciones de ejecución, resultados (`47/47`) y evidencias de casos normales, inválidos y límite.
- [docs/REVISION_FINAL.md](docs/REVISION_FINAL.md) — Estándar de codificación (**Google Java Style Guide**), revisión final de calidad con hallazgos y oportunidades de refactorización (sin implementar).

---

## Persistencia local en CSV (`datos/`)

Los datos se almacenan localmente en la carpeta `datos/` en la raíz del proyecto, en codificación UTF-8:
- `datos/turnos.csv`: turnos registrados, fecha/hora ISO-8601, estado y ventanilla asignada.
- `datos/secuencia.csv`: último número secuencial emitido para impedir la reutilización de identificadores tras reiniciar.

La carpeta `datos/` está excluida del control de versiones (`.gitignore`) por tratarse de archivos de estado operativo local que cambian continuamente durante la ejecución. En la **primera ejecución**, si la carpeta `datos/` o ambos archivos CSV no existen todavía, el sistema crea automáticamente la estructura base en estado inicial vacío (`secuencia = 0` y lista de turnos vacía) y arranca con normalidad. Ante errores de escritura, la persistencia revierte cambios mediante archivos temporales y respaldos sin dejar estados parciales; ante archivos existentes dañados, incompletos o ilegibles al iniciar (`RD-03`), el sistema muestra la pantalla de error sin sobrescribir los datos existentes.

---

## Alcance funcional (`v1.0.0`)

**Incluido:**
- Registro de turnos en cola única FIFO (`En espera`) con secuencia creciente e identificador único.
- Consulta de las tres ventanillas fijas (`V01`, `V02`, `V03`), fila de espera e historial (todos los estados y cerrados `Atendido`/`Cancelado`).
- Asignación automática del siguiente turno FIFO a la ventanilla libre con prioridad `V01 > V02 > V03` (esperando en cola si las tres están ocupadas hasta que se libere una), finalización de atención y cancelación de turnos pendientes previa confirmación explícita.
- Mensajes claros en español para confirmaciones, rechazos y fallos de persistencia.

**Excluido (conforme al ERS):**
Prioridades de atención, gestión dinámica de ventanillas, múltiples sedes, concurrencia multiusuario, autenticación/roles, captura de datos personales, notificaciones externas, métricas/reportes avanzados o filtros complejos.

---

## Desempeño (`RNF-P01`) y estándar de código (`RNF-M02`)
- **Desempeño:** Las pruebas automatizadas en [`RendimientoSistemaTest`](src/test/java/mx/uady/integracion/RendimientoSistemaTest.java) y [`RepositorioTurnosCsvTest`](src/test/java/mx/uady/persistencia/RepositorioTurnosCsvTest.java) verifican cargas de 200 turnos persistidos respondiendo por debajo de 2 segundos (`~1.1–1.2 s` en Windows 11 / JDK 21 y `0.401 s` en macOS / JDK 21 target).
- **Estándar de codificación:** El proyecto toma como referencia **Google Java Style Guide**; las brechas detectadas en la auditoría final (indentación de 4 espacios, líneas > 100 columnas, agrupación de `import`, Javadoc en métodos auxiliares/FXML y ausencia de plugin Checkstyle) están documentadas en [docs/REVISION_FINAL.md](docs/REVISION_FINAL.md).
