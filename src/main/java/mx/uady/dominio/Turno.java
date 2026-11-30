package mx.uady.dominio;

import java.time.LocalDateTime;

/**
 * Modelo inmutable de un turno universitario.
 *
 * <p>Toda transición de estado produce una nueva instancia de {@link Turno} y
 * valida las invariantes y transiciones permitidas del dominio.</p>
 *
 * @param id                 identificador único del turno.
 * @param secuencia          número secuencial monotónico de llegada (RN-02).
 * @param fechaHoraRegistro  fecha y hora en que se registró el turno.
 * @param estado             estado actual dentro del ciclo de vida.
 * @param ventanillaAsignada ventanilla asignada; {@code null} si está en espera o cancelado.
 */
public record Turno(
        String id,
        long secuencia,
        LocalDateTime fechaHoraRegistro,
        EstadoTurno estado,
        IdVentanilla ventanillaAsignada
) {

    /**
     * Valida las invariantes estructurales de un turno en su construcción.
     */
    public Turno {
        if (id == null || id.isBlank()) {
            throw new ExcepcionDominio("El identificador del turno no puede estar vacío.");
        }
        id = id.strip();

        if (secuencia <= 0) {
            throw new ExcepcionDominio(
                    "La secuencia del turno " + id + " debe ser mayor que cero.");
        }
        if (fechaHoraRegistro == null) {
            throw new ExcepcionDominio(
                    "La fecha y hora de registro del turno " + id + " son obligatorias.");
        }
        if (estado == null) {
            throw new ExcepcionDominio("El estado del turno " + id + " es obligatorio.");
        }

        if ((estado == EstadoTurno.EN_ESPERA || estado == EstadoTurno.CANCELADO)
                && ventanillaAsignada != null) {
            throw new ExcepcionDominio(
                    "El turno " + id + " en estado '" + estado.etiqueta()
                            + "' no puede tener una ventanilla asignada.");
        }
        if ((estado == EstadoTurno.EN_ATENCION || estado == EstadoTurno.ATENDIDO)
                && ventanillaAsignada == null) {
            throw new ExcepcionDominio(
                    "El turno " + id + " en estado '" + estado.etiqueta()
                            + "' debe tener una ventanilla asignada.");
        }
    }

    /**
     * Crea un turno recién registrado en estado {@link EstadoTurno#EN_ESPERA}.
     *
     * @param id                identificador único del turno.
     * @param secuencia         número secuencial de llegada.
     * @param fechaHoraRegistro fecha y hora de registro.
     * @return nuevo turno en espera sin ventanilla asignada.
     */
    public static Turno registrar(String id, long secuencia, LocalDateTime fechaHoraRegistro) {
        return new Turno(id, secuencia, fechaHoraRegistro, EstadoTurno.EN_ESPERA, null);
    }

    /**
     * Transiciona el turno de {@link EstadoTurno#EN_ESPERA} a {@link EstadoTurno#EN_ATENCION}
     * asignándolo a la ventanilla indicada (RN-06).
     *
     * @param ventanilla ventanilla libre que atenderá el turno.
     * @return nueva instancia de {@link Turno} en atención.
     * @throws ExcepcionDominio si la ventanilla es nula o la transición no es válida.
     */
    public Turno iniciarAtencion(IdVentanilla ventanilla) {
        if (ventanilla == null) {
            throw new ExcepcionDominio(
                    "Debe indicar una ventanilla válida para asignar el turno " + id + ".");
        }
        estado.validarTransicion(id, EstadoTurno.EN_ATENCION);
        return new Turno(id, secuencia, fechaHoraRegistro, EstadoTurno.EN_ATENCION, ventanilla);
    }

    /**
     * Transiciona el turno de {@link EstadoTurno#EN_ATENCION} a {@link EstadoTurno#ATENDIDO}
     * conservando la ventanilla que lo atendió (RN-08).
     *
     * @return nueva instancia de {@link Turno} atendido.
     * @throws ExcepcionDominio si el turno no se encuentra en atención.
     */
    public Turno finalizarAtencion() {
        estado.validarTransicion(id, EstadoTurno.ATENDIDO);
        return new Turno(id, secuencia, fechaHoraRegistro, EstadoTurno.ATENDIDO, ventanillaAsignada);
    }

    /**
     * Transiciona el turno de {@link EstadoTurno#EN_ESPERA} a {@link EstadoTurno#CANCELADO}
     * (RN-07).
     *
     * @return nueva instancia de {@link Turno} cancelado.
     * @throws ExcepcionDominio si el turno no se encuentra en espera.
     */
    public Turno cancelar() {
        estado.validarTransicion(id, EstadoTurno.CANCELADO);
        return new Turno(id, secuencia, fechaHoraRegistro, EstadoTurno.CANCELADO, null);
    }
}
