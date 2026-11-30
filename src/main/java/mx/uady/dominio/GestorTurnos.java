package mx.uady.dominio;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Motor del dominio que gestiona el registro de turnos, la cola única FIFO
 * y las tres ventanillas fijas (V01–V03).
 */
public final class GestorTurnos {

    private static final Comparator<Turno> POR_SECUENCIA = Comparator.comparingLong(Turno::secuencia);

    private final Map<String, Turno> turnosPorId;
    private final Clock reloj;
    private long ultimaSecuencia;

    /**
     * Crea un gestor vacío con el reloj del sistema.
     */
    public GestorTurnos() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Crea un gestor vacío con un reloj configurable.
     *
     * @param reloj fuente de fecha y hora para los registros.
     */
    public GestorTurnos(Clock reloj) {
        if (reloj == null) {
            throw new ExcepcionDominio("El reloj del gestor de turnos es obligatorio.");
        }
        this.reloj = reloj;
        this.turnosPorId = new LinkedHashMap<>();
        this.ultimaSecuencia = 0L;
    }

    /**
     * Registra un nuevo turno con identificador único, secuencia creciente, fecha/hora actual
     * y estado inicial {@link EstadoTurno#EN_ESPERA} (RF-02, RN-01, RN-02).
     *
     * @return turno recién creado e incorporado al final de la cola.
     */
    public Turno registrarTurno() {
        long nuevaSecuencia = ultimaSecuencia + 1;
        String nuevoId = formatearId(nuevaSecuencia);
        while (turnosPorId.containsKey(nuevoId)) {
            nuevaSecuencia++;
            nuevoId = formatearId(nuevaSecuencia);
        }

        Turno nuevoTurno = Turno.registrar(nuevoId, nuevaSecuencia, LocalDateTime.now(reloj));
        ultimaSecuencia = nuevaSecuencia;
        turnosPorId.put(nuevoTurno.id(), nuevoTurno);
        return nuevoTurno;
    }

    private static String formatearId(long secuencia) {
        return String.format("T-%03d", secuencia);
    }

    /**
     * Devuelve la fila actual de turnos en estado {@link EstadoTurno#EN_ESPERA}
     * ordenados ascendentemente por secuencia de llegada (RF-03, RN-01, RN-02).
     *
     * @return lista inmutable de turnos en espera en orden FIFO.
     */
    public List<Turno> consultarFilaEspera() {
        return turnosPorId.values().stream()
                .filter(turno -> turno.estado() == EstadoTurno.EN_ESPERA)
                .sorted(POR_SECUENCIA)
                .toList();
    }

    /**
     * Selecciona sin modificar el estado el siguiente turno pendiente según orden FIFO
     * (menor secuencia en espera).
     *
     * @return siguiente turno en espera, o vacío si la fila está vacía.
     */
    public Optional<Turno> obtenerSiguienteEnEspera() {
        return turnosPorId.values().stream()
                .filter(turno -> turno.estado() == EstadoTurno.EN_ESPERA)
                .min(POR_SECUENCIA);
    }

    /**
     * Busca un turno por su identificador.
     *
     * @param idTurno identificador del turno.
     * @return turno encontrado o vacío si no existe.
     * @throws ExcepcionDominio si el identificador es nulo o vacío.
     */
    public Optional<Turno> consultarTurno(String idTurno) {
        if (idTurno == null || idTurno.isBlank()) {
            throw new ExcepcionDominio("El identificador del turno no puede estar vacío.");
        }
        return Optional.ofNullable(turnosPorId.get(idTurno.strip()));
    }

    /**
     * Devuelve todos los turnos registrados en el sistema ordenados por secuencia ascendente.
     *
     * @return lista inmutable de todos los turnos.
     */
    public List<Turno> consultarTurnos() {
        return turnosPorId.values().stream()
                .sorted(POR_SECUENCIA)
                .toList();
    }

    /**
     * Devuelve el último número secuencial utilizado por el motor.
     *
     * @return última secuencia generada ({@code 0} si aún no se registran turnos).
     */
    public long ultimaSecuencia() {
        return ultimaSecuencia;
    }
}
