package mx.uady.dominio;

/**
 * Estados posibles del ciclo de vida de un turno en el sistema.
 */
public enum EstadoTurno {

    /** Turno registrado pendiente de ser asignado a una ventanilla. */
    EN_ESPERA("En espera"),

    /** Turno actualmente asignado y en atención en una ventanilla. */
    EN_ATENCION("En atención"),

    /** Turno cuya atención concluyó (estado terminal). */
    ATENDIDO("Atendido"),

    /** Turno cancelado desde la fila de espera (estado terminal). */
    CANCELADO("Cancelado");

    private final String etiqueta;

    EstadoTurno(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /**
     * Devuelve la descripción legible en español del estado.
     *
     * @return etiqueta del estado.
     */
    public String etiqueta() {
        return etiqueta;
    }

    /**
     * Indica si el estado es terminal y no admite transiciones posteriores.
     *
     * @return {@code true} si es {@link #ATENDIDO} o {@link #CANCELADO}.
     */
    public boolean esTerminal() {
        return this == ATENDIDO || this == CANCELADO;
    }

    /**
     * Indica si es válido transicionar desde este estado hacia {@code destino}.
     *
     * @param destino estado objetivo de la transición.
     * @return {@code true} si la transición está permitida por las reglas de negocio.
     */
    public boolean puedeTransicionarA(EstadoTurno destino) {
        if (destino == null) {
            return false;
        }
        return switch (this) {
            case EN_ESPERA -> destino == EN_ATENCION || destino == CANCELADO;
            case EN_ATENCION -> destino == ATENDIDO;
            case ATENDIDO, CANCELADO -> false;
        };
    }

    /**
     * Valida de forma centralizada la transición desde este estado hacia {@code destino}.
     *
     * @param idTurno identificador del turno involucrado, para mensajes claros.
     * @param destino estado objetivo solicitado.
     * @throws ExcepcionDominio si la transición no está permitida.
     */
    public void validarTransicion(String idTurno, EstadoTurno destino) {
        if (destino == null) {
            throw new ExcepcionDominio("El estado destino del turno " + idTurno + " no puede ser nulo.");
        }
        if (!puedeTransicionarA(destino)) {
            if (esTerminal()) {
                throw new ExcepcionDominio(
                        "El turno " + idTurno + " se encuentra en estado terminal '" + etiqueta
                                + "' y no puede cambiar a '" + destino.etiqueta + "'.");
            }
            throw new ExcepcionDominio(
                    "No se puede cambiar el turno " + idTurno + " de '" + etiqueta
                            + "' a '" + destino.etiqueta + "'.");
        }
    }
}
