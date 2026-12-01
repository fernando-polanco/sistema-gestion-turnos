package mx.uady.aplicacion;

import mx.uady.dominio.ExcepcionDominio;
import mx.uady.dominio.GestorTurnos;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import mx.uady.dominio.Ventanilla;
import mx.uady.persistencia.EstadoPersistido;
import mx.uady.persistencia.ExcepcionPersistencia;
import mx.uady.persistencia.TurnoRepository;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Servicio de aplicación que orquesta los casos de uso RF-01 a RF-12 sobre el motor de
 * dominio ({@link GestorTurnos}) y el puerto de persistencia ({@link TurnoRepository}).
 *
 * <p>Devuelve resultados tipados ({@link Confirmed}, {@link Rejected}, {@link PersistenceFailed})
 * con mensajes centralizados en español y garantiza que, ante rechazos de dominio o fallos de
 * guardado, tanto el estado en memoria como el almacenamiento local permanezcan consistentes
 * con la última operación confirmada.</p>
 */
public final class TurnoService {

    private final TurnoRepository repositorio;
    private final Clock reloj;
    private GestorTurnos gestor;

    /**
     * Crea el servicio recuperando el estado persistido con el reloj del sistema.
     *
     * @param repositorio puerto de persistencia local.
     * @throws ExcepcionPersistencia si los datos persistidos están dañados o no pueden leerse.
     */
    public TurnoService(TurnoRepository repositorio) {
        this(repositorio, Clock.systemDefaultZone());
    }

    /**
     * Crea el servicio recuperando el estado persistido con un reloj configurable.
     *
     * @param repositorio puerto de persistencia local.
     * @param reloj       fuente de fecha y hora para nuevos registros.
     * @throws ExcepcionPersistencia si los datos persistidos están dañados o no pueden leerse.
     */
    public TurnoService(TurnoRepository repositorio, Clock reloj) {
        if (repositorio == null) {
            throw new IllegalArgumentException(MensajesAplicacion.repositorioNulo());
        }
        if (reloj == null) {
            throw new IllegalArgumentException(MensajesAplicacion.relojNulo());
        }
        this.repositorio = repositorio;
        this.reloj = reloj;
        this.gestor = cargarGestorDesdeRepositorio(repositorio, reloj);
    }

    private TurnoService(TurnoRepository repositorio, Clock reloj, GestorTurnos gestor) {
        this.repositorio = repositorio;
        this.reloj = reloj;
        this.gestor = gestor;
    }

    /**
     * Inicializa el servicio de forma segura devolviendo un resultado tipado si la lectura
     * inicial de persistencia falla (RD-03, RF-11, RF-12).
     *
     * @param repositorio puerto de persistencia local.
     * @return {@link Confirmed} con el servicio listo, o {@link PersistenceFailed} si falló la carga.
     */
    public static ResultadoOperacion<TurnoService> iniciar(TurnoRepository repositorio) {
        return iniciar(repositorio, Clock.systemDefaultZone());
    }

    /**
     * Inicializa el servicio de forma segura con un reloj específico devolviendo un resultado
     * tipado ante fallos de lectura o inconsistencias en los datos almacenados (RD-03).
     *
     * @param repositorio puerto de persistencia local.
     * @param reloj       fuente de fecha y hora para nuevos registros.
     * @return {@link Confirmed} con el servicio listo, {@link Rejected} si hay argumentos nulos,
     *         o {@link PersistenceFailed} si falló la carga desde almacenamiento.
     */
    public static ResultadoOperacion<TurnoService> iniciar(TurnoRepository repositorio, Clock reloj) {
        if (repositorio == null) {
            return new Rejected<>(MensajesAplicacion.repositorioNulo());
        }
        if (reloj == null) {
            return new Rejected<>(MensajesAplicacion.relojNulo());
        }
        try {
            GestorTurnos gestorCargado = cargarGestorDesdeRepositorio(repositorio, reloj);
            TurnoService servicio = new TurnoService(repositorio, reloj, gestorCargado);
            return new Confirmed<>(
                    servicio,
                    MensajesAplicacion.sistemaIniciado(
                            gestorCargado.consultarTurnos().size(),
                            gestorCargado.ultimaSecuencia()
                    )
            );
        } catch (ExcepcionPersistencia e) {
            return new PersistenceFailed<>(MensajesAplicacion.errorCargaInicial(e), e);
        }
    }

    private static GestorTurnos cargarGestorDesdeRepositorio(TurnoRepository repositorio, Clock reloj) {
        try {
            return repositorio.cargarGestor(reloj);
        } catch (ExcepcionDominio e) {
            throw new ExcepcionPersistencia(
                    "Los datos recuperados incumplen las invariantes del dominio: " + e.getMessage(), e);
        }
    }

    /**
     * RF-01: Consulta el estado actual de las tres ventanillas fijas {@code V01}, {@code V02} y {@code V03}.
     *
     * @return resultado confirmado con la lista inmutable de ventanillas.
     */
    public synchronized ResultadoOperacion<List<Ventanilla>> consultarVentanillas() {
        List<Ventanilla> ventanillas = gestor.consultarVentanillas();
        return new Confirmed<>(ventanillas, MensajesAplicacion.ventanillasConsultadas(ventanillas));
    }

    /**
     * RF-01: Consulta el estado de una ventanilla específica.
     *
     * @param idVentanilla identificador de ventanilla.
     * @return {@link Confirmed} con la ventanilla o {@link Rejected} si es nula.
     */
    public synchronized ResultadoOperacion<Ventanilla> consultarVentanilla(IdVentanilla idVentanilla) {
        try {
            Ventanilla ventanilla = gestor.consultarVentanilla(idVentanilla);
            return new Confirmed<>(ventanilla, MensajesAplicacion.ventanillaConsultada(ventanilla));
        } catch (ExcepcionDominio e) {
            return new Rejected<>(MensajesAplicacion.operacionRechazada(e));
        }
    }

    /**
     * RF-01 / RNF-S04: Consulta el estado de una ventanilla validando el código textual recibido.
     *
     * @param codigoVentanilla código textual de la ventanilla (por ejemplo, {@code "V01"}).
     * @return {@link Confirmed} con la ventanilla o {@link Rejected} si el código es inválido.
     */
    public synchronized ResultadoOperacion<Ventanilla> consultarVentanilla(String codigoVentanilla) {
        try {
            IdVentanilla id = IdVentanilla.desdeTexto(codigoVentanilla);
            Ventanilla ventanilla = gestor.consultarVentanilla(id);
            return new Confirmed<>(ventanilla, MensajesAplicacion.ventanillaConsultada(ventanilla));
        } catch (ExcepcionDominio e) {
            return new Rejected<>(MensajesAplicacion.operacionRechazada(e));
        }
    }

    /**
     * RF-02 / RF-11 / RF-12: Registra un nuevo turno en espera y persiste el cambio de forma atómica.
     *
     * @return {@link Confirmed} con el turno creado o {@link PersistenceFailed} si falla el guardado.
     */
    public synchronized ResultadoOperacion<Turno> registrarTurno() {
        return ejecutarOperacionPersistente(
                "registrar turno",
                gestor::registrarTurno,
                MensajesAplicacion::turnoRegistrado
        );
    }

    /**
     * RF-03: Consulta los turnos actualmente en estado {@code EN_ESPERA} en orden ascendente FIFO.
     *
     * @return resultado confirmado con la lista inmutable de turnos en espera.
     */
    public synchronized ResultadoOperacion<List<Turno>> consultarFilaEspera() {
        List<Turno> fila = gestor.consultarFilaEspera();
        return new Confirmed<>(fila, MensajesAplicacion.filaConsultada(fila.size()));
    }

    /**
     * RF-04 / RF-05 / RF-11 / RF-12: Asigna el siguiente turno FIFO a la ventanilla indicada
     * e inicia inmediatamente su atención, persistiendo el cambio de forma atómica.
     *
     * @param idVentanilla ventanilla libre desde la que se solicita la asignación.
     * @return {@link Confirmed} con el turno en atención, {@link Rejected} si la ventanilla está
     *         ocupada, es nula o la fila está vacía, o {@link PersistenceFailed} si falla el guardado.
     */
    public synchronized ResultadoOperacion<Turno> asignarSiguienteTurno(IdVentanilla idVentanilla) {
        return ejecutarOperacionPersistente(
                "asignar siguiente turno",
                () -> gestor.asignarSiguienteTurno(idVentanilla),
                MensajesAplicacion::turnoAsignado
        );
    }

    /**
     * RF-04 / RF-05 / RNF-S04: Valida el código textual de ventanilla y asigna el siguiente turno FIFO.
     *
     * @param codigoVentanilla código textual de la ventanilla ({@code V01}, {@code V02} o {@code V03}).
     * @return {@link Confirmed}, {@link Rejected} o {@link PersistenceFailed}.
     */
    public synchronized ResultadoOperacion<Turno> asignarSiguienteTurno(String codigoVentanilla) {
        return ejecutarOperacionPersistente(
                "asignar siguiente turno",
                () -> gestor.asignarSiguienteTurno(IdVentanilla.desdeTexto(codigoVentanilla)),
                MensajesAplicacion::turnoAsignado
        );
    }

    /**
     * RF-06 / RF-07 / RF-11 / RF-12: Finaliza la atención del turno activo en la ventanilla
     * seleccionada y la libera, persistiendo el cambio de forma atómica.
     *
     * @param idVentanilla ventanilla cuya atención se desea finalizar.
     * @return {@link Confirmed} con el turno atendido, {@link Rejected} si la ventanilla está libre
     *         o es nula, o {@link PersistenceFailed} si falla el guardado.
     */
    public synchronized ResultadoOperacion<Turno> finalizarAtencion(IdVentanilla idVentanilla) {
        return ejecutarOperacionPersistente(
                "finalizar atención",
                () -> gestor.finalizarAtencion(idVentanilla),
                MensajesAplicacion::atencionFinalizada
        );
    }

    /**
     * RF-06 / RF-07 / RNF-S04: Valida el código textual de ventanilla y finaliza su atención activa.
     *
     * @param codigoVentanilla código textual de la ventanilla ({@code V01}, {@code V02} o {@code V03}).
     * @return {@link Confirmed}, {@link Rejected} o {@link PersistenceFailed}.
     */
    public synchronized ResultadoOperacion<Turno> finalizarAtencion(String codigoVentanilla) {
        return ejecutarOperacionPersistente(
                "finalizar atención",
                () -> gestor.finalizarAtencion(IdVentanilla.desdeTexto(codigoVentanilla)),
                MensajesAplicacion::atencionFinalizada
        );
    }

    /**
     * RF-08 / RF-09 / SCRUM-8 / SCRUM-28 / SCRUM-29: Cancela un turno únicamente si existe
     * y su estado es {@code EN_ESPERA}, retirándolo de la fila y conservándolo en el historial.
     *
     * @param idTurno identificador del turno a cancelar.
     * @return {@link Confirmed} con el turno cancelado, {@link Rejected} si el identificador es
     *         inválido, inexistente o no está en espera, o {@link PersistenceFailed} si falla el guardado.
     */
    public synchronized ResultadoOperacion<Turno> cancelarTurno(String idTurno) {
        return ejecutarOperacionPersistente(
                "cancelar turno",
                () -> gestor.cancelarTurno(idTurno),
                MensajesAplicacion::turnoCancelado
        );
    }

    /**
     * RF-10: Consulta todos los turnos registrados en el sistema (En espera, En atención,
     * Atendido y Cancelado) ordenados por secuencia.
     *
     * @return resultado confirmado con el historial completo de turnos.
     */
    public synchronized ResultadoOperacion<List<Turno>> consultarHistorial() {
        List<Turno> historial = gestor.consultarTurnos();
        return new Confirmed<>(historial, MensajesAplicacion.historialConsultado(historial.size()));
    }

    /**
     * SCRUM-8 / SCRUM-31 / CV-10: Consulta el historial de turnos finalizados en estado terminal
     * ({@code ATENDIDO} y {@code CANCELADO}) ordenados por secuencia.
     *
     * @return resultado confirmado con los turnos atendidos y cancelados.
     */
    public synchronized ResultadoOperacion<List<Turno>> consultarHistorialTerminales() {
        List<Turno> cerrados = gestor.consultarHistorialTerminales();
        return new Confirmed<>(
                cerrados,
                MensajesAplicacion.historialTerminalesConsultado(cerrados.size())
        );
    }

    /**
     * RF-10 / RNF-S04: Busca un turno específico por su identificador.
     *
     * @param idTurno identificador del turno.
     * @return {@link Confirmed} con el turno si existe, o {@link Rejected} si es inválido o no existe.
     */
    public synchronized ResultadoOperacion<Turno> consultarTurno(String idTurno) {
        try {
            Optional<Turno> encontrado = gestor.consultarTurno(idTurno);
            if (encontrado.isPresent()) {
                Turno turno = encontrado.get();
                return new Confirmed<>(turno, MensajesAplicacion.turnoConsultado(turno));
            }
            return new Rejected<>(MensajesAplicacion.turnoNoEncontrado(idTurno.strip()));
        } catch (ExcepcionDominio e) {
            return new Rejected<>(MensajesAplicacion.operacionRechazada(e));
        }
    }

    /**
     * RI-02: Devuelve una instantánea consistente de ventanillas, fila de espera, historial
     * completo, historial de cerrados y última secuencia para sincronizar vistas.
     *
     * @return resultado confirmado con la instantánea actual del sistema.
     */
    public synchronized ResultadoOperacion<EstadoSistema> consultarEstadoSistema() {
        EstadoSistema estado = capturarEstadoSistema();
        int ocupadas = (int) estado.ventanillas().stream().filter(Ventanilla::estaOcupada).count();
        return new Confirmed<>(
                estado,
                MensajesAplicacion.estadoSistemaConsultado(estado.filaEspera().size(), ocupadas)
        );
    }

    /**
     * RF-11 / RD-03: Recarga el estado desde el repositorio conservando el estado previo
     * en memoria si la lectura o validación falla.
     *
     * @return {@link Confirmed} con el estado recargado o {@link PersistenceFailed} si falló la lectura.
     */
    public synchronized ResultadoOperacion<EstadoSistema> recargarDesdePersistencia() {
        try {
            this.gestor = cargarGestorDesdeRepositorio(repositorio, reloj);
            EstadoSistema estado = capturarEstadoSistema();
            return new Confirmed<>(
                    estado,
                    MensajesAplicacion.estadoRecargado(
                            estado.historialCompleto().size(),
                            estado.ultimaSecuencia()
                    )
            );
        } catch (ExcepcionPersistencia e) {
            return new PersistenceFailed<>(MensajesAplicacion.errorRecarga(e), e);
        }
    }

    private ResultadoOperacion<Turno> ejecutarOperacionPersistente(
            String nombreAccion,
            Supplier<Turno> accionDominio,
            Function<Turno, String> mensajeExito
    ) {
        EstadoPersistido respaldoMemoria = EstadoPersistido.desde(gestor);
        final Turno resultadoDominio;
        try {
            resultadoDominio = accionDominio.get();
        } catch (ExcepcionDominio e) {
            return new Rejected<>(MensajesAplicacion.operacionRechazada(e));
        }

        try {
            repositorio.guardar(gestor);
            return new Confirmed<>(resultadoDominio, mensajeExito.apply(resultadoDominio));
        } catch (RuntimeException e) {
            restaurarMemoria(respaldoMemoria);
            return new PersistenceFailed<>(
                    MensajesAplicacion.errorPersistenciaOperacion(nombreAccion, e),
                    e
            );
        }
    }

    private void restaurarMemoria(EstadoPersistido respaldoMemoria) {
        this.gestor = respaldoMemoria.aGestorTurnos(reloj);
    }

    private EstadoSistema capturarEstadoSistema() {
        return new EstadoSistema(
                gestor.consultarVentanillas(),
                gestor.consultarFilaEspera(),
                gestor.consultarTurnos(),
                gestor.consultarHistorialTerminales(),
                gestor.ultimaSecuencia()
        );
    }
}
