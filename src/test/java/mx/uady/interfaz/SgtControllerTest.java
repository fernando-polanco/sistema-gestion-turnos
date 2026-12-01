package mx.uady.interfaz;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import mx.uady.aplicacion.TurnoService;
import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.Turno;
import mx.uady.persistencia.EtapaGuardado;
import mx.uady.persistencia.RepositorioTurnosCsv;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas de integración de interfaz JavaFX: FXML + SgtController + TurnoService + CSV")
class SgtControllerTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @TempDir
    Path tempDir;

    @BeforeAll
    static void iniciarToolkitJavaFx() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException yaIniciado) {
            // El runtime JavaFX ya estaba activo en la JVM de pruebas.
        }
    }

    @Test
    @DisplayName("RI-01, RI-03, SCRUM-38 a SCRUM-45: Carga FXML y flujos completos sincronizando vistas")
    void cargaFxmlYEjecutaFlujoCompletoConConfirmacionYRechazos() throws Exception {
        RepositorioTurnosCsv repo = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio = TurnoService.iniciar(repo, RELOJ_FIJO).obtenerValor().orElseThrow();

        AtomicBoolean confirmarCancelacion = new AtomicBoolean(false);
        AtomicReference<Turno> turnoConsultadoEnConfirmacion = new AtomicReference<>();
        List<String> erroresCriticos = new ArrayList<>();

        ContextoVista vista = cargarVistaEnJavaFx(
                servicio,
                "Sistema listo.",
                turno -> {
                    turnoConsultadoEnConfirmacion.set(turno);
                    return confirmarCancelacion.get();
                },
                erroresCriticos::add
        );

        ejecutarEnJavaFx(() -> {
            // Verificar etiquetas requeridas por RI-01 y RI-03
            assertEquals("Registrar turno", vista.btnRegistrarTurno.getText());
            assertEquals("Asignar siguiente", vista.btnAsignarV01.getText());
            assertEquals("Asignar siguiente", vista.btnAsignarV02.getText());
            assertEquals("Asignar siguiente", vista.btnAsignarV03.getText());
            assertEquals("Finalizar", vista.btnFinalizarV01.getText());
            assertEquals("Finalizar", vista.btnFinalizarV02.getText());
            assertEquals("Finalizar", vista.btnFinalizarV03.getText());
            assertEquals("Cancelar", vista.btnCancelarTurno.getText());

            assertEquals("Libre", vista.lblEstadoV01.getText());
            assertEquals("Libre", vista.lblEstadoV02.getText());
            assertEquals("Libre", vista.lblEstadoV03.getText());

            // Navegación entre módulos (SCRUM-38)
            vista.controller.alIrAHistorial();
            assertEquals(1, vista.tabPrincipal.getSelectionModel().getSelectedIndex());
            vista.controller.alIrAVentanillas();
            assertEquals(0, vista.tabPrincipal.getSelectionModel().getSelectedIndex());

            // Registrar T-001, T-002, T-003 (SCRUM-41, SCRUM-45)
            vista.controller.alRegistrarTurno();
            vista.controller.alRegistrarTurno();
            vista.controller.alRegistrarTurno();
            assertEquals(3, vista.tblFilaEspera.getItems().size());
            assertEquals("T-001", vista.tblFilaEspera.getItems().getFirst().id());
            assertEquals("En espera", vista.tblFilaEspera.getItems().getFirst().estado().etiqueta());

            // Asignar T-001 en V02 (SCRUM-39, SCRUM-44)
            vista.controller.alAsignarV02();
            assertEquals("En atención", vista.lblEstadoV02.getText());
            assertTrue(vista.lblTurnoV02.getText().contains("T-001"));
            assertEquals("CONFIRMADO", vista.lblTipoMensaje.getText());
            assertEquals(2, vista.tblFilaEspera.getItems().size());

            // Rechazar asignación sobre V02 ocupada (CV-02, SCRUM-44)
            vista.controller.alAsignarV02();
            assertEquals("RECHAZADO", vista.lblTipoMensaje.getText());
            assertTrue(vista.lblMensajeOperacion.getText().contains("V02"));

            // SCRUM-30 / RNF-U04: Intentar cancelar T-002 y rechazar confirmación -> sin cambios
            vista.txtIdCancelar.setText("T-002");
            confirmarCancelacion.set(false);
            vista.controller.alCancelarTurno();
            assertNotNull(turnoConsultadoEnConfirmacion.get());
            assertEquals("T-002", turnoConsultadoEnConfirmacion.get().id());
            assertEquals("CANCELACIÓN ABORTADA", vista.lblTipoMensaje.getText());
            assertEquals(2, vista.tblFilaEspera.getItems().size());

            // SCRUM-30 / SCRUM-42: Confirmar cancelación de T-002
            confirmarCancelacion.set(true);
            vista.controller.alCancelarTurno();
            assertEquals("CONFIRMADO", vista.lblTipoMensaje.getText());
            assertEquals("", vista.txtIdCancelar.getText());
            assertEquals(1, vista.tblFilaEspera.getItems().size());
            assertEquals("T-003", vista.tblFilaEspera.getItems().getFirst().id());

            // Finalizar atención en V02 (SCRUM-39, SCRUM-42)
            vista.controller.alFinalizarV02();
            assertEquals("Libre", vista.lblEstadoV02.getText());
            assertEquals("Sin turno asignado", vista.lblTurnoV02.getText());

            // SCRUM-43: Historial completo (3 turnos) vs cerrados (Atendido + Cancelado = 2 turnos)
            assertEquals(3, vista.tblHistorial.getItems().size());
            vista.rbHistorialTerminales.setSelected(true);
            vista.controller.alCambiarModoHistorial();
            assertEquals(2, vista.tblHistorial.getItems().size());
            assertEquals(EstadoTurno.ATENDIDO, vista.tblHistorial.getItems().get(0).estado());
            assertEquals(EstadoTurno.CANCELADO, vista.tblHistorial.getItems().get(1).estado());
        });

        assertTrue(erroresCriticos.isEmpty());
    }

    @Test
    @DisplayName("RF-12, CV-09, SCRUM-44: Fallo de persistencia comunica error y no altera vistas")
    void falloDePersistenciaInformaErrorYConservaVistasConsistentes() throws Exception {
        RepositorioTurnosCsv repoSano = new RepositorioTurnosCsv(tempDir);
        TurnoService servicioSano = TurnoService.iniciar(repoSano, RELOJ_FIJO).obtenerValor().orElseThrow();
        servicioSano.registrarTurno();

        RepositorioTurnosCsv repoConFallo = new RepositorioTurnosCsv(tempDir, etapa -> {
            if (etapa == EtapaGuardado.DESPUES_DE_APLICAR_TURNOS) {
                throw new UncheckedIOException(new IOException("Fallo simulado en GUI"));
            }
        });
        TurnoService servicioConFallo = TurnoService.iniciar(repoConFallo, RELOJ_FIJO)
                .obtenerValor().orElseThrow();

        List<String> erroresNotificados = new ArrayList<>();
        ContextoVista vista = cargarVistaEnJavaFx(
                servicioConFallo,
                "Inicio correcto.",
                turno -> true,
                erroresNotificados::add
        );

        ejecutarEnJavaFx(() -> {
            assertEquals(1, vista.tblFilaEspera.getItems().size());
            vista.controller.alAsignarV01();

            assertEquals("ERROR DE PERSISTENCIA", vista.lblTipoMensaje.getText());
            assertFalse(erroresNotificados.isEmpty());
            assertEquals("Libre", vista.lblEstadoV01.getText());
            assertEquals(1, vista.tblFilaEspera.getItems().size());
        });
    }

    private ContextoVista cargarVistaEnJavaFx(
            TurnoService servicio,
            String mensajeInicial,
            ConfirmadorCancelacion confirmador,
            java.util.function.Consumer<String> notificadorError
    ) throws Exception {
        CompletableFuture<ContextoVista> futuro = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                FXMLLoader loader = new FXMLLoader(
                        SgtApplication.class.getResource("/mx/uady/interfaz/sgt-principal.fxml"));
                loader.setControllerFactory(tipo -> new SgtController(
                        servicio, mensajeInicial, confirmador, notificadorError));
                Parent raiz = loader.load();
                SgtController controller = loader.getController();
                futuro.complete(new ContextoVista(raiz, controller));
            } catch (Throwable t) {
                futuro.completeExceptionally(t);
            }
        });
        return futuro.get(10, TimeUnit.SECONDS);
    }

    private static void ejecutarEnJavaFx(Runnable accion) throws Exception {
        CompletableFuture<Void> futuro = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                accion.run();
                futuro.complete(null);
            } catch (Throwable t) {
                futuro.completeExceptionally(t);
            }
        });
        futuro.get(10, TimeUnit.SECONDS);
    }

    private static final class ContextoVista {
        final SgtController controller;
        final TabPane tabPrincipal;
        final Label lblTipoMensaje;
        final Label lblMensajeOperacion;
        final Label lblEstadoV01;
        final Label lblEstadoV02;
        final Label lblEstadoV03;
        final Label lblTurnoV02;
        final Button btnRegistrarTurno;
        final Button btnAsignarV01;
        final Button btnAsignarV02;
        final Button btnAsignarV03;
        final Button btnFinalizarV01;
        final Button btnFinalizarV02;
        final Button btnFinalizarV03;
        final Button btnCancelarTurno;
        final TextField txtIdCancelar;
        final RadioButton rbHistorialTerminales;
        final TableView<Turno> tblFilaEspera;
        final TableView<Turno> tblHistorial;

        @SuppressWarnings("unchecked")
        ContextoVista(Parent raiz, SgtController controller) {
            this.controller = controller;
            this.tabPrincipal = (TabPane) raiz.lookup("#tabPrincipal");
            this.lblTipoMensaje = (Label) raiz.lookup("#lblTipoMensaje");
            this.lblMensajeOperacion = (Label) raiz.lookup("#lblMensajeOperacion");
            this.lblEstadoV01 = (Label) raiz.lookup("#lblEstadoV01");
            this.lblEstadoV02 = (Label) raiz.lookup("#lblEstadoV02");
            this.lblEstadoV03 = (Label) raiz.lookup("#lblEstadoV03");
            this.lblTurnoV02 = (Label) raiz.lookup("#lblTurnoV02");
            this.btnRegistrarTurno = (Button) raiz.lookup("#btnRegistrarTurno");
            this.btnAsignarV01 = (Button) raiz.lookup("#btnAsignarV01");
            this.btnAsignarV02 = (Button) raiz.lookup("#btnAsignarV02");
            this.btnAsignarV03 = (Button) raiz.lookup("#btnAsignarV03");
            this.btnFinalizarV01 = (Button) raiz.lookup("#btnFinalizarV01");
            this.btnFinalizarV02 = (Button) raiz.lookup("#btnFinalizarV02");
            this.btnFinalizarV03 = (Button) raiz.lookup("#btnFinalizarV03");
            this.btnCancelarTurno = (Button) raiz.lookup("#btnCancelarTurno");
            this.txtIdCancelar = (TextField) raiz.lookup("#txtIdCancelar");
            this.rbHistorialTerminales = (RadioButton) raiz.lookup("#rbHistorialTerminales");
            this.tblFilaEspera = (TableView<Turno>) raiz.lookup("#tblFilaEspera");
            this.tblHistorial = (TableView<Turno>) raiz.lookup("#tblHistorial");
        }
    }
}
