package mx.uady.aplicacion;

import java.util.Optional;

/**
 * Resultado tipado de una operación ejecutada por la capa de aplicación ({@link TurnoService}).
 *
 * <p>Permite distinguir explícitamente entre operaciones confirmadas ({@link Confirmed}),
 * operaciones rechazadas por reglas de negocio o validación ({@link Rejected}) y fallos
 * en la persistencia local ({@link PersistenceFailed}) (RF-12, SCRUM-56).</p>
 *
 * @param <T> tipo del dato devuelto cuando la operación es confirmada.
 */
public sealed interface ResultadoOperacion<T> permits Confirmed, Rejected, PersistenceFailed {

    /**
     * Mensaje descriptivo en español asociado al resultado de la operación.
     *
     * @return mensaje claro para presentar al usuario o registrar en bitácora.
     */
    String mensaje();

    /**
     * Indica si la operación concluyó exitosamente y sus cambios quedaron persistidos.
     *
     * @return {@code true} si el resultado es {@link Confirmed}.
     */
    default boolean esConfirmado() {
        return this instanceof Confirmed<T>;
    }

    /**
     * Indica si la operación fue rechazada por validación de entrada o regla de negocio.
     *
     * @return {@code true} si el resultado es {@link Rejected}.
     */
    default boolean esRechazado() {
        return this instanceof Rejected<T>;
    }

    /**
     * Indica si la operación falló al intentar leer o escribir en la persistencia local.
     *
     * @return {@code true} si el resultado es {@link PersistenceFailed}.
     */
    default boolean esFalloPersistencia() {
        return this instanceof PersistenceFailed<T>;
    }

    /**
     * Devuelve el valor resultante cuando la operación fue confirmada.
     *
     * @return {@link Optional} con el valor confirmado, o vacío en caso contrario.
     */
    default Optional<T> obtenerValor() {
        return this instanceof Confirmed<T>(T valor, String ignored)
                ? Optional.of(valor)
                : Optional.empty();
    }
}
