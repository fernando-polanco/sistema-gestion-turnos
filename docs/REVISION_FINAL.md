# Revisión Final del Código y Alcance — SGT v1.0.0 (`SCRUM-55`, `RNF-M05`)

## 1. Verificación de criterios de aceptación global (`REQUISITOS.md` §11)

1. **Operaciones `RF-01` a `RF-12` ejecutables desde la interfaz:** Cumplido mediante [`sgt-principal.fxml`](../src/main/resources/mx/uady/interfaz/sgt-principal.fxml) y [`SgtController`](../src/main/java/mx/uady/interfaz/SgtController.java), verificados en [`SgtControllerTest`](../src/test/java/mx/uady/interfaz/SgtControllerTest.java).
2. **Consistencia FIFO e invariantes con 3 ventanillas activas:** Cumplido en [`GestorTurnos`](../src/main/java/mx/uady/dominio/GestorTurnos.java) y verificado en `GestorTurnosTest` e `IntegracionSistemaTest` (`CV-01`–`CV-06`).
3. **Supervivencia ante cierre y reinicio normal:** Cumplido en [`RepositorioTurnosCsv`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java) sobre `datos/turnos.csv` y `datos/secuencia.csv`, verificado en `CV-07`–`CV-09`.
4. **Batería automatizada ejecutable con JUnit 6 y Maven Surefire:** Cumplido con `mvn test` (46 pruebas en dominio, persistencia, aplicación, integración, rendimiento y arquitectura).
5. **Legibilidad, separación de responsabilidades y trazabilidad:** Verificado mediante inspección estática, [`ArquitecturaCapasTest`](../src/test/java/mx/uady/arquitectura/ArquitecturaCapasTest.java) y [MATRIZ_TRAZABILIDAD.md](MATRIZ_TRAZABILIDAD.md).
6. **Respeto estricto al alcance excluido (`REQUISITOS.md` §2.3):** No se agregaron prioridades, alta/baja dinámica de ventanillas, autenticación, roles, datos personales, métricas ni acceso multiusuario remoto.

---

## 2. Oportunidades reales de mejora identificadas (`RNF-M05`, `RC-06`)

De acuerdo con `RNF-M05` y `RC-06`, se documentan oportunidades de mejora reales detectadas en la revisión de la versión `1.0.0`, sin alterar el alcance funcional acordado:

1. **Reescritura incremental o compactación en persistencia CSV:** Actualmente `RepositorioTurnosCsv.guardar` reescribe íntegramente `turnos.csv` en cada operación. Con hasta 200 turnos responde holgadamente por debajo de 2 s (`RNF-P01`), pero ante historiales de miles de registros en versiones futuras convendría indexar o usar un almacenamiento transaccional embebido (p. ej., SQLite) manteniendo intacto el puerto `TurnoRepository`.
2. **Propiedades observables o modelo de vista dedicado en `SgtController`:** Las tarjetas `V01`–`V03` se actualizan mediante un `switch` directo sobre `cardV01`–`cardV03`. Encapsular cada tarjeta en un componente FXML reutilizable (`VentanillaCard`) o un mapa indexado por `IdVentanilla` reduciría el código repetitivo del controlador.
3. **Configuración externa de la ruta de datos:** `Main` instancia `RepositorioTurnosCsv()` con la ruta por defecto `datos/`. Permitir inyectar una ruta mediante propiedad de sistema o argumento opcional facilitaría pruebas manuales aisladas en demostraciones sin tocar los archivos de producción en `datos/`.
4. **Empaquetado autónomo con runtime JavaFX:** Actualmente la ejecución gráfica usa `mvn javafx:run` (con las dependencias gestionadas por Maven). Para distribución a equipos sin Maven instalado en el futuro, convendría generar una imagen nativa/autocontenida con `jpackage`.

