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
    @DisplayName("Primera ejecución sin carpeta datos/ crea la estructura inicial vacía y arranca normalmente")
    void verificaPrimeraEjecucionCreaEstructuraBaseYArrancaNormalmente() throws IOException {
        Path carpetaDatos = tempDir.resolve("datos");
        assertFalse(Files.exists(carpetaDatos));

        RepositorioTurnosCsv repo = new RepositorioTurnosCsv(carpetaDatos);
        ResultadoOperacion<TurnoService> inicio = TurnoService.iniciar(repo, RELOJ_FIJO);

        assertTrue(inicio.esConfirmado());
        assertTrue(Files.isDirectory(carpetaDatos));
        assertTrue(Files.isRegularFile(repo.archivoTurnos()));
        assertTrue(Files.isRegularFile(repo.archivoSecuencia()));
        assertEquals(
                "id,secuencia,fecha_hora_registro,estado,ventanilla_asignada\n",
                Files.readString(repo.archivoTurnos(), StandardCharsets.UTF_8)
        );
        assertEquals("ultima_secuencia\n0\n", Files.readString(repo.archivoSecuencia(), StandardCharsets.UTF_8));

        TurnoService servicio = inicio.obtenerValor().orElseThrow();
        EstadoSistema estadoInicial = servicio.consultarEstadoSistema().obtenerValor().orElseThrow();
        assertEquals(0L, estadoInicial.ultimaSecuencia());
        assertTrue(estadoInicial.historialCompleto().isEmpty());

        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        assertEquals("T-001", t1.id());
        assertEquals(1L, t1.secuencia());
    }

    @Test
    @DisplayName("CV-01 a CV-06: Flujo operativo automático con prioridad V01 > V02 > V03, saturación, finalización y cancelación")
    void verificaEscenariosOperativosCv01ACv06() {
        RepositorioTurnosCsv repo = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio = TurnoService.iniciar(repo, RELOJ_FIJO).obtenerValor().orElseThrow();

        // CV-01: Registrar T1, T2, T3 se asignan automáticamente en prioridad V01 -> V02 -> V03
        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t2 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t3 = servicio.registrarTurno().obtenerValor().orElseThrow();

        assertEquals(IdVentanilla.V01, t1.ventanillaAsignada());
        assertEquals(IdVentanilla.V02, t2.ventanillaAsignada());
        assertEquals(IdVentanilla.V03, t3.ventanillaAsignada());
        assertTrue(servicio.consultarFilaEspera().obtenerValor().orElseThrow().isEmpty());

        // CV-03: Con las tres ventanillas ocupadas, los nuevos turnos esperan en la fila FIFO
        Turno t4 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t5 = servicio.registrarTurno().obtenerValor().orElseThrow();

        List<Ventanilla> tresOcupadas = servicio.consultarVentanillas().obtenerValor().orElseThrow();
        assertEquals(3, tresOcupadas.size());
        assertTrue(tresOcupadas.stream().allMatch(Ventanilla::estaOcupada));
        assertEquals(List.of(t4, t5), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-06: Intentar cancelar turno En atención es rechazado y conserva ventanilla ocupada
        ResultadoOperacion<Turno> cv06 = servicio.cancelarTurno(t2.id());
        assertTrue(cv06.esRechazado());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V02).obtenerValor().orElseThrow().estaOcupada());

        // CV-05: Cancelar T4 en espera lo excluye de la fila FIFO
        Turno canceladoT4 = servicio.cancelarTurno(t4.id()).obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.CANCELADO, canceladoT4.estado());
        assertEquals(List.of(t5), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-04: Finalizar turno en V02 la libera y asigna automáticamente el siguiente pendiente (T5) a V02
        Turno finalizadoV02 = servicio.finalizarAtencion(IdVentanilla.V02).obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.ATENDIDO, finalizadoV02.estado());
        assertEquals(t5.id(), servicio.consultarVentanilla(IdVentanilla.V02)
                .obtenerValor().orElseThrow().turnoActual().id());
        assertTrue(servicio.consultarFilaEspera().obtenerValor().orElseThrow().isEmpty());

        // Liberar V03 y V01 -> quedan libres V01 y V03; al registrar T6 debe asignarse a V01 por prioridad
        servicio.finalizarAtencion(IdVentanilla.V03);
        servicio.finalizarAtencion(IdVentanilla.V01);
        Turno t6 = servicio.registrarTurno().obtenerValor().orElseThrow();
        assertEquals(IdVentanilla.V01, t6.ventanillaAsignada());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V03).obtenerValor().orElseThrow().estaLibre());
    }

    @Test
    @DisplayName("CV-07, CV-08, CV-10, SCRUM-50: Persistencia, recuperación tras reinicio e historial completo")
    void verificaPersistenciaReinicioEHistorialCv07Cv08Cv10() {
        RepositorioTurnosCsv repoInicial = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio1 = TurnoService.iniciar(repoInicial, RELOJ_FIJO).obtenerValor().orElseThrow();

        Turno t1 = servicio1.registrarTurno().obtenerValor().orElseThrow(); // V01
        Turno t2 = servicio1.registrarTurno().obtenerValor().orElseThrow(); // V02
        Turno t3 = servicio1.registrarTurno().obtenerValor().orElseThrow(); // V03
        Turno t4 = servicio1.registrarTurno().obtenerValor().orElseThrow(); // En espera
        Turno t5 = servicio1.registrarTurno().obtenerValor().orElseThrow(); // En espera

        servicio1.finalizarAtencion(IdVentanilla.V01); // T1 Atendido, T4 pasa automáticamente a V01
        servicio1.cancelarTurno(t5.id());              // T5 Cancelado

        // Simular cierre normal y reinicio con nueva instancia de repositorio y servicio
        RepositorioTurnosCsv repoReinicio = new RepositorioTurnosCsv(tempDir);
        TurnoService servicio2 = TurnoService.iniciar(repoReinicio, RELOJ_FIJO).obtenerValor().orElseThrow();

        EstadoSistema recuperado = servicio2.consultarEstadoSistema().obtenerValor().orElseThrow();
        assertEquals(5L, recuperado.ultimaSecuencia());
        assertTrue(recuperado.filaEspera().isEmpty());
        assertEquals(t4.id(), recuperado.ventanillas().get(0).turnoActual().id());
        assertEquals(t2.id(), recuperado.ventanillas().get(1).turnoActual().id());
        assertEquals(t3.id(), recuperado.ventanillas().get(2).turnoActual().id());

        // CV-08: Nuevo registro tras reinicio no reutiliza ningún ID ni secuencia y espera al estar ocupadas
        Turno t6 = servicio2.registrarTurno().obtenerValor().orElseThrow();
        assertEquals("T-006", t6.id());
        assertEquals(6L, t6.secuencia());
        assertEquals(EstadoTurno.EN_ESPERA, t6.estado());
        assertEquals(List.of(t6), servicio2.consultarFilaEspera().obtenerValor().orElseThrow());

        // CV-10 y RF-10: Atendido y Cancelado consultables en historial, y todos los estados visibles
        List<Turno> terminales = servicio2.consultarHistorialTerminales().obtenerValor().orElseThrow();
        assertEquals(List.of(t1.id(), t5.id()), terminales.stream().map(Turno::id).toList());
        assertEquals(EstadoTurno.ATENDIDO, terminales.get(0).estado());
        assertEquals(EstadoTurno.CANCELADO, terminales.get(1).estado());

        List<Turno> historialCompleto = servicio2.consultarHistorial().obtenerValor().orElseThrow();
        assertEquals(6, historialCompleto.size());
    }

    @Test
    @DisplayName("CV-09 y RD-02: Interrupción de guardado en servicio revierte disco y memoria sin éxito falso")
    void verificaInterrupcionControladaCv09() throws IOException {
        RepositorioTurnosCsv repoSano = new RepositorioTurnosCsv(tempDir);
        TurnoService servicioSano = TurnoService.iniciar(repoSano, RELOJ_FIJO).obtenerValor().orElseThrow();
        Turno t1 = servicioSano.registrarTurno().obtenerValor().orElseThrow(); // V01
        servicioSano.registrarTurno(); // V02
        servicioSano.registrarTurno(); // V03
        Turno t4 = servicioSano.registrarTurno().obtenerValor().orElseThrow(); // En espera

        String turnosAntes = Files.readString(repoSano.archivoTurnos(), StandardCharsets.UTF_8);
        String secuenciaPrevia = Files.readString(repoSano.archivoSecuencia(), StandardCharsets.UTF_8);

        RepositorioTurnosCsv repoConFallo = new RepositorioTurnosCsv(tempDir, etapa -> {
            if (etapa == EtapaGuardado.DESPUES_DE_APLICAR_TURNOS) {
                throw new UncheckedIOException(new IOException("Interrupción simulada en CV-09"));
            }
        });
        TurnoService servicioConFallo = TurnoService.iniciar(repoConFallo, RELOJ_FIJO)
                .obtenerValor().orElseThrow();

        ResultadoOperacion<Turno> resultado = servicioConFallo.finalizarAtencion(IdVentanilla.V01);
        assertTrue(resultado.esFalloPersistencia());
        assertFalse(resultado.esConfirmado());

        // Estado en memoria y en disco deben conservarse intactos sin cambios parciales
        assertEquals(t1.id(), servicioConFallo.consultarVentanilla(IdVentanilla.V01)
                .obtenerValor().orElseThrow().turnoActual().id());
        assertEquals(List.of(t4), servicioConFallo.consultarFilaEspera().obtenerValor().orElseThrow());
        assertEquals(turnosAntes, Files.readString(repoSano.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals(secuenciaPrevia, Files.readString(repoSano.archivoSecuencia(), StandardCharsets.UTF_8));

        // Reinicio recupera exactamente el estado consistente previo
        TurnoService trasReinicio = TurnoService.iniciar(new RepositorioTurnosCsv(tempDir), RELOJ_FIJO)
                .obtenerValor().orElseThrow();
        assertEquals(t1.id(), trasReinicio.consultarVentanilla(IdVentanilla.V01)
                .obtenerValor().orElseThrow().turnoActual().id());
        assertEquals(List.of(t4), trasReinicio.consultarFilaEspera().obtenerValor().orElseThrow());
    }

    @Test
    @DisplayName("RD-03: Arranque con CSV dañado, vacío o incompleto informa PersistenceFailed sin sobrescribir archivos existentes")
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

        // Almacenamiento incompleto: solo existe turnos.csv -> informa error sin crear secuencia.csv ni sobrescribir
        Files.delete(repo.archivoSecuencia());
        ResultadoOperacion<TurnoService> inicioIncompleto = TurnoService.iniciar(repo, RELOJ_FIJO);
        assertTrue(inicioIncompleto.esFalloPersistencia());
        assertTrue(inicioIncompleto.mensaje().contains("No se sobrescribieron"));
        assertEquals(contenidoCorrupto, Files.readString(repo.archivoTurnos(), StandardCharsets.UTF_8));
        assertFalse(Files.exists(repo.archivoSecuencia()));

        // Ambos archivos existen pero vacíos (0 bytes) -> informa error sin sobrescribir con valores iniciales
        Files.writeString(repo.archivoTurnos(), "", StandardCharsets.UTF_8);
        Files.writeString(repo.archivoSecuencia(), "", StandardCharsets.UTF_8);
        ResultadoOperacion<TurnoService> inicioVacios = TurnoService.iniciar(repo, RELOJ_FIJO);
        assertTrue(inicioVacios.esFalloPersistencia());
        assertTrue(inicioVacios.mensaje().contains("No se sobrescribieron"));
        assertEquals("", Files.readString(repo.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals("", Files.readString(repo.archivoSecuencia(), StandardCharsets.UTF_8));
    }
}
