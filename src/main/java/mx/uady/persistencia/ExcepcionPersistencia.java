package mx.uady.persistencia;

/**
 * Excepción que representa un error de lectura, escritura o validación de integridad
 * en la capa de persistencia local.
 */
public class ExcepcionPersistencia extends RuntimeException {

    /**
     * Crea una excepción de persistencia con un mensaje descriptivo en español.
     *
     * @param mensaje explicación clara del fallo ocurrido.
     */
    public ExcepcionPersistencia(String mensaje) {
        super(mensaje);
    }

    /**
     * Crea una excepción de persistencia con un mensaje descriptivo y su causa original.
     *
     * @param mensaje explicación clara del fallo ocurrido.
     * @param causa   excepción subyacente que originó el error.
     */
    public ExcepcionPersistencia(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}