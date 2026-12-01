package mx.uady.aplicacion;

import mx.uady.dominio.Turno;
import mx.uady.dominio.Ventanilla;

import java.util.List;

/**
 * Instantánea inmutable de solo lectura con el estado completo observable del sistema.
 *
 * @param ventanillas         estado actual de las tres ventanillas fijas {@code V01}–{@code V03}.
 * @param filaEspera          turnos en estado {@code EN_ESPERA} ordenados por secuencia FIFO.
 * @param historialCompleto   todos los turnos registrados en cualquier estado.
 * @param historialTerminales turnos en estados terminales ({@code ATENDIDO} y {@code CANCELADO}).
 * @param ultimaSecuencia     último número secuencial emitido por el motor.
 */
public record EstadoSistema(
        List<Ventanilla> ventanillas,
        List<Turno> filaEspera,
        List<Turno> historialCompleto,
        List<Turno> historialTerminales,
        long ultimaSecuencia
) {

    /**
     * Inmutabiliza las listas de la instantánea del sistema.
     */
    public EstadoSistema {
        ventanillas = ventanillas == null ? List.of() : List.copyOf(ventanillas);
        filaEspera = filaEspera == null ? List.of() : List.copyOf(filaEspera);
        historialCompleto = historialCompleto == null ? List.of() : List.copyOf(historialCompleto);
        historialTerminales = historialTerminales == null ? List.of() : List.copyOf(historialTerminales);
    }
}
