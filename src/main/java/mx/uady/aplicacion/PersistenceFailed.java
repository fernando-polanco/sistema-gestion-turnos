package mx.uady.aplicacion;

/**
 * Resultado que indica que la operación no pudo completarse debido a un error
 * en la lectura o escritura persistente (RF-12, RD-02, RD-03).
 *
 * @param mensaje explicación en español del error de persistencia ocurrido.
 * @param causa   excepción subyacente opcional que originó el fallo.
 * @param <T>     tipo esperado en caso de confirmación.
 */
public record PersistenceFailed<T>(String mensaje, Throwable causa) implements ResultadoOperacion<T> {

    /**
     * Valida que el mensaje descriptivo del fallo de persistencia esté presente.
     */
    public PersistenceFailed {
        if (mensaje == null || mensaje.isBlank()) {
            throw new IllegalArgumentException(
                    "El mensaje de un resultado PersistenceFailed no puede estar vacío.");
        }
    }

    /**
     * Crea un resultado de fallo de persistencia sin causa adjunta.
     *
     * @param mensaje explicación en español del error de persistencia.
     */
    public PersistenceFailed(String mensaje) {
        this(mensaje, null);
    }
}
