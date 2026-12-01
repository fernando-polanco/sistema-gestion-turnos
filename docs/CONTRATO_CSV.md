# Contrato de Persistencia CSV — SGT

## 1. Ubicación y codificación (`RD-01`, `SCRUM-32`)

Los archivos de persistencia local se almacenan en la carpeta `datos/` en la raíz del proyecto (excluida del repositorio mediante `.gitignore` por ser estado operativo mutable en ejecución), utilizando codificación **UTF-8**, delimitador coma (`,`) y salto de línea `\n`, gestionados mediante **Apache Commons CSV**.

- `datos/turnos.csv` — Registro completo de turnos (en espera, en atención, atendidos y cancelados) y su relación vigente con ventanillas.
- `datos/secuencia.csv` — Último número secuencial emitido por el sistema.

---

## 2. Esquema de `datos/turnos.csv`

### Encabezado obligatorio
```csv
id,secuencia,fecha_hora_registro,estado,ventanilla_asignada
```

### Campos
| Columna | Tipo / Formato | Restricciones |
|---|---|---|
| `id` | Texto no vacío | Único en todo el archivo. Sin saltos de línea ni espacios extremos. |
| `secuencia` | Entero positivo (`long > 0`) | Único en todo el archivo. Debe ser `<= ultima_secuencia` de `secuencia.csv`. |
| `fecha_hora_registro` | `ISO_LOCAL_DATE_TIME` (`yyyy-MM-dd'T'HH:mm:ss[.SSSSSSSSS]`) | Obligatorio y parseable con `LocalDateTime.parse`. |
| `estado` | Enumeración exacta: `EN_ESPERA`, `EN_ATENCION`, `ATENDIDO`, `CANCELADO` | Obligatorio. |
| `ventanilla_asignada` | `V01`, `V02`, `V03` o vacío (`""`) | Obligatorio (`V01`–`V03`) cuando `estado` es `EN_ATENCION` o `ATENDIDO`. Debe estar vacío (`""`) cuando `estado` es `EN_ESPERA` o `CANCELADO`. |

### Invariantes de relación (`SCRUM-35`)
- No puede existir más de un turno en estado `EN_ATENCION` asignado a la misma ventanilla.
- La disponibilidad de `V01`, `V02` y `V03` se deriva de los turnos en estado `EN_ATENCION`.
- Los turnos `ATENDIDO` y `CANCELADO` permanecen en `turnos.csv` para consulta histórica (`CV-10`).

---

## 3. Esquema de `datos/secuencia.csv`

### Encabezado obligatorio
```csv
ultima_secuencia
```

### Reglas
- Debe contener exactamente **un** registro de datos.
- El valor debe ser un entero no negativo (`long >= 0`) formado únicamente por dígitos ASCII.
- Permite garantizar que los identificadores (`T-001`, `T-002`, ...) y secuencias nunca se reutilicen después de reiniciar el sistema (`CV-08`).

---

## 4. Puerto `TurnoRepository` y estrategia de integridad

- **Puerto**: [`TurnoRepository`](../src/main/java/mx/uady/persistencia/TurnoRepository.java)
- **Instantánea inmutable**: [`EstadoPersistido`](../src/main/java/mx/uady/persistencia/EstadoPersistido.java)
- **Adaptador CSV**: [`RepositorioTurnosCsv`](../src/main/java/mx/uady/persistencia/RepositorioTurnosCsv.java)

### Arranque y carga estricta (`SCRUM-34`, `SCRUM-35`, `RD-03`)
- **Primera ejecución**: Si la carpeta `datos/` no existe, o si existe vacía sin ninguno de los dos archivos (`turnos.csv` y `secuencia.csv`), el sistema crea automáticamente la carpeta `datos/` y ambos archivos base de forma atómica en estado inicial vacío (`ultima_secuencia = 0` y encabezados sin filas en `turnos.csv`), arrancando con normalidad.
- **Datos dañados, incompletos o ilegibles (`RD-03`)**: Si existe uno de los archivos pero falta el otro, si algún archivo está vacío (0 bytes), no es legible, los encabezados no coinciden exactamente, hay columnas faltantes/sobrantes, formatos inválidos o violaciones a las invariantes del dominio, se lanza `ExcepcionPersistencia` sin sobrescribir ni alterar los archivos existentes en disco y la interfaz muestra la pantalla de error.

### Escritura atómica y reversión (`SCRUM-37`, `RD-02`, `CV-09`)
1. Se valida la consistencia completa del estado mediante `GestorTurnos.reconstruir(...)` antes de escribir.
2. Se generan archivos temporales (`.csv.tmp`) dentro de `datos/` para ambos archivos.
3. Se crean respaldos temporales (`.csv.bak`) de los archivos previos existentes.
4. Se aplican movimientos atómicos (`ATOMIC_MOVE` con respaldo a `REPLACE_EXISTING`) sobre `turnos.csv` y `secuencia.csv`.
5. Ante cualquier error de E/S o interrupción controlada entre pasos, se restauran los respaldos previos (o se elimina el archivo recién creado si no existía antes) y se lanza `ExcepcionPersistencia`, impidiendo estados parciales.
