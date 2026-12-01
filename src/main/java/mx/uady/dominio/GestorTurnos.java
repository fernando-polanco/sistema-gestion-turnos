package mx.uady.dominio;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Motor del dominio que gestiona el registro de turnos, la cola única FIFO,
 * la asignación automática a las tres ventanillas fijas (V01–V03) con prioridad
 * {@code V01 > V02 > V03}, la cancelación de turnos en espera, la consulta histórica
 * y la finalización de atención.
 *
 * <p>Garantiza todas las invariantes de negocio: orden FIFO por secuencia monotónica,
 * unicidad de identificadores y secuencias, máximo un turno en atención por ventanilla,
 * un turno asignado como máximo a una ventanilla e integridad ante operaciones rechazadas.</p>
 */
public final class GestorTurnos {

    private static final Comparator<Turno> POR_SECUENCIA = Comparator.comparingLong(Turno::secuencia);

    private final Map<String, Turno> turnosPorId;
    private final Map<IdVentanilla, Ventanilla> ventanillas;
    private final Clock reloj;
    private long ultimaSecuencia;

    /**
     * Crea un gestor vacío con las tres ventanillas libres y el reloj del sistema.
     */
    public GestorTurnos() {
        this(Clock.systemDefaultZone());
    }

    /**
     * Crea un gestor vacío con un reloj configurable (útil para pruebas deterministas).
     *
     * @param reloj fuente de fecha y hora para los registros.
     */
    public GestorTurnos(Clock reloj) {
        if (reloj == null) {
            throw new ExcepcionDominio("El reloj del gestor de turnos es obligatorio.");
        }
        this.reloj = reloj;
        this.turnosPorId = new LinkedHashMap<>();
        this.ventanillas = crearVentanillasLibres();
        this.ultimaSecuencia = 0L;
    }

    private GestorTurnos(
            Map<String, Turno> turnosPorId,
            Map<IdVentanilla, Ventanilla> ventanillas,
            long ultimaSecuencia,
            Clock reloj
    ) {
        this.turnosPorId = turnosPorId;
        this.ventanillas = ventanillas;
        this.ultimaSecuencia = ultimaSecuencia;
        this.reloj = reloj;
    }

    /**
     * Resultado de finalizar una atención, incluyendo el turno atendido y el posible
     * turno que pasó automáticamente de la fila FIFO a atención.
     *
     * @param turnoFinalizado turno que pasó a estado {@link EstadoTurno#ATENDIDO}.
     * @param turnoAsignado   turno asignado automáticamente si había fila en espera.
     */
    public record ResultadoFinalizacion(Turno turnoFinalizado, Optional<Turno> turnoAsignado) {
    }

    /**
     * Reconstruye el estado del dominio validando todas las invariantes de integridad.
     *
     * @param turnos          colección de turnos recuperados.
     * @param ultimaSecuencia último número secuencial emitido (no debe reutilizarse).
     * @return instancia consistente de {@link GestorTurnos}.
     * @throws ExcepcionDominio si existen datos inválidos o inconsistencias entre turnos y ventanillas.
     */
    public static GestorTurnos reconstruir(Collection<Turno> turnos, long ultimaSecuencia) {
        return reconstruir(turnos, ultimaSecuencia, Clock.systemDefaultZone());
    }

    /**
     * Reconstruye el estado del dominio con un reloj específico y validación estricta.
     *
     * @param turnos          colección de turnos recuperados.
     * @param ultimaSecuencia último número secuencial emitido.
     * @param reloj           fuente de fecha y hora para nuevos registros.
     * @return instancia consistente de {@link GestorTurnos}.
     * @throws ExcepcionDominio si existen duplicados, secuencias inválidas o conflictos de ventanilla.
     */
    public static GestorTurnos reconstruir(
            Collection<Turno> turnos,
            long ultimaSecuencia,
            Clock reloj
    ) {
        if (turnos == null) {
            throw new ExcepcionDominio("La colección de turnos para reconstruir no puede ser nula.");
        }
        if (ultimaSecuencia < 0) {
            throw new ExcepcionDominio("La última secuencia no puede ser negativa.");
        }
        if (reloj == null) {
            throw new ExcepcionDominio("El reloj del gestor de turnos es obligatorio.");
        }

        Map<String, Turno> turnosCargados = new LinkedHashMap<>();
        Map<Long, String> idPorSecuencia = new LinkedHashMap<>();
        Map<IdVentanilla, Ventanilla> ventanillasCargadas = crearVentanillasLibres();

        for (Turno turno : turnos) {
            if (turno == null) {
                throw new ExcepcionDominio("No se permiten turnos nulos al reconstruir el dominio.");
            }
            if (turnosCargados.containsKey(turno.id())) {
                throw new ExcepcionDominio(
                        "Identificador de turno duplicado al reconstruir: " + turno.id() + ".");
            }
            if (idPorSecuencia.containsKey(turno.secuencia())) {
                throw new ExcepcionDominio(
                        "Secuencia duplicada (" + turno.secuencia() + ") para los turnos "
                                + idPorSecuencia.get(turno.secuencia()) + " y " + turno.id() + ".");
            }
            if (turno.secuencia() > ultimaSecuencia) {
                throw new ExcepcionDominio(
                        "La secuencia del turno " + turno.id() + " (" + turno.secuencia()
                                + ") supera la última secuencia registrada (" + ultimaSecuencia + ").");
            }

            turnosCargados.put(turno.id(), turno);
            idPorSecuencia.put(turno.secuencia(), turno.id());

            if (turno.estado() == EstadoTurno.EN_ATENCION) {
                IdVentanilla idVentanilla = turno.ventanillaAsignada();
                Ventanilla actual = ventanillasCargadas.get(idVentanilla);
                if (actual.estaOcupada()) {
                    throw new ExcepcionDominio(
                            "Conflicto de integridad: la ventanilla " + idVentanilla
                                    + " tiene más de un turno en atención ("
                                    + actual.turnoActual().id() + " y " + turno.id() + ").");
                }
                ventanillasCargadas.put(idVentanilla, Ventanilla.ocupada(idVentanilla, turno));
            }
        }

        return new GestorTurnos(turnosCargados, ventanillasCargadas, ultimaSecuencia, reloj);
    }

    private static Map<IdVentanilla, Ventanilla> crearVentanillasLibres() {
        Map<IdVentanilla, Ventanilla> mapa = new EnumMap<>(IdVentanilla.class);
        for (IdVentanilla id : IdVentanilla.values()) {
            mapa.put(id, Ventanilla.libre(id));
        }
        return mapa;
    }

    /**
     * Registra un nuevo turno con identificador único, secuencia creciente y fecha/hora actual.
     * Si existe alguna ventanilla libre, asigna automáticamente el siguiente turno FIFO
     * respetando la prioridad {@code V01 > V02 > V03}; si las tres ventanillas están ocupadas,
     * el turno permanece en {@link EstadoTurno#EN_ESPERA} al final de la fila (RF-02, RN-01, RN-02).
     *
     * @return estado actualizado del turno recién registrado ({@link EstadoTurno#EN_ATENCION}
     *         si fue asignado automáticamente o {@link EstadoTurno#EN_ESPERA} si quedó en fila).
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

        asignarAutomaticamenteDisponibles();
        return turnosPorId.get(nuevoTurno.id());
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
     * Devuelve el estado actual de las tres ventanillas fijas {@code V01}, {@code V02} y {@code V03}
     * (RF-01, RN-03).
     *
     * @return lista inmutable con las tres ventanillas en orden fijo.
     */
    public List<Ventanilla> consultarVentanillas() {
        return List.of(
                ventanillas.get(IdVentanilla.V01),
                ventanillas.get(IdVentanilla.V02),
                ventanillas.get(IdVentanilla.V03)
        );
    }

    /**
     * Consulta una ventanilla específica por su identificador.
     *
     * @param idVentanilla identificador de la ventanilla ({@code V01}, {@code V02} o {@code V03}).
     * @return estado actual de la ventanilla solicitada.
     * @throws ExcepcionDominio si el identificador es nulo.
     */
    public Ventanilla consultarVentanilla(IdVentanilla idVentanilla) {
        if (idVentanilla == null) {
            throw new ExcepcionDominio("Debe indicar una ventanilla válida (V01, V02 o V03).");
        }
        return ventanillas.get(idVentanilla);
    }

    /**
     * Finaliza la atención del turno actualmente asignado a la ventanilla indicada,
     * cambiándolo a {@link EstadoTurno#ATENDIDO} y liberando la ventanilla. Si hay turnos
     * en espera en la fila FIFO, asigna automáticamente el siguiente disponible respetando
     * la prioridad {@code V01 > V02 > V03} (RF-06, RF-07, RN-08).
     *
     * <p>Si la operación es rechazada, no se modifica ningún turno ni ventanilla.</p>
     *
     * @param idVentanilla ventanilla cuya atención se desea finalizar.
     * @return turno actualizado en estado {@link EstadoTurno#ATENDIDO}.
     * @throws ExcepcionDominio si la ventanilla es nula, está libre o presenta inconsistencia.
     */
    public Turno finalizarAtencion(IdVentanilla idVentanilla) {
        return finalizarAtencionYAsignar(idVentanilla).turnoFinalizado();
    }

    /**
     * Finaliza la atención del turno activo en la ventanilla indicada e intenta asignar
     * automáticamente el siguiente turno FIFO disponible, devolviendo ambos resultados.
     *
     * @param idVentanilla ventanilla cuya atención se desea finalizar.
     * @return resultado con el turno atendido y el turno asignado automáticamente si aplica.
     * @throws ExcepcionDominio si la ventanilla es nula, está libre o presenta inconsistencia.
     */
    public ResultadoFinalizacion finalizarAtencionYAsignar(IdVentanilla idVentanilla) {
        Ventanilla ventanilla = consultarVentanilla(idVentanilla);
        if (ventanilla.estaLibre()) {
            throw new ExcepcionDominio(
                    "La ventanilla " + idVentanilla
                            + " está libre y no tiene un turno en atención para finalizar.");
        }

        Turno turnoEnVentanilla = ventanilla.turnoActual();
        Turno turnoRegistrado = turnosPorId.get(turnoEnVentanilla.id());
        if (turnoRegistrado == null
                || turnoRegistrado.estado() != EstadoTurno.EN_ATENCION
                || !idVentanilla.equals(turnoRegistrado.ventanillaAsignada())) {
            throw new ExcepcionDominio(
                    "El turno " + turnoEnVentanilla.id()
                            + " no está activo en la ventanilla " + idVentanilla + ".");
        }

        Turno atendido = turnoRegistrado.finalizarAtencion();
        turnosPorId.put(atendido.id(), atendido);
        ventanillas.put(idVentanilla, Ventanilla.libre(idVentanilla));

        List<Turno> asignados = asignarAutomaticamenteDisponibles();
        Optional<Turno> siguienteAsignado = asignados.isEmpty()
                ? Optional.empty()
                : Optional.of(asignados.getFirst());
        return new ResultadoFinalizacion(atendido, siguienteAsignado);
    }

    /**
     * Cancela un turno únicamente si existe y su estado actual es {@link EstadoTurno#EN_ESPERA}
     * (RF-08, RF-09, RN-07, RN-09).
     *
     * <p>El turno pasa a {@link EstadoTurno#CANCELADO}, se excluye de la fila de espera y
     * permanece en el historial. Si la operación es rechazada, no se altera el estado.</p>
     *
     * @param idTurno identificador del turno a cancelar.
     * @return turno actualizado en estado {@link EstadoTurno#CANCELADO}.
     * @throws ExcepcionDominio si el identificador es inválido, no existe o no está en espera.
     */
    public Turno cancelarTurno(String idTurno) {
        String idNormalizado = validarIdEntrada(idTurno);
        Turno turno = turnosPorId.get(idNormalizado);

        if (turno == null) {
            throw new ExcepcionDominio(
                    "No existe ningún turno registrado con el identificador '" + idNormalizado + "'.");
        }

        if (estaAsignadoEnAlgunaVentanilla(turno.id())) {
            throw new ExcepcionDominio(
                    "El turno " + turno.id() + " está en atención en la ventanilla "
                            + turno.ventanillaAsignada() + " y no puede cancelarse.");
        }

        Turno cancelado = turno.cancelar();
        turnosPorId.put(cancelado.id(), cancelado);

        return cancelado;
    }

    /**
     * Busca un turno por su identificador.
     *
     * @param idTurno identificador del turno.
     * @return turno encontrado o vacío si no existe.
     * @throws ExcepcionDominio si el identificador es nulo, vacío o contiene caracteres inválidos.
     */
    public Optional<Turno> consultarTurno(String idTurno) {
        String idNormalizado = validarIdEntrada(idTurno);
        return Optional.ofNullable(turnosPorId.get(idNormalizado));
    }

    /**
     * Devuelve todos los turnos registrados en el sistema ordenados por secuencia ascendente
     * (RF-10).
     *
     * @return lista inmutable de todos los turnos.
     */
    public List<Turno> consultarTurnos() {
        return turnosPorId.values().stream()
                .sorted(POR_SECUENCIA)
                .toList();
    }

    /**
     * Devuelve el historial de turnos con estado terminal ({@link EstadoTurno#ATENDIDO} y
     * {@link EstadoTurno#CANCELADO}) ordenados por secuencia ascendente (SCRUM-8, SCRUM-31, CV-10).
     *
     * @return lista inmutable de turnos atendidos y cancelados.
     */
    public List<Turno> consultarHistorialTerminales() {
        return turnosPorId.values().stream()
                .filter(turno ->
                        turno.estado() == EstadoTurno.ATENDIDO
                                || turno.estado() == EstadoTurno.CANCELADO)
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

    /**
     * Recorre las ventanillas libres en orden estricto de prioridad ({@code V01 > V02 > V03})
     * y asigna el siguiente turno FIFO en espera mientras haya disponibilidad.
     */
    private List<Turno> asignarAutomaticamenteDisponibles() {
        List<Turno> asignados = new ArrayList<>();
        for (IdVentanilla idVentanilla : IdVentanilla.ordenPrioridad()) {
            Ventanilla ventanilla = ventanillas.get(idVentanilla);
            if (ventanilla.estaLibre()) {
                Optional<Turno> siguiente = obtenerSiguienteEnEspera();
                if (siguiente.isEmpty()) {
                    break;
                }
                asignados.add(asignarTurnoAVentanilla(siguiente.get(), idVentanilla));
            }
        }
        return List.copyOf(asignados);
    }

    private Turno asignarTurnoAVentanilla(Turno siguiente, IdVentanilla idVentanilla) {
        if (estaAsignadoEnAlgunaVentanilla(siguiente.id())) {
            throw new ExcepcionDominio(
                    "El turno " + siguiente.id() + " ya se encuentra asignado a otra ventanilla.");
        }
        Turno enAtencion = siguiente.iniciarAtencion(idVentanilla);
        turnosPorId.put(enAtencion.id(), enAtencion);
        ventanillas.put(idVentanilla, Ventanilla.ocupada(idVentanilla, enAtencion));
        return enAtencion;
    }

    private static String validarIdEntrada(String idTurno) {
        if (idTurno == null || idTurno.isBlank()) {
            throw new ExcepcionDominio(
                    "El identificador del turno no puede estar vacío.");
        }

        for (int i = 0; i < idTurno.length(); i++) {
            if (Character.isISOControl(idTurno.charAt(i))) {
                throw new ExcepcionDominio(
                        "El identificador del turno contiene caracteres de control no permitidos.");
            }
        }

        return idTurno.strip();
    }

    private boolean estaAsignadoEnAlgunaVentanilla(String idTurno) {
        return ventanillas.values().stream()
                .filter(Ventanilla::estaOcupada)
                .anyMatch(ventanilla -> ventanilla.turnoActual().id().equals(idTurno));
    }
}
