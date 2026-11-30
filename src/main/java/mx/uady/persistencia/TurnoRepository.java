package mx.uady.persistencia;

import mx.uady.dominio.GestorTurnos;

import java.time.Clock;

/**
 * Puerto de persistencia para recuperar y almacenar de forma atómica e íntegra
 * los turnos, asignaciones de ventanilla y secuencias del sistema.
 */
public interface TurnoRepository {

    /**
     * Recupera el estado persistido del sistema validando estrictamente la estructura e
     * integridad de los datos almacenados.
     *
     * @return instantánea recuperada, o una instantánea vacía si aún no existen datos guardados.
     * @throws ExcepcionPersistencia si ocurre un fallo de lectura o los datos están corruptos.
     */
    EstadoPersistido cargar();

    /**
     * Persiste de forma atómica el estado completo de turnos y secuencia.
     *
     * <p>Si ocurre un fallo durante la escritura, la implementación deberá conservar
     * íntegro el estado previo en almacenamiento sin aplicar cambios parciales.</p>
     *
     * @param estado instantánea inmutable del sistema a almacenar.
     * @throws ExcepcionPersistencia si los datos son inconsistentes o falla la escritura.
     */
    void guardar(EstadoPersistido estado);

    /**
     * Carga el estado persistido y reconstruye un {@link GestorTurnos} listo para operar.
     *
     * @return gestor reconstruido con la fila, ventanillas, historial y última secuencia.
     * @throws ExcepcionPersistencia si ocurre un fallo de lectura o validación.
     */
    default GestorTurnos cargarGestor() {
        return cargar().aGestorTurnos();
    }

    /**
     * Carga el estado persistido y reconstruye un {@link GestorTurnos} con el reloj indicado.
     *
     * @param reloj fuente de fecha y hora para los próximos registros.
     * @return gestor reconstruido.
     * @throws ExcepcionPersistencia si ocurre un fallo de lectura o validación.
     */
    default GestorTurnos cargarGestor(Clock reloj) {
        return cargar().aGestorTurnos(reloj);
    }

    /**
     * Guarda de forma atómica el estado actual de un {@link GestorTurnos}.
     *
     * @param gestor instancia del dominio a persistir.
     * @throws ExcepcionPersistencia si el gestor es nulo o falla el guardado atómico.
     */
    default void guardar(GestorTurnos gestor) {
        guardar(EstadoPersistido.desde(gestor));
    }
}