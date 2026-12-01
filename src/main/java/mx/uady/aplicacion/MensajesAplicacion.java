package mx.uady.aplicacion;

import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.ExcepcionDominio;
import mx.uady.dominio.Turno;
import mx.uady.dominio.Ventanilla;

import java.util.List;
import java.util.Optional;

/**
 * Catálogo centralizado de mensajes en español para confirmaciones, rechazos y errores
 * de persistencia en la capa de aplicación (RF-12, RNF-U02, SCRUM-56).
 */
public final class MensajesAplicacion {

    private MensajesAplicacion() {
    }

    public static String sistemaIniciado(int totalTurnos, long ultimaSecuencia) {
        if (totalTurnos == 0 && ultimaSecuencia == 0) {
            return "Sistema iniciado correctamente sin turnos previos registrados.";
        }
        return "Sistema iniciado correctamente. Se recuperaron " + totalTurnos
                + " turno(s) (última secuencia: " + ultimaSecuencia + ").";
    }

    public static String estadoRecargado(int totalTurnos, long ultimaSecuencia) {
        return "Estado recargado correctamente desde persistencia: " + totalTurnos
                + " turno(s) (última secuencia: " + ultimaSecuencia + ").";
    }

    public static String estadoSistemaConsultado(int enEspera, int ocupadas) {
        return "Estado actual consultado: " + enEspera + " turno(s) en espera y "
                + ocupadas + " ventanilla(s) en atención.";
    }

    public static String turnoRegistrado(Turno turno) {
        if (turno.estado() == EstadoTurno.EN_ATENCION) {
            return "Turno " + turno.id() + " registrado y asignado automáticamente a la ventanilla "
                    + turno.ventanillaAsignada() + " (secuencia " + turno.secuencia() + ").";
        }
        return "Turno " + turno.id() + " registrado en la fila de espera (secuencia "
                + turno.secuencia() + "). Todas las ventanillas están ocupadas.";
    }

    public static String atencionFinalizada(Turno turno) {
        return "Atención del turno " + turno.id() + " finalizada en la ventanilla "
                + turno.ventanillaAsignada() + ". La ventanilla quedó libre.";
    }

    public static String atencionFinalizada(Turno turnoFinalizado, Optional<Turno> turnoAsignado) {
        if (turnoAsignado != null && turnoAsignado.isPresent()) {
            Turno siguiente = turnoAsignado.get();
            return "Atención del turno " + turnoFinalizado.id() + " finalizada en la ventanilla "
                    + turnoFinalizado.ventanillaAsignada() + ". Se asignó automáticamente el turno "
                    + siguiente.id() + " a la ventanilla " + siguiente.ventanillaAsignada() + ".";
        }
        return atencionFinalizada(turnoFinalizado);
    }

    public static String turnoCancelado(Turno turno) {
        return "Turno " + turno.id() + " cancelado correctamente y retirado de la fila de espera.";
    }

    public static String ventanillasConsultadas(List<Ventanilla> ventanillas) {
        long ocupadas = ventanillas.stream().filter(Ventanilla::estaOcupada).count();
        long libres = ventanillas.size() - ocupadas;
        return "Ventanillas consultadas: " + ocupadas + " ocupada(s), " + libres + " libre(s).";
    }

    public static String ventanillaConsultada(Ventanilla ventanilla) {
        if (ventanilla.estaOcupada()) {
            return "Ventanilla " + ventanilla.id() + " ocupada atendiendo el turno "
                    + ventanilla.turnoActual().id() + ".";
        }
        return "Ventanilla " + ventanilla.id() + " disponible (libre).";
    }

    public static String filaConsultada(int cantidad) {
        if (cantidad == 0) {
            return "La fila de espera está vacía.";
        }
        return "Fila de espera consultada: " + cantidad + " turno(s) en espera.";
    }

    public static String historialConsultado(int cantidad) {
        if (cantidad == 0) {
            return "El historial no contiene turnos registrados.";
        }
        return "Historial consultado: " + cantidad + " turno(s) registrados.";
    }

    public static String historialTerminalesConsultado(int cantidad) {
        if (cantidad == 0) {
            return "El historial de turnos cerrados está vacío.";
        }
        return "Historial de cerrados consultado: " + cantidad
                + " turno(s) atendido(s) o cancelado(s).";
    }

    public static String turnoConsultado(Turno turno) {
        return "Turno " + turno.id() + " encontrado en estado '" + turno.estado().etiqueta() + "'.";
    }

    public static String turnoNoEncontrado(String idTurno) {
        return "No existe ningún turno registrado con el identificador '" + idTurno + "'.";
    }

    public static String operacionRechazada(ExcepcionDominio excepcion) {
        if (excepcion == null || excepcion.getMessage() == null || excepcion.getMessage().isBlank()) {
            return "La operación fue rechazada por incumplir una regla de negocio.";
        }
        return excepcion.getMessage();
    }

    public static String errorCargaInicial(Throwable causa) {
        return "No fue posible cargar los datos persistidos al iniciar: " + detalleCausa(causa)
                + " No se sobrescribieron los archivos existentes.";
    }

    public static String errorPersistenciaOperacion(String operacion, Throwable causa) {
        return "No se pudo completar '" + operacion + "' porque falló el guardado en disco: "
                + detalleCausa(causa) + " Se conservó el estado previo sin cambios parciales.";
    }

    public static String errorRecarga(Throwable causa) {
        return "No se pudo recargar el estado desde disco: " + detalleCausa(causa);
    }

    public static String repositorioNulo() {
        return "El repositorio de turnos es obligatorio para iniciar el servicio.";
    }

    public static String relojNulo() {
        return "El reloj del sistema es obligatorio para iniciar el servicio.";
    }

    private static String detalleCausa(Throwable causa) {
        if (causa == null || causa.getMessage() == null || causa.getMessage().isBlank()) {
            return "error de entrada/salida no especificado.";
        }
        return causa.getMessage();
    }
}
