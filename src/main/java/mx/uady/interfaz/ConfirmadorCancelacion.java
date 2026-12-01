package mx.uady.interfaz;

import mx.uady.dominio.Turno;

/**
 * Contrato funcional para solicitar confirmación explícita al operador antes
 * de cancelar un turno pendiente (SCRUM-30, RNF-U04).
 */
@FunctionalInterface
public interface ConfirmadorCancelacion {

    /**
     * Solicita confirmación explícita para cancelar el turno indicado.
     *
     * @param turno turno en espera que se desea cancelar.
     * @return {@code true} si el operador confirma la cancelación; {@code false} si la rechaza.
     */
    boolean confirmar(Turno turno);
}
