package mx.uady.interfaz;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import mx.uady.aplicacion.Confirmed;
import mx.uady.aplicacion.EstadoSistema;
import mx.uady.aplicacion.PersistenceFailed;
import mx.uady.aplicacion.Rejected;
import mx.uady.aplicacion.ResultadoOperacion;
import mx.uady.aplicacion.TurnoService;
import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import mx.uady.dominio.Ventanilla;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Controlador JavaFX delgado que conecta la vista FXML con {@link TurnoService}
 * (SCRUM-10, SCRUM-30, SCRUM-38 a SCRUM-45).
 *
 * <p>Toda regla de negocio y persistencia se delega a la capa de aplicación; este
 * controlador únicamente gestiona interacción visual, confirmación explícita de
 * cancelación, mensajes en español y sincronización de tablas y tarjetas.</p>
 */
public class SgtController {

    private static final DateTimeFormatter FORMATO_FECHA_UI =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final TurnoService servicio;
    private final ConfirmadorCancelacion confirmadorCancelacion;
    private final Consumer<String> notificadorErrorPersistencia;
    private final String mensajeInicial;

    @FXML
    private TabPane tabPrincipal;
    @FXML
    private Tab tabOperacion;
    @FXML
    private Tab tabHistorial;

    @FXML
    private Label lblResumenSistema;
    @FXML
    private HBox bannerMensaje;
    @FXML
    private Label lblTipoMensaje;
    @FXML
    private Label lblMensajeOperacion;
    /**
     * Crea el controlador usando diálogos modales JavaFX para confirmación y errores críticos.
     *
     * @param servicio       servicio de aplicación inicializado.
     * @param mensajeInicial mensaje inicial mostrado al abrir la ventana.
     */
    public SgtController(TurnoService servicio, String mensajeInicial) {
        this(
                servicio,
                mensajeInicial,
                SgtController::confirmarCancelacionConDialogo,
                SgtController::mostrarAlertaErrorPersistencia
        );
    }

    /**
     * Crea el controlador con colaboradores inyectables para pruebas automatizadas.
     *
     * @param servicio                     servicio de aplicación.
     * @param mensajeInicial               mensaje inicial de bienvenida o carga.
     * @param confirmadorCancelacion       estrategia de confirmación previa a cancelar.
     * @param notificadorErrorPersistencia estrategia para notificar errores críticos de guardado.
     */
    public SgtController(
            TurnoService servicio,
            String mensajeInicial,
            ConfirmadorCancelacion confirmadorCancelacion,
            Consumer<String> notificadorErrorPersistencia
    ) {
        if (servicio == null) {
            throw new IllegalArgumentException("El servicio de turnos es obligatorio para el controlador.");
        }
        if (confirmadorCancelacion == null) {
            throw new IllegalArgumentException("El confirmador de cancelación es obligatorio.");
        }
        if (notificadorErrorPersistencia == null) {
            throw new IllegalArgumentException("El notificador de errores es obligatorio.");
        }
        this.servicio = servicio;
        this.mensajeInicial = mensajeInicial == null || mensajeInicial.isBlank()
                ? "Sistema listo para operar."
                : mensajeInicial;
        this.confirmadorCancelacion = confirmadorCancelacion;
        this.notificadorErrorPersistencia = notificadorErrorPersistencia;
    }

    @FXML
    public void initialize() {
        mostrarMensajeBanner(TipoBanner.INFO, "INICIO", mensajeInicial);
    }
    private void mostrarMensajeBanner(TipoBanner tipo, String etiqueta, String mensaje) {
        bannerMensaje.getStyleClass().removeAll(
                "banner-info", "banner-exito", "banner-rechazo", "banner-error");
        bannerMensaje.getStyleClass().add(tipo.claseCss);
        lblTipoMensaje.setText(etiqueta);
        lblMensajeOperacion.setText(mensaje);
    }

    private static boolean confirmarCancelacionConDialogo(Turno turno) {
        Alert alerta = new Alert(Alert.AlertType.CONFIRMATION);
        alerta.setTitle("Confirmar cancelación de turno");
        alerta.setHeaderText("¿Desea cancelar el turno pendiente " + turno.id() + "?");
        alerta.setContentText("El turno (secuencia " + turno.secuencia()
                + ") saldrá de la fila de espera y pasará al estado terminal 'Cancelado'. "
                + "Esta acción no se puede deshacer.");

        ButtonType botonConfirmar = new ButtonType("Sí, cancelar turno", ButtonBar.ButtonData.OK_DONE);
        ButtonType botonRechazar = new ButtonType("No, conservar en espera", ButtonBar.ButtonData.CANCEL_CLOSE);
        alerta.getButtonTypes().setAll(botonConfirmar, botonRechazar);

        Optional<ButtonType> respuesta = alerta.showAndWait();
        return respuesta.isPresent() && respuesta.get() == botonConfirmar;
    }

    private static void mostrarAlertaErrorPersistencia(String mensaje) {
        Alert alerta = new Alert(Alert.AlertType.ERROR);
        alerta.setTitle("Error de persistencia");
        alerta.setHeaderText("No se pudo guardar el estado en los archivos CSV");
        alerta.setContentText(mensaje);
        alerta.showAndWait();
    }

    private enum TipoBanner {
        INFO("banner-info"),
        EXITO("banner-exito"),
        RECHAZO("banner-rechazo"),
        ERROR("banner-error");

        private final String claseCss;

        TipoBanner(String claseCss) {
            this.claseCss = claseCss;
        }
    }
}