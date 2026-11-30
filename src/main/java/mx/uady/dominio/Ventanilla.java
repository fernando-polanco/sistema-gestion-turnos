package mx.uady.dominio;

import java.util.Optional;

/**
 * Representación inmutable de una ventanilla lógica de atención y su ocupación actual.
 *
 * @param id          identificador fijo de la ventanilla ({@code V01}, {@code V02} o {@code V03}).
 * @param turnoActual turno actualmente en atención, o {@code null} si la ventanilla está libre.
 */
public record Ventanilla(IdVentanilla id, Turno turnoActual) {

    /**
     * Valida la integridad entre la ventanilla y el turno actualmente asignado.
     */
    public Ventanilla {
        if (id == null) {
            throw new ExcepcionDominio("El identificador de la ventanilla es obligatorio.");
        }
        if (turnoActual != null) {
            if (turnoActual.estado() != EstadoTurno.EN_ATENCION) {
                throw new ExcepcionDominio(
                        "La ventanilla " + id + " solo puede tener un turno en estado 'En atención', "
                                + "pero el turno " + turnoActual.id() + " está '"
                                + turnoActual.estado().etiqueta() + "'.");
            }
            if (!id.equals(turnoActual.ventanillaAsignada())) {
                throw new ExcepcionDominio(
                        "El turno " + turnoActual.id() + " está asignado a "
                                + turnoActual.ventanillaAsignada() + " y no a " + id + ".");
            }
        }
    }

    /**
     * Crea una ventanilla libre sin turno asignado.
     *
     * @param id identificador fijo de la ventanilla.
     * @return ventanilla libre.
     */
    public static Ventanilla libre(IdVentanilla id) {
        return new Ventanilla(id, null);
    }

    /**
     * Crea una ventanilla ocupada por un turno en atención.
     *
     * @param id    identificador fijo de la ventanilla.
     * @param turno turno en atención asignado a esta ventanilla.
     * @return ventanilla ocupada.
     */
    public static Ventanilla ocupada(IdVentanilla id, Turno turno) {
        if (turno == null) {
            throw new ExcepcionDominio(
                    "No se puede marcar como ocupada la ventanilla " + id + " sin un turno.");
        }
        return new Ventanilla(id, turno);
    }

    /**
     * Indica si la ventanilla no tiene ningún turno asignado.
     *
     * @return {@code true} si está disponible para asignar un turno.
     */
    public boolean estaLibre() {
        return turnoActual == null;
    }

    /**
     * Indica si la ventanilla está atendiendo un turno actualmente.
     *
     * @return {@code true} si tiene un turno en atención.
     */
    public boolean estaOcupada() {
        return turnoActual != null;
    }

    /**
     * Devuelve el turno actualmente asignado como {@link Optional}.
     *
     * @return turno actual o vacío si la ventanilla está libre.
     */
    public Optional<Turno> obtenerTurnoActual() {
        return Optional.ofNullable(turnoActual);
    }
}
