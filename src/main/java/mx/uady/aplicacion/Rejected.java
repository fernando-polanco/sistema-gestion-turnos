package mx.uady.aplicacion;

/**
 * Resultado que indica el rechazo controlado de una operación por incumplir reglas
 * de negocio o presentar entradas inválidas, manteniendo el estado sin cambios.
 *
 * @param mensaje explicación en español de la causa del rechazo.
 * @param <T>     tipo esperado en caso de confirmación.
 */
public record Rejected<T>(String mensaje) implements ResultadoOperacion<T> {

    /**
     * Valida que el mensaje de rechazo sea no vacío.
     */
    public Rejected {
        if (mensaje == null || mensaje.isBlank()) {
            throw new IllegalArgumentException("El mensaje de un resultado Rejected no puede estar vacío.");
        }
    }
}
