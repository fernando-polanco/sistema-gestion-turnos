package mx.uady.integracion;

import mx.uady.aplicacion.TurnoService;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import mx.uady.persistencia.RepositorioTurnosCsv;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas de rendimiento con carga de 200 turnos (SCRUM-51, RNF-P01)")
class RendimientoSistemaTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("RNF-P01: Operaciones normales con 200 turnos persistidos responden muy por debajo de 2 segundos")
    void operacionesNormalesConDoscientosTurnosBajoDosSegundos() {
        RepositorioTurnosCsv repo = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio = TurnoService.iniciar(repo, RELOJ_FIJO).obtenerValor().orElseThrow();

        // Precargar 199 turnos en el sistema
        for (int i = 0; i < 199; i++) {
            assertTrue(servicio.registrarTurno().esConfirmado());
        }

        // Medir cada operación normal con una carga de 200 turnos (RNF-P01: <= 2 segundos)
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            assertTrue(servicio.registrarTurno().esConfirmado());
            List<Turno> fila = servicio.consultarFilaEspera().obtenerValor().orElseThrow();
            assertEquals(200, fila.size());

            assertTrue(servicio.asignarSiguienteTurno(IdVentanilla.V01).esConfirmado());
            assertTrue(servicio.asignarSiguienteTurno(IdVentanilla.V02).esConfirmado());
            assertTrue(servicio.asignarSiguienteTurno(IdVentanilla.V03).esConfirmado());

            assertTrue(servicio.finalizarAtencion(IdVentanilla.V01).esConfirmado());
            assertTrue(servicio.cancelarTurno("T-010").esConfirmado());

            List<Turno> historial = servicio.consultarHistorial().obtenerValor().orElseThrow();
            assertEquals(200, historial.size());
        });

        // Verificar recuperación tras reinicio con los 200 turnos también bajo 2 segundos
        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            TurnoService recuperado = TurnoService.iniciar(new RepositorioTurnosCsv(tempDir), RELOJ_FIJO)
                    .obtenerValor().orElseThrow();
            assertEquals(200, recuperado.consultarHistorial().obtenerValor().orElseThrow().size());
            assertEquals(196, recuperado.consultarFilaEspera().obtenerValor().orElseThrow().size());
        });
    }
}
