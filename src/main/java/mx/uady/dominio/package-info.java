/**
 * Capa de dominio del Sistema de Gestión de Turnos Universitarios (SGT).
 *
 * <p>Contiene el modelo inmutable de turnos y ventanillas, las reglas de negocio,
 * las validaciones del ciclo de vida, las invariantes de integridad y el motor
 * de cola única FIFO para las tres ventanillas fijas (V01, V02 y V03).</p>
 *
 * <p>Esta capa es completamente independiente de JavaFX, de la persistencia y
 * de cualquier operación de entrada/salida.</p>
 */
package mx.uady.dominio;
