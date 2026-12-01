package mx.uady.integracion;

import mx.uady.aplicacion.EstadoSistema;
import mx.uady.aplicacion.ResultadoOperacion;
import mx.uady.aplicacion.TurnoService;
import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import mx.uady.dominio.Ventanilla;
import mx.uady.persistencia.EtapaGuardado;
import mx.uady.persistencia.RepositorioTurnosCsv;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas de integración del sistema: TurnoService + Dominio + RepositorioTurnosCsv (CV-01 a CV-10)")
class IntegracionSistemaTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("CV-01 a CV-06: Flujo operativo completo con asignación, límites, finalización y cancelación")
    void verificaEscenariosOperativosCv01ACv06() {
        RepositorioTurnosCsv repo = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio = TurnoService.iniciar(repo, RELOJ_FIJO).obtenerValor().orElseThrow();

        // CV-01: Registrar T1, T2, T3 y asignar desde V02 y V01
        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t2 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t3 = servicio.registrarTurno().obtenerValor().orElseThrow();

        Turno asignadoV02 = servicio.asignarSiguienteTurno(IdVentanilla.V02).obtenerValor().orElseThrow();
        Turno asignadoV01 = servicio.asignarSiguienteTurno(IdVentanilla.V01).obtenerValor().orElseThrow();

        assertEquals(t1.id(), asignadoV02.id());
        assertEquals(t2.id(), asignadoV01.id());
        assertEquals(List.of(t3), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-02: Con V02 ocupada, rechazar asignación sobre V02 sin alterar turno ni fila
        ResultadoOperacion<Turno> cv02 = servicio.asignarSiguienteTurno(IdVentanilla.V02);
        assertTrue(cv02.esRechazado());
        assertEquals(t1.id(), servicio.consultarVentanilla(IdVentanilla.V02)
                .obtenerValor().orElseThrow().turnoActual().id());
        assertEquals(List.of(t3), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-03: Con las tres ventanillas ocupadas y pendientes en fila, no se habilita cuarta atención
        Turno t4 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t5 = servicio.registrarTurno().obtenerValor().orElseThrow();
        servicio.asignarSiguienteTurno(IdVentanilla.V03); // ocupa V03 con T3

        List<Ventanilla> tresOcupadas = servicio.consultarVentanillas().obtenerValor().orElseThrow();
        assertEquals(3, tresOcupadas.size());
        assertTrue(tresOcupadas.stream().allMatch(Ventanilla::estaOcupada));
        assertTrue(servicio.asignarSiguienteTurno(IdVentanilla.V01).esRechazado());
        assertTrue(servicio.asignarSiguienteTurno(IdVentanilla.V02).esRechazado());
        assertTrue(servicio.asignarSiguienteTurno(IdVentanilla.V03).esRechazado());
        assertTrue(servicio.asignarSiguienteTurno("V04").esRechazado());
        assertEquals(List.of(t4, t5), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-06: Intentar cancelar turno En atención es rechazado y conserva ventanilla ocupada
        ResultadoOperacion<Turno> cv06 = servicio.cancelarTurno(t1.id());
        assertTrue(cv06.esRechazado());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V02).obtenerValor().orElseThrow().estaOcupada());

        // CV-04: Finalizar turno en V02 la libera y permite asignar el siguiente pendiente (T4)
        Turno finalizadoV02 = servicio.finalizarAtencion(IdVentanilla.V02).obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.ATENDIDO, finalizadoV02.estado());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V02).obtenerValor().orElseThrow().estaLibre());

        // CV-05: Cancelar T4 en espera, comprobar que la siguiente asignación omite T4 y toma T5
        Turno canceladoT4 = servicio.cancelarTurno(t4.id()).obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.CANCELADO, canceladoT4.estado());

        Turno siguienteEnV02 = servicio.asignarSiguienteTurno(IdVentanilla.V02).obtenerValor().orElseThrow();
        assertEquals(t5.id(), siguienteEnV02.id());
        assertTrue(servicio.consultarFilaEspera().obtenerValor().orElseThrow().isEmpty());
    }

    @Test
    @DisplayName("CV-07, CV-08, CV-10, SCRUM-50: Persistencia, recuperación tras reinicio e historial completo")
    void verificaPersistenciaReinicioEHistorialCv07Cv08Cv10() {
        RepositorioTurnosCsv repoInicial = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio1 = TurnoService.iniciar(repoInicial, RELOJ_FIJO).obtenerValor().orElseThrow();

        Turno t1 = servicio1.registrarTurno().obtenerValor().orElseThrow();
        Turno t2 = servicio1.registrarTurno().obtenerValor().orElseThrow();
        Turno t3 = servicio1.registrarTurno().obtenerValor().orElseThrow();
        Turno t4 = servicio1.registrarTurno().obtenerValor().orElseThrow();

        servicio1.asignarSiguienteTurno(IdVentanilla.V01); // T1 en V01
        servicio1.finalizarAtencion(IdVentanilla.V01);     // T1 Atendido
        servicio1.asignarSiguienteTurno(IdVentanilla.V02); // T2 en V02 (queda En atención)
        servicio1.cancelarTurno(t3.id());                  // T3 Cancelado; T4 queda En espera

        // Simular cierre normal y reinicio con nueva instancia de repositorio y servicio
        RepositorioTurnosCsv repoReinicio = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio2 = TurnoService.iniciar(repoReinicio, RELOJ_FIJO).obtenerValor().orElseThrow();

        EstadoSistema recuperado = servicio2.consultarEstadoSistema().obtenerValor().orElseThrow();
        assertEquals(4L, recuperado.ultimaSecuencia());
        assertEquals(List.of(t4), recuperado.filaEspera());
        assertTrue(recuperado.ventanillas().get(0).estaLibre());
        assertTrue(recuperado.ventanillas().get(1).estaOcupada());
        assertEquals(t2.id(), recuperado.ventanillas().get(1).turnoActual().id());
        assertTrue(recuperado.ventanillas().get(2).estaLibre());

        // CV-08: Nuevo registro tras reinicio no reutiliza ningún ID ni secuencia
        Turno t5 = servicio2.registrarTurno().obtenerValor().orElseThrow();
        assertEquals("T-005", t5.id());
        assertEquals(5L, t5.secuencia());
        assertEquals(List.of(t4, t5), servicio2.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-10 y RF-10: Atendido y Cancelado consultables en historial, y todos los estados visibles
        List<Turno> terminales = servicio2.consultarHistorialTerminales().obtenerValor().orElseThrow();
        assertEquals(List.of(t1.id(), t3.id()), terminales.stream().map(Turno::id).toList());
        assertEquals(EstadoTurno.ATENDIDO, terminales.get(0).estado());
        assertEquals(EstadoTurno.CANCELADO, terminales.get(1).estado());

        List<Turno> historialCompleto = servicio2.consultarHistorial().obtenerValor().orElseThrow();
        assertEquals(5, historialCompleto.size());
    }

    @Test
    @DisplayName("CV-09 y RD-02: Interrupción de guardado en servicio revierte disco y memoria sin éxito falso")
    void verificaInterrupcionControladaCv09() throws IOException {
        RepositorioTurnosCsv repoSano = new RepositorioTurnosCsv(tempDir);
        TurnoService servicioSano = TurnoService.iniciar(repoSano, RELOJ_FIJO).obtenerValor().orElseThrow();
        Turno t1 = servicioSano.registrarTurno().obtenerValor().orElseThrow();
        Turno t2 = servicioSano.registrarTurno().obtenerValor().orElseThrow();
        servicioSano.asignarSiguienteTurno(IdVentanilla.V01);

        String turnosAntes = Files.readString(repoSano.archivoTurnos(), StandardCharsets.UTF_8);
        String secuenciaAntes = Files.readString(repoSano.archivoSecuencia(), StandardCharsets.UTF_8);

        RepositorioTurnosCsv repoConFallo = new RepositorioTurnosCsv(tempDir, etapa -> {
            if (etapa == EtapaGuardado.DESPUES_DE_APLICAR_TURNOS) {
                throw new UncheckedIOException(new IOException("Interrupción simulada en CV-09"));
            }
        });
        TurnoService servicioConFallo = TurnoService.iniciar(repoConFallo, RELOJ_FIJO)
                .obtenerValor().orElseThrow();

        ResultadoOperacion<Turno> resultado = servicioConFallo.asignarSiguienteTurno(IdVentanilla.V02);
        assertTrue(resultado.esFalloPersistencia());
        assertFalse(resultado.esConfirmado());

        // Estado en memoria y en disco deben conservarse intactos sin relaciones parciales
        assertTrue(servicioConFallo.consultarVentanilla(IdVentanilla.V02).obtenerValor().orElseThrow().estaLibre());
        assertEquals(List.of(t2), servicioConFallo.consultarFilaEspera().obtenerValor().orElseThrow());
        assertEquals(turnosAntes, Files.readString(repoSano.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals(secuenciaAntes, Files.readString(repoSano.archivoSecuencia(), StandardCharsets.UTF_8));

        // Reinicio recupera exactamente el estado consistente previo
        TurnoService trasReinicio = TurnoService.iniciar(new RepositorioTurnosCsv(tempDir), RELOJ_FIJO)
                .obtenerValor().orElseThrow();
        assertEquals(t1.id(), trasReinicio.consultarVentanilla(IdVentanilla.V01)
                .obtenerValor().orElseThrow().turnoActual().id());
        assertTrue(trasReinicio.consultarVentanilla(IdVentanilla.V02).obtenerValor().orElseThrow().estaLibre());
        assertEquals(List.of(t2), trasReinicio.consultarFilaEspera().obtenerValor().orElseThrow());
    }

    @Test
    @DisplayName("RD-03: Arranque con CSV dañado informa PersistenceFailed sin sobrescribir archivos existentes")
    void verificaArranqueSeguroAnteCsvDanadoRd03() throws IOException {
        RepositorioTurnosCsv repo = new RepositorioTurnosCsv(tempDir);
        String contenidoCorrupto = """
                id,secuencia,fecha_hora_registro,estado,ventanilla_asignada
                T-001,1,2026-11-29T10:00:00,EN_ATENCION,
                """;
        Files.writeString(repo.archivoTurnos(), contenidoCorrupto, StandardCharsets.UTF_8);
        Files.writeString(repo.archivoSecuencia(), "ultima_secuencia\n1\n", StandardCharsets.UTF_8);

        ResultadoOperacion<TurnoService> inicio = TurnoService.iniciar(repo, RELOJ_FIJO);
        assertTrue(inicio.esFalloPersistencia());
        assertTrue(inicio.mensaje().contains("No se sobrescribieron"));
        assertEquals(contenidoCorrupto, Files.readString(repo.archivoTurnos(), StandardCharsets.UTF_8));
    }
}
