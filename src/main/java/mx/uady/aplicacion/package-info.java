/**
 * Capa de aplicación del Sistema de Gestión de Turnos Universitarios (SGT).
 *
 * <p>Orquesta los casos de uso RF-01 a RF-12 mediante {@link mx.uady.aplicacion.TurnoService},
 *  * devolviendo resultados tipados ({@link mx.uady.aplicacion.Confirmed},
 *  * {@link mx.uady.aplicacion.Rejected}, {@link mx.uady.aplicacion.PersistenceFailed}) con
 *  * mensajes centralizados en español ({@link mx.uady.aplicacion.MensajesAplicacion}).
 *  * Depende únicamente de las capas de dominio y persistencia (a través de su puerto).</p>
 */
package mx.uady.aplicacion;
