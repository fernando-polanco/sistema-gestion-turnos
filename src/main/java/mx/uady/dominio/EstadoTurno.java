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
}
