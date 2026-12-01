package mx.uady.interfaz;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import mx.uady.aplicacion.Confirmed;
import mx.uady.aplicacion.PersistenceFailed;
import mx.uady.aplicacion.Rejected;
import mx.uady.aplicacion.ResultadoOperacion;
import mx.uady.aplicacion.TurnoService;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Aplicación JavaFX principal del Sistema de Gestión de Turnos Universitarios (SGT)
 * (SCRUM-10, SCRUM-38).
 *
 * <p>Recibe un proveedor de {@link TurnoService} configurado desde la raíz de composición
 * ({@code mx.uady.Main}), carga la vista FXML con su hoja de estilos CSS e inicializa la
 * ventana principal sin depender directamente de la capa de persistencia.</p>
 */
public class SgtApplication extends Application {

    private static final String RUTA_FXML = "/mx/uady/interfaz/sgt-principal.fxml";
    private static final String RUTA_CSS = "/mx/uady/interfaz/sgt-estilos.css";
    private static final String TITULO_VENTANA =
            "Sistema de Gestión de Turnos Universitarios (SGT) — v1.0.0";

    private static volatile Supplier<ResultadoOperacion<TurnoService>> proveedorServicio;

    /**
     * Configura la fábrica que provee el servicio de aplicación al iniciar la interfaz.
     *
     * @param proveedor proveedor de {@link TurnoService}.
     */
    public static void establecerProveedorServicio(Supplier<ResultadoOperacion<TurnoService>> proveedor) {
        if (proveedor == null) {
            throw new IllegalArgumentException("El proveedor del servicio de turnos es obligatorio.");
        }
        proveedorServicio = proveedor;
    }

    @Override
    public void start(Stage stage) {
        Supplier<ResultadoOperacion<TurnoService>> proveedor = proveedorServicio;
        if (proveedor == null) {
            mostrarErrorCriticoYSalir(
                    "Error de inicialización",
                    "No se configuró el servicio de turnos antes de iniciar la interfaz."
            );
            return;
        }

        ResultadoOperacion<TurnoService> resultadoInicio = proveedor.get();
        switch (resultadoInicio) {
            case Confirmed<TurnoService> confirmado ->
                    abrirVentanaPrincipal(stage, confirmado.valor(), confirmado.mensaje());
            case Rejected<TurnoService> rechazado ->
                    mostrarErrorCriticoYSalir("Error de configuración", rechazado.mensaje());
            case PersistenceFailed<TurnoService> fallo ->
                    mostrarErrorCriticoYSalir(
                            "No fue posible recuperar los datos guardados",
                            fallo.mensaje()
                    );
        }
    }

    private void abrirVentanaPrincipal(Stage stage, TurnoService servicio, String mensajeInicio) {
        try {
            URL recursoFxml = Objects.requireNonNull(
                    SgtApplication.class.getResource(RUTA_FXML),
                    "No se encontró el archivo FXML: " + RUTA_FXML
            );
            FXMLLoader loader = new FXMLLoader(recursoFxml);
            loader.setControllerFactory(tipo -> {
                if (tipo == SgtController.class) {
                    return new SgtController(servicio, mensajeInicio);
                }
                throw new IllegalArgumentException("Controlador no soportado: " + tipo.getName());
            });

            Parent raiz = loader.load();
            Scene escena = new Scene(raiz);

            URL recursoCss = SgtApplication.class.getResource(RUTA_CSS);
            if (recursoCss != null) {
                escena.getStylesheets().add(recursoCss.toExternalForm());
            }

            stage.setTitle(TITULO_VENTANA);
            stage.setMinWidth(960);
            stage.setMinHeight(660);
            stage.setScene(escena);
            stage.show();
        } catch (IOException | RuntimeException e) {
            mostrarErrorCriticoYSalir(
                    "No fue posible cargar la interfaz gráfica",
                    "Ocurrió un problema al cargar la vista principal: " + e.getMessage()
            );
        }
    }

    private void mostrarErrorCriticoYSalir(String encabezado, String detalle) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle("Sistema de Gestión de Turnos Universitarios (SGT)");
        alerta.setHeaderText(encabezado);
        alerta.setContentText(detalle);
        alerta.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alerta.getDialogPane().setPrefWidth(540);
        alerta.setResizable(true);
        alerta.showAndWait();
        Platform.exit();
    }
}
