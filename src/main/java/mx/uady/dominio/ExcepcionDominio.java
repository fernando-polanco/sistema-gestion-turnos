package mx.uady.dominio;

/**
 * Excepción que representa el incumplimiento de una regla de negocio,
 * una transición de estado inválida o una entrada malformada en el dominio.
 */
public class ExcepcionDominio extends RuntimeException {

    /**
     * Crea una excepción de dominio con un mensaje descriptivo en español.
     *
     * @param mensaje explicación clara del motivo del rechazo.
     */
    public ExcepcionDominio(String mensaje) {
        super(mensaje);
    }
}
