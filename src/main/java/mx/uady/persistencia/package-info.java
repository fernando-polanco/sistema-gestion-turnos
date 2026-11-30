/**
 * Capa de persistencia del Sistema de Gestión de Turnos Universitarios (SGT).
 *
 * <p>Define el puerto {@link mx.uady.persistencia.TurnoRepository}, el contrato CSV
 * ({@link mx.uady.persistencia.ContratoCsv}) y su adaptador local en CSV
 * ({@link mx.uady.persistencia.RepositorioTurnosCsv}) con validación estricta,
 * escritura atómica y conservación de secuencias en la carpeta {@code datos/}.</p>
 */
package mx.uady.persistencia;