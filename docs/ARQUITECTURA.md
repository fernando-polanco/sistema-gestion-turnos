# Arquitectura por Capas — SGT

## 1. Estructura de paquetes (`mx.uady`)

El proyecto sigue una separación por capas para mantener la lógica de negocio aislada de la interfaz gráfica y del almacenamiento local (`RNF-M01`):

| Capa | Paquete | Responsabilidad | Dependencias permitidas |
|---|---|---|---|
| **Dominio** | `mx.uady.dominio` | Modelo inmutable (`Turno`, `Ventanilla`), estados (`EstadoTurno`), ventanillas fijas (`IdVentanilla`), validaciones del ciclo de vida, cola única FIFO y motor de atención (`GestorTurnos`). | Ninguna dependencia externa (solo JDK estándar). Sin JavaFX ni I/O. |
| **Aplicación** | `mx.uady.aplicacion` | Orquestación de casos de uso (`TurnoService`), instantánea observable (`EstadoSistema`), mensajes centralizados en español (`MensajesAplicacion`) y resultados tipados (`Confirmed`, `Rejected`, `PersistenceFailed`). | `mx.uady.dominio`, `mx.uady.persistencia` |
| **Persistencia** | `mx.uady.persistencia` | Puerto `TurnoRepository`, instantánea `EstadoPersistido`, contrato `ContratoCsv` y adaptador `RepositorioTurnosCsv` en `datos/` con Apache Commons CSV (Sprint 2). | `mx.uady.dominio` |
| **Interfaz** | `mx.uady.interfaz` | Vistas JavaFX (FXML/CSS) y controladores delgados (Sprint 4). | `mx.uady.aplicacion`, `mx.uady.dominio` |

## 2. Reglas de negocio e invariantes del dominio

- **Cola única FIFO (`RN-01`, `RN-02`)**: Los turnos pendientes comparten una única cola y se ordenan estrictamente por una secuencia creciente asignada al registrarlos (`secuencia`), nunca por orden alfabético del identificador ni por precisión del reloj.
- **Tres ventanillas fijas (`RN-03`, `RC-03`)**: Solo existen `V01`, `V02` y `V03`.
- **Integridad de asignación (`RN-04`, `RN-05`, `RN-06`)**: Una ventanilla solo puede atender un turno `En atención` a la vez, y un turno no puede estar asignado simultáneamente a más de una ventanilla.
- **Inmutabilidad y atomicidad (`RNF-R02`)**: `Turno` y `Ventanilla` son registros inmutables (`record`). Toda validación ocurre antes de actualizar el estado interno de `GestorTurnos`, de modo que cualquier operación rechazada lanza `ExcepcionDominio` sin modificar los datos ni el orden de la fila.
- **Ciclo de vida del turno**:
  - `EN_ESPERA` → `EN_ATENCION` (al asignar a ventanilla libre)
  - `EN_ESPERA` → `CANCELADO` (estado terminal)
  - `EN_ATENCION` → `ATENDIDO` (estado terminal, al finalizar atención)

## 3. Persistencia y trazabilidad

- Persistencia local en `datos/turnos.csv` y `datos/secuencia.csv`: [CONTRATO_CSV.md](CONTRATO_CSV.md).
- Trazabilidad de requisitos, casos de verificación (`CV-01`–`CV-10`) y pruebas: [MATRIZ_TRAZABILIDAD.md](MATRIZ_TRAZABILIDAD.md).

## 4. Ejecución de pruebas

```bash
mvn test
```
