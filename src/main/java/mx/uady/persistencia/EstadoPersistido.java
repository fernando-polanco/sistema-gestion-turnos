package mx.uady.persistencia;

import mx.uady.dominio.GestorTurnos;
import mx.uady.dominio.Turno;

import java.time.Clock;
import java.util.List;

/**
 * Instantánea inmutable del estado persistible de turnos y secuencia del sistema.
 *
 * @param turnos          lista inmutable de turnos registrados en el sistema.
 * @param ultimaSecuencia último número secuencial emitido ({@code >= 0}).
 */
public record EstadoPersistido(List<Turno> turnos, long ultimaSecuencia) {

    /**
     * Valida los componentes básicos de la instantánea e inmutabiliza la lista de turnos.
     */
    public EstadoPersistido {
        if (turnos == null) {
            throw new ExcepcionPersistencia("La lista de turnos para persistir no puede ser nula.");
        }
        for (Turno turno : turnos) {
            if (turno == null) {
                throw new ExcepcionPersistencia(
                        "La lista de turnos para persistir no puede contener elementos nulos.");
            }
        }
        if (ultimaSecuencia < 0) {
            throw new ExcepcionPersistencia("La última secuencia para persistir no puede ser negativa.");
        }
        turnos = List.copyOf(turnos);
    }

    /**
     * Devuelve una instantánea vacía para una instalación inicial sin registros previos.
     *
     * @return estado vacío con secuencia en {@code 0}.
     */
    public static EstadoPersistido vacio() {
        return new EstadoPersistido(List.of(), 0L);
    }

    /**
     * Crea una instantánea persistible a partir del estado actual de un {@link GestorTurnos}.
     *
     * @param gestor instancia del dominio cuyo estado se desea capturar.
     * @return instantánea inmutable lista para persistirse.
     */
    public static EstadoPersistido desde(GestorTurnos gestor) {
        if (gestor == null) {
            throw new ExcepcionPersistencia("El gestor de turnos para persistir no puede ser nulo.");
        }
        return new EstadoPersistido(gestor.consultarTurnos(), gestor.ultimaSecuencia());
    }

    /**
     * Reconstruye un {@link GestorTurnos} validando todas las invariantes de dominio.
     *
     * @return instancia consistente del gestor de turnos.
     */
    public GestorTurnos aGestorTurnos() {
        return GestorTurnos.reconstruir(turnos, ultimaSecuencia);
    }

    /**
     * Reconstruye un {@link GestorTurnos} usando un reloj específico.
     *
     * @param reloj fuente de fecha y hora para futuros registros.
     * @return instancia consistente del gestor de turnos.
     */
    public GestorTurnos aGestorTurnos(Clock reloj) {
        return GestorTurnos.reconstruir(turnos, ultimaSecuencia, reloj);
    }
}