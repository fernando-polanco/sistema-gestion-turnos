package mx.uady.aplicacion;

/**
 * Resultado exitoso de una operación de aplicación, con su valor resultante y mensaje en español.
 *
 * @param valor   dato producido o consultado por la operación.
 * @param mensaje confirmación clara en español.
 * @param <T>     tipo del valor devuelto.
 */
public record Confirmed<T>(T valor, String mensaje) implements ResultadoOperacion<T> {

    /**
     * Valida que el valor y el mensaje de confirmación estén presentes.
     */
    public Confirmed {
        if (valor == null) {
            throw new IllegalArgumentException("El valor de un resultado Confirmed no puede ser nulo.");
        }
        if (mensaje == null || mensaje.isBlank()) {
            throw new IllegalArgumentException("El mensaje de un resultado Confirmed no puede estar vacío.");
        }
    }
}
