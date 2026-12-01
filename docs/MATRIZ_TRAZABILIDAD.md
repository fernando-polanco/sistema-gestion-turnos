# Matriz de Trazabilidad — Sistema de Gestión de Turnos Universitarios (SGT)

Documento de trazabilidad completo (`SCRUM-11`, `SCRUM-57`, Sprint 4 `v1.0.0`), que vincula los requisitos de [REQUISITOS.md](../REQUISITOS.md) y los casos de verificación de referencia (`CV-01`–`CV-10`) con su implementación en código y sus pruebas automatizadas.

---

## 1. Requisitos Funcionales (`RF-01` a `RF-12`)

| ID | Descripción breve | Implementación | Pruebas automatizadas | Estado |
|---|---|---|---|---|
| **RF-01** | Consultar ventanillas `V01`, `V02`, `V03` y ocupación | `GestorTurnos.consultarVentanillas`, `TurnoService.consultarVentanillas`, `SgtController` (`cardV01`–`cardV03`) | `GestorTurnosTest#asignarSiguienteTurnoRespetaFifoYVentanillas`, `TurnoServiceTest#flujoCompletoCasosDeUso`, `SgtControllerTest#cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos` | Implementado y probado |
| **RF-02** | Registrar turno con ID, secuencia única, fecha/hora y estado `En espera` | `Turno.registrar`, `GestorTurnos.registrarTurno`, `TurnoService.registrarTurno`, `SgtController.alRegistrarTurno` | `TurnoTest#registrarTurnoInicializaEstadoEnEspera`, `GestorTurnosTest#registrarTurnosGeneraIdentificadoresYSecuenciasCrecientes`, `SgtControllerTest#cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos` | Implementado y probado |
| **RF-03** | Consultar fila en orden ascendente de secuencia FIFO | `GestorTurnos.consultarFilaEspera`, `TurnoService.consultarFilaEspera`, `SgtController` (`tblFilaEspera`) | `GestorTurnosTest#ordenFifoDependeDeSecuenciaYExcluyeCanceladosYColaVacia`, `SgtControllerTest#cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos` | Implementado y probado |
| **RF-04** | Asignar siguiente turno de menor secuencia a ventanilla libre | `GestorTurnos.asignarSiguienteTurno`, `TurnoService.asignarSiguienteTurno`, `SgtController.alAsignarV01`–`V03` | `GestorTurnosTest#asignarSiguienteTurnoRespetaFifoYVentanillas`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest` | Implementado y probado |
| **RF-05** | Rechazar asignaciones con ventanilla ocupada o fila vacía sin alterar estado | `GestorTurnos.asignarSiguienteTurno`, `TurnoService.asignarSiguienteTurno` → `Rejected`, `SgtController` | `GestorTurnosTest#rechazarAsignacionesInvalidasSinAlterarEstado`, `TurnoServiceTest#rechazosYValidacionDeEntradas`, `SgtControllerTest` | Implementado y probado |
| **RF-06** | Finalizar atención en ventanilla y liberarla | `GestorTurnos.finalizarAtencion`, `TurnoService.finalizarAtencion`, `SgtController.alFinalizarV01`–`V03` | `GestorTurnosTest#finalizarAtencionLiberaVentanillaYPermiteNuevaAsignacion`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest` | Implementado y probado |
| **RF-07** | Rechazar finalización desde ventanilla libre sin alterar estado | `GestorTurnos.finalizarAtencion`, `TurnoService.finalizarAtencion` → `Rejected` | `GestorTurnosTest#rechazarFinalizacionInvalidaSinAlterarEstado`, `TurnoServiceTest#rechazosYValidacionDeEntradas` | Implementado y probado |
| **RF-08** | Cancelar turno pendiente (`En espera`) y excluirlo de la fila | `GestorTurnos.cancelarTurno`, `TurnoService.cancelarTurno`, `SgtController.alCancelarTurno` | `GestorTurnosTest#cancelarTurnoEnEsperaLoExcluyeDeFilaYLoConservaEnHistorial`, `SgtControllerTest` | Implementado y probado |
| **RF-09** | Rechazar cancelación de ID inexistente o no `En espera` | `GestorTurnos.cancelarTurno`, `EstadoTurno.validarTransicion`, `TurnoService.cancelarTurno` → `Rejected` | `GestorTurnosTest#rechazarCancelacionesInvalidasSinAlterarEstado`, `TurnoServiceTest#rechazosYValidacionDeEntradas` | Implementado y probado |
| **RF-10** | Consultar historial simple (todos los estados y cerrados) | `GestorTurnos.consultarTurnos`, `consultarHistorialTerminales`, `TurnoService`, `SgtController` (`tblHistorial`) | `GestorTurnosTest#consultarHistorialCompletoYTerminales`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10`, `SgtControllerTest` | Implementado y probado |
| **RF-11** | Persistir y recuperar estados, secuencias y asignaciones | `TurnoRepository`, `RepositorioTurnosCsv`, `EstadoPersistido`, `TurnoService.iniciar`, `Main` | `RepositorioTurnosCsvTest#primeraEjecucionCreaCarpetaYArchivosBaseVacios`, `RepositorioTurnosCsvTest#guardaYRecuperaTodosLosEstadosYVentanillas`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10` | Implementado y probado |
| **RF-12** | Confirmar éxitos, informar rechazos y no anunciar éxito ante fallo de guardado | `ResultadoOperacion` (`Confirmed`, `Rejected`, `PersistenceFailed`), `MensajesAplicacion`, `SgtController` | `TurnoServiceTest#falloDePersistenciaRevierteEstadoEnMemoria`, `IntegracionSistemaTest#verificaInterrupcionControladaCv09`, `SgtControllerTest#falloDePersistenciaInformaErrorYConservaVistasConsistentes` | Implementado y probado |

---

## 2. Casos de Verificación de Referencia (`CV-01` a `CV-10`)

| Caso | Escenario | Pruebas que lo verifican | Estado |
|---|---|---|---|
| **CV-01** | Registrar T1, T2, T3; asignar desde V02 y V01 | `GestorTurnosTest#asignarSiguienteTurnoRespetaFifoYVentanillas`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06` | Cubierto |
| **CV-02** | Con V02 ocupada, rechazar nueva asignación en V02 sin cambios | `GestorTurnosTest#rechazarAsignacionesInvalidasSinAlterarEstado`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest` | Cubierto |
| **CV-03** | Con 3 ventanillas ocupadas, no habilitar 4.ª atención | `GestorTurnosTest#rechazarAsignacionesInvalidasSinAlterarEstado`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06` | Cubierto |
| **CV-04** | Finalizar en V02 la libera y asigna siguiente pendiente | `GestorTurnosTest#finalizarAtencionLiberaVentanillaYPermiteNuevaAsignacion`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest` | Cubierto |
| **CV-05** | Cancelar turno en espera lo excluye de la siguiente asignación | `GestorTurnosTest#cancelarTurnoEnEsperaLoExcluyeDeFilaYLoConservaEnHistorial`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06`, `SgtControllerTest` | Cubierto |
| **CV-06** | Rechazar cancelación de turno `En atención` conservando ventanilla | `GestorTurnosTest#rechazarCancelacionesInvalidasSinAlterarEstado`, `IntegracionSistemaTest#verificaEscenariosOperativosCv01ACv06` | Cubierto |
| **CV-07** | Reiniciar recuperando estados, asignaciones activas y secuencia | `RepositorioTurnosCsvTest#guardaYRecuperaTodosLosEstadosYVentanillas`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10` | Cubierto |
| **CV-08** | Reiniciar sin reutilizar identificadores ni secuencias previas | `RepositorioTurnosCsvTest#conservaSecuenciaYEvitaReutilizacionDeIdsTrasReinicio`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10` | Cubierto |
| **CV-09** | Interrumpir guardado controlado sin éxito falso ni relaciones parciales | `RepositorioTurnosCsvTest#interrupcionControladaRevierteCambiosSinEstadosParciales`, `IntegracionSistemaTest#verificaInterrupcionControladaCv09`, `SgtControllerTest#falloDePersistenciaInformaErrorYConservaVistasConsistentes` | Cubierto |
| **CV-10** | Consultar turnos `Atendido` y `Cancelado` en historial | `GestorTurnosTest#consultarHistorialCompletoYTerminales`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10`, `SgtControllerTest` | Cubierto |

---

## 3. Reglas de Negocio (`RN-01`–`RN-10`), Interfaz (`RI-01`–`RI-03`) y Datos (`RD-01`–`RD-03`)

| ID | Regla / Requisito | Mecanismo en código | Verificación |
|---|---|---|---|
| **RN-01, RN-02** | Cola única FIFO por secuencia creciente | `GestorTurnos.POR_SECUENCIA`, `registrarTurno`, `consultarFilaEspera` | `GestorTurnosTest#ordenFifoDependeDeSecuenciaYExcluyeCanceladosYColaVacia` |
| **RN-03** | Tres ventanillas fijas `V01`–`V03` | Enum `IdVentanilla` | `IdVentanillaYVentanillaTest#existenTresVentanillasFijas` |
| **RN-04, RN-05, RN-06** | 1 turno `En atención` por ventanilla, sin duplicidad, inicio inmediato | `Ventanilla`, `GestorTurnos.reconstruir`, `GestorTurnos.asignarSiguienteTurno` | `IdVentanillaYVentanillaTest#ventanillaValidaIntegridadConTurno`, `GestorTurnosTest#reconstruirValidaIntegridadYNoReutilizaSecuencias` |
| **RN-07, RN-08, RN-09** | Transiciones permitidas y estados terminales irreversibles | `EstadoTurno.puedeTransicionarA`, `validarTransicion`, `Turno` | `TurnoTest#rechazaTransicionesInvalidas`, `GestorTurnosTest#rechazarCancelacionesInvalidasSinAlterarEstado` |
| **RN-10** | Asignación sobre fila vacía no altera datos | `GestorTurnos.asignarSiguienteTurno` | `GestorTurnosTest#rechazarAsignacionesInvalidasSinAlterarEstado` |
| **RI-01** | Controles visibles para todas las operaciones | `sgt-principal.fxml`, `SgtController` | `SgtControllerTest#cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos` |
| **RI-02** | Visualización consistente y actualización de vistas | `SgtController.sincronizarVistas`, `alActualizar` | `SgtControllerTest#cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos` |
| **RI-03** | Etiquetas en español diferenciando `Asignar siguiente`, `Finalizar` y `Cancelar` | `sgt-principal.fxml` | `SgtControllerTest#cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos` |
| **RD-01** | Almacenamiento local sin red ni cuentas | `ContratoCsv` (`datos/turnos.csv`, `datos/secuencia.csv`), `RepositorioTurnosCsv` | `RepositorioTurnosCsvTest#configuracionPorDefectoApuntaACarpetaDatos`, `RepositorioTurnosCsvTest#primeraEjecucionCreaCarpetaYArchivosBaseVacios`, `IntegracionSistemaTest#verificaPrimeraEjecucionCreaEstructuraBaseYArrancaNormalmente` |
| **RD-02** | Integridad de operación ante fallo de guardado | Respaldos/reversión en `RepositorioTurnosCsv` + restauración en memoria en `TurnoService` | `RepositorioTurnosCsvTest#interrupcionControladaRevierteCambiosSinEstadosParciales`, `TurnoServiceTest#falloDePersistenciaRevierteEstadoEnMemoria` |
| **RD-03** | Validación estricta al iniciar sin sobrescribir archivos dañados o incompletos | `RepositorioTurnosCsv.cargar`, `TurnoService.iniciar`, `SgtApplication` | `RepositorioTurnosCsvTest#rechazaArchivoFaltanteSinSobrescribirExistente`, `RepositorioTurnosCsvTest#rechazaCsvCorruptosOMalformadosSinSobrescribir`, `IntegracionSistemaTest#verificaArranqueSeguroAnteCsvDanadoRd03` |

---

## 4. Requisitos No Funcionales (`RNF`) y Restricciones (`RC`)

| ID | Criterio | Evidencia / Cobertura | Estado |
|---|---|---|---|
| **RNF-U01** | Operabilidad completa desde interfaz gráfica | `Main`, `SgtApplication`, `sgt-principal.fxml`, `SgtController` | Implementado y probado |
| **RNF-U02** | Mensajes útiles en español con identificador implicado | `MensajesAplicacion`, `ExcepcionDominio`, `SgtController` | Implementado y probado |
| **RNF-U03** | Estados distinguibles mediante texto y estilo visual | `sgt-principal.fxml`, `sgt-estilos.css`, `EstadoTurno.etiqueta` | Implementado y probado |
| **RNF-U04** | Confirmación explícita previa antes de cancelar turno pendiente | `ConfirmadorCancelacion`, `SgtController.alCancelarTurno` | Implementado y probado |
| **RNF-S01** | Reglas de negocio aplicadas en lógica de dominio | `Turno`, `EstadoTurno`, `Ventanilla`, `GestorTurnos` | Implementado y probado |
| **RNF-S02, RNF-S03** | Sin secretos embebidos y operación 100 % local | Revisión de repositorio y persistencia en `datos/` | Cumplido |
| **RNF-S04** | Validación y saneamiento seguro de entradas | `IdVentanilla.desdeTexto`, `GestorTurnos.validarIdEntrada`, `RepositorioTurnosCsv` | Implementado y probado |
| **RNF-M01** | Separación estricta de responsabilidades por capas | `ArquitecturaCapasTest` sobre clases compiladas en `target/classes` | Implementado y verificado |
| **RNF-M02, RNF-M03, RNF-M04** | Estándar, pruebas automatizadas JUnit 6 y documentación | `mvn test`, `README.md`, `ARQUITECTURA.md`, `CONTRATO_CSV.md` | Cumplido |
| **RNF-M05** | Revisión final de oportunidades reales de mejora | [REVISION_FINAL.md](REVISION_FINAL.md) | Cumplido |
| **RNF-R01** | Recuperación íntegra tras cierre normal | `RepositorioTurnosCsvTest`, `IntegracionSistemaTest#verificaPersistenciaReinicioEHistorialCv07Cv08Cv10` | Implementado y probado |
| **RNF-R02** | Integridad ante rechazos | `GestorTurnosTest`, `TurnoServiceTest`, `SgtControllerTest` | Implementado y probado |
| **RNF-P01** | Respuesta ≤ 2 s con hasta 200 turnos | `RepositorioTurnosCsvTest#rendimientoConDoscientosTurnos`, `RendimientoSistemaTest#operacionesNormalesConDoscientosTurnosBajoDosSegundos` | Implementado y probado |
| **RC-01 a RC-07** | Restricciones de alcance local, 3 ventanillas fijas y herramientas Maven/JDK 21 | `pom.xml`, `IdVentanilla`, `RepositorioTurnosCsv`, `README.md` | Cumplido |
