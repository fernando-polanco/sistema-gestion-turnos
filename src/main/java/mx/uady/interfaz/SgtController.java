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

    @FXML
    private VBox cardV01;
    @FXML
    private Label lblEstadoV01;
    @FXML
    private Label lblTurnoV01;
    @FXML
    private Button btnAsignarV01;

    @FXML
    private VBox cardV02;
    @FXML
    private Label lblEstadoV02;
    @FXML
    private Label lblTurnoV02;

    @FXML
    private VBox cardV03;
    @FXML
    private Label lblEstadoV03;
    @FXML
    private Label lblTurnoV03;
    @FXML
    private Button btnRegistrarTurno;
    @FXML
    private Label lblUltimoRegistro;
    @FXML
    private TextField txtIdCancelar;

    @FXML
    private Label lblConteoFila;
    @FXML
    private TableView<Turno> tblFilaEspera;
    @FXML
    private TableColumn<Turno, String> colFilaSecuencia;
    @FXML
    private TableColumn<Turno, String> colFilaId;
    @FXML
    private TableColumn<Turno, String> colFilaFecha;
    @FXML
    private TableColumn<Turno, String> colFilaEstado;

    @FXML
    private RadioButton rbHistorialTerminales;
    @FXML
    private Label lblConteoHistorial;
    @FXML
    private TableView<Turno> tblHistorial;
    @FXML
    private TableColumn<Turno, String> colHistId;
    @FXML
    private TableColumn<Turno, String> colHistSecuencia;
    @FXML
    private TableColumn<Turno, String> colHistFecha;
    @FXML
    private TableColumn<Turno, String> colHistEstado;
    @FXML
    private TableColumn<Turno, String> colHistVentanilla;

    private EstadoSistema ultimoEstado;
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
        configurarColumnasFila();
        configurarColumnasHistorial();
        configurarSeleccionFila();

        sincronizarVistas();
        mostrarMensajeBanner(TipoBanner.INFO, "INICIO", mensajeInicial);
    }
    @FXML
    public void alIrAVentanillas() {
        tabPrincipal.getSelectionModel().select(tabOperacion);
        btnAsignarV01.requestFocus();
    }

    @FXML
    public void alIrARegistro() {
        tabPrincipal.getSelectionModel().select(tabOperacion);
        btnRegistrarTurno.requestFocus();
    }

    @FXML
    public void alIrAFila() {
        tabPrincipal.getSelectionModel().select(tabOperacion);
        tblFilaEspera.requestFocus();
    }

    @FXML
    public void alIrAHistorial() {
        tabPrincipal.getSelectionModel().select(tabHistorial);
        tblHistorial.requestFocus();
    }

    @FXML
    public void alActualizar() {
        ResultadoOperacion<EstadoSistema> resultado = servicio.consultarEstadoSistema();
        switch (resultado) {
            case Confirmed<EstadoSistema> c -> {
                aplicarEstadoEnVistas(c.valor());
                mostrarMensajeBanner(TipoBanner.INFO, "ACTUALIZADO", c.mensaje());
            }
            case Rejected<EstadoSistema> r ->
                    mostrarMensajeBanner(TipoBanner.RECHAZO, "RECHAZADO", r.mensaje());
            case PersistenceFailed<EstadoSistema> p ->
                    manejarFalloPersistencia(p.mensaje());
        }
    }

    @FXML
    public void alRegistrarTurno() {
        ResultadoOperacion<Turno> resultado = servicio.registrarTurno();
        procesarResultadoOperacion(resultado, turno ->
                lblUltimoRegistro.setText("Último turno registrado: " + turno.id()
                        + " (" + turno.estado().etiqueta() + ")"));
    }

    @FXML
    public void alAsignarV01() {
        asignarSiguiente(IdVentanilla.V01);
    }

    @FXML
    public void alAsignarV02() {
        asignarSiguiente(IdVentanilla.V02);
    }

    @FXML
    public void alAsignarV03() {
        asignarSiguiente(IdVentanilla.V03);
    }

    @FXML
    public void alFinalizarV01() {
        finalizarAtencion(IdVentanilla.V01);
    }

    @FXML
    public void alFinalizarV02() {
        finalizarAtencion(IdVentanilla.V02);
    }

    @FXML
    public void alFinalizarV03() {
        finalizarAtencion(IdVentanilla.V03);
    }

    @FXML
    public void alCancelarTurno() {
        String idIngresado = txtIdCancelar.getText();
        ResultadoOperacion<Turno> consulta = servicio.consultarTurno(idIngresado);

        if (consulta instanceof Confirmed<Turno>(Turno turno, String ignored)
                && turno.estado() == EstadoTurno.EN_ESPERA) {
            boolean confirmado = confirmadorCancelacion.confirmar(turno);
            if (!confirmado) {
                mostrarMensajeBanner(
                        TipoBanner.INFO,
                        "CANCELACIÓN ABORTADA",
                        "La cancelación del turno " + turno.id()
                                + " fue cancelada por el operador. El turno permanece en espera."
                );
                return;
            }
        }

        ResultadoOperacion<Turno> resultado = servicio.cancelarTurno(idIngresado);
        procesarResultadoOperacion(resultado, turno -> txtIdCancelar.clear());
    }

    @FXML
    public void alCambiarModoHistorial() {
        if (ultimoEstado != null) {
            actualizarTablaHistorial(ultimoEstado);
        } else {
            sincronizarVistas();
        }
    }

    private void asignarSiguiente(IdVentanilla ventanilla) {
        ResultadoOperacion<Turno> resultado = servicio.asignarSiguienteTurno(ventanilla);
        procesarResultadoOperacion(resultado, turno -> {
        });
    }

    private void finalizarAtencion(IdVentanilla ventanilla) {
        ResultadoOperacion<Turno> resultado = servicio.finalizarAtencion(ventanilla);
        procesarResultadoOperacion(resultado, turno -> {
        });
    }

    private void procesarResultadoOperacion(
            ResultadoOperacion<Turno> resultado,
            Consumer<Turno> alConfirmar
    ) {
        switch (resultado) {
            case Confirmed<Turno> c -> {
                alConfirmar.accept(c.valor());
                sincronizarVistas();
                mostrarMensajeBanner(TipoBanner.EXITO, "CONFIRMADO", c.mensaje());
            }
            case Rejected<Turno> r ->
                    mostrarMensajeBanner(TipoBanner.RECHAZO, "RECHAZADO", r.mensaje());
            case PersistenceFailed<Turno> p -> {
                sincronizarVistas();
                manejarFalloPersistencia(p.mensaje());
            }
        }
    }

    private void sincronizarVistas() {
        ResultadoOperacion<EstadoSistema> consulta = servicio.consultarEstadoSistema();
        if (consulta instanceof Confirmed<EstadoSistema>(EstadoSistema estado, String ignored)) {
            aplicarEstadoEnVistas(estado);
        }
    }
    private void aplicarEstadoEnVistas(EstadoSistema estado) {
        this.ultimoEstado = estado;

        for (Ventanilla ventanilla : estado.ventanillas()) {
            actualizarTarjetaVentanilla(ventanilla);
        }
        List<Turno> fila = estado.filaEspera();
        tblFilaEspera.setItems(FXCollections.observableArrayList(fila));
        lblConteoFila.setText(fila.size() + " turno(s) en espera");

        actualizarTablaHistorial(estado);

        long ocupadas = estado.ventanillas().stream().filter(Ventanilla::estaOcupada).count();
        lblResumenSistema.setText(
                "En espera: " + fila.size()
                        + " | En atención: " + ocupadas
                        + " | Registrados: " + estado.historialCompleto().size()
        );
    }

    private void actualizarTablaHistorial(EstadoSistema estado) {
        boolean soloTerminales = rbHistorialTerminales != null && rbHistorialTerminales.isSelected();
        List<Turno> registros = soloTerminales
                ? estado.historialTerminales()
                : estado.historialCompleto();
        tblHistorial.setItems(FXCollections.observableArrayList(registros));
        lblConteoHistorial.setText(registros.size() + " turno(s)");
    }

    private void actualizarTarjetaVentanilla(Ventanilla ventanilla) {
        VBox tarjeta;
        Label lblEstado;
        Label lblTurno;

        switch (ventanilla.id()) {
            case V01 -> {
                tarjeta = cardV01;
                lblEstado = lblEstadoV01;
                lblTurno = lblTurnoV01;
            }
            case V02 -> {
                tarjeta = cardV02;
                lblEstado = lblEstadoV02;
                lblTurno = lblTurnoV02;
            }
            case V03 -> {
                tarjeta = cardV03;
                lblEstado = lblEstadoV03;
                lblTurno = lblTurnoV03;
            }
            default -> throw new IllegalStateException("Ventanilla no esperada: " + ventanilla.id());
        }

        tarjeta.getStyleClass().removeAll("ventanilla-libre", "ventanilla-ocupada");
        lblEstado.getStyleClass().removeAll("estado-libre", "estado-ocupada");

        if (ventanilla.estaOcupada()) {
            Turno actual = ventanilla.turnoActual();
            tarjeta.getStyleClass().add("ventanilla-ocupada");
            lblEstado.getStyleClass().add("estado-ocupada");
            lblEstado.setText(actual.estado().etiqueta());
            lblTurno.setText("Turno: " + actual.id() + " (sec. " + actual.secuencia() + ")");
        } else {
            tarjeta.getStyleClass().add("ventanilla-libre");
            lblEstado.getStyleClass().add("estado-libre");
            lblEstado.setText("Libre");
            lblTurno.setText("Sin turno asignado");
        }
    }

    private void configurarColumnasFila() {
        colFilaSecuencia.setCellValueFactory(dato ->
                new SimpleStringProperty(String.valueOf(dato.getValue().secuencia())));
        colFilaId.setCellValueFactory(dato ->
                new SimpleStringProperty(dato.getValue().id()));
        colFilaFecha.setCellValueFactory(dato ->
                new SimpleStringProperty(FORMATO_FECHA_UI.format(dato.getValue().fechaHoraRegistro())));
        colFilaEstado.setCellValueFactory(dato ->
                new SimpleStringProperty(dato.getValue().estado().etiqueta()));
    }

    private void configurarColumnasHistorial() {
        colHistId.setCellValueFactory(dato ->
                new SimpleStringProperty(dato.getValue().id()));
        colHistSecuencia.setCellValueFactory(dato ->
                new SimpleStringProperty(String.valueOf(dato.getValue().secuencia())));
        colHistFecha.setCellValueFactory(dato ->
                new SimpleStringProperty(FORMATO_FECHA_UI.format(dato.getValue().fechaHoraRegistro())));
        colHistEstado.setCellValueFactory(dato ->
                new SimpleStringProperty(dato.getValue().estado().etiqueta()));
        colHistVentanilla.setCellValueFactory(dato -> {
            IdVentanilla ventanilla = dato.getValue().ventanillaAsignada();
            return new SimpleStringProperty(ventanilla != null ? ventanilla.name() : "—");
        });
    }

    private void configurarSeleccionFila() {
        tblFilaEspera.getSelectionModel().selectedItemProperty().addListener((obs, anterior, seleccionado) -> {
            if (seleccionado != null) {
                txtIdCancelar.setText(seleccionado.id());
            }
        });
    }

    private void manejarFalloPersistencia(String mensaje) {
        mostrarMensajeBanner(TipoBanner.ERROR, "ERROR DE PERSISTENCIA", mensaje);
        notificadorErrorPersistencia.accept(mensaje);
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