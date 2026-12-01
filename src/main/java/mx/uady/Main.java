package mx.uady;

import javafx.application.Application;
import mx.uady.aplicacion.TurnoService;
import mx.uady.interfaz.SgtApplication;
import mx.uady.persistencia.RepositorioTurnosCsv;

/**
 * Raíz de composición y punto de entrada principal del Sistema de Gestión de Turnos (SGT)
 * (SCRUM-10).
 *
 * <p>Conecta la capa de persistencia ({@link RepositorioTurnosCsv} sobre {@code datos/}) con la
 * capa de aplicación ({@link TurnoService}) y lanza la interfaz gráfica JavaFX mediante
 * {@link SgtApplication}.</p>
 */
public final class Main {

    private Main() {
    }

    /**
     * Inicia la aplicación de escritorio JavaFX conectando persistencia, aplicación e interfaz.
     *
     * @param args argumentos de línea de comandos.
     */
    public static void main(String[] args) {
        SgtApplication.establecerProveedorServicio(() -> TurnoService.iniciar(new RepositorioTurnosCsv()));
        Application.launch(SgtApplication.class, args);
    }
}
