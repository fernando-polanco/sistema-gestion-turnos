package mx.uady.aplicacion;

import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import mx.uady.dominio.Ventanilla;
import mx.uady.persistencia.EstadoPersistido;
import mx.uady.persistencia.ExcepcionPersistencia;
import mx.uady.persistencia.TurnoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas unitarias de TurnoService, asignación automática y resultados tipados")
class TurnoServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @Test
    @DisplayName("SCRUM-56: Validaciones de inicialización, resultados tipados y carga fallida")
    void inicializacionYResultadosTipados() {
        assertThrows(IllegalArgumentException.class, () -> new TurnoService(null));
        assertThrows(IllegalArgumentException.class, () -> new TurnoService(new RepositorioMemoria(), null));

        ResultadoOperacion<TurnoService> sinRepo = TurnoService.iniciar(null, RELOJ_FIJO);
        assertTrue(sinRepo.esRechazado());
        assertInstanceOf(Rejected.class, sinRepo);
        assertTrue(sinRepo.obtenerValor().isEmpty());

        ResultadoOperacion<TurnoService> sinReloj = TurnoService.iniciar(new RepositorioMemoria(), null);
        assertTrue(sinReloj.esRechazado());

        RepositorioMemoria repoCorrupto = new RepositorioMemoria();
        repoCorrupto.fallarAlCargar = true;
        ResultadoOperacion<TurnoService> cargaFallida = TurnoService.iniciar(repoCorrupto);
        assertTrue(cargaFallida.esFalloPersistencia());
        assertInstanceOf(PersistenceFailed.class, cargaFallida);
        assertTrue(cargaFallida.mensaje().contains("No se sobrescribieron"));
        assertThrows(ExcepcionPersistencia.class, () -> new TurnoService(repoCorrupto, RELOJ_FIJO));

        RepositorioMemoria repoSano = new RepositorioMemoria();
        ResultadoOperacion<TurnoService> inicioOk = TurnoService.iniciar(repoSano);
        assertTrue(inicioOk.esConfirmado());
        assertInstanceOf(Confirmed.class, inicioOk);
        assertTrue(inicioOk.obtenerValor().isPresent());
    }

    @Test
    @DisplayName("RF-01 a RF-10: Flujo completo con asignación automática FIFO y prioridad V01 > V02 > V03")
    void flujoCompletoCasosDeUso() {
        RepositorioMemoria repo = new RepositorioMemoria();
        TurnoService servicio = new TurnoService(repo, RELOJ_FIJO);

        // RF-01: ventanillas libres inicialmente
        ResultadoOperacion<List<Ventanilla>> vInicial = servicio.consultarVentanillas();
        assertTrue(vInicial.esConfirmado());
        assertEquals(3, vInicial.obtenerValor().orElseThrow().size());
        assertTrue(vInicial.obtenerValor().orElseThrow().stream().allMatch(Ventanilla::estaLibre));

        // RF-02: registrar 5 turnos; los 3 primeros se asignan automáticamente a V01, V02 y V03
        ResultadoOperacion<Turno> r1 = servicio.registrarTurno();
        assertTrue(r1.esConfirmado());
        assertTrue(r1.mensaje().contains("V01"));
        Turno t1 = r1.obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.EN_ATENCION, t1.estado());
        assertEquals(IdVentanilla.V01, t1.ventanillaAsignada());

        Turno t2 = servicio.registrarTurno().obtenerValor().orElseThrow();
        assertEquals(IdVentanilla.V02, t2.ventanillaAsignada());

        Turno t3 = servicio.registrarTurno().obtenerValor().orElseThrow();
        assertEquals(IdVentanilla.V03, t3.ventanillaAsignada());

        ResultadoOperacion<Turno> r4 = servicio.registrarTurno();
        assertTrue(r4.esConfirmado());
        assertTrue(r4.mensaje().contains("fila de espera"));
        Turno t4 = r4.obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.EN_ESPERA, t4.estado());

        Turno t5 = servicio.registrarTurno().obtenerValor().orElseThrow();
        assertEquals(EstadoTurno.EN_ESPERA, t5.estado());

        // RF-03: fila en espera en orden FIFO (solo T-004 y T-005)
        assertEquals(List.of(t4, t5), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // RF-08: cancelar T-004 en espera
        ResultadoOperacion<Turno> cancelT4 = servicio.cancelarTurno(t4.id());
        assertTrue(cancelT4.esConfirmado());
        assertEquals(EstadoTurno.CANCELADO, cancelT4.obtenerValor().orElseThrow().estado());
        assertTrue(cancelT4.mensaje().contains(t4.id()));

        // RF-06: finalizar atención en V02 -> asigna automáticamente T-005 a V02
        ResultadoOperacion<Turno> finV02 = servicio.finalizarAtencion("V02");
        assertTrue(finV02.esConfirmado());
        assertEquals(EstadoTurno.ATENDIDO, finV02.obtenerValor().orElseThrow().estado());
        assertTrue(finV02.mensaje().contains(t5.id()));
        assertTrue(finV02.mensaje().contains("V02"));
        assertEquals(t5.id(), servicio.consultarVentanilla("V02").obtenerValor().orElseThrow().turnoActual().id());
        assertTrue(servicio.consultarFilaEspera().obtenerValor().orElseThrow().isEmpty());

        // Al finalizar V01 sin fila pendiente, V01 queda libre
        ResultadoOperacion<Turno> finV01 = servicio.finalizarAtencion(IdVentanilla.V01);
        assertTrue(finV01.esConfirmado());
        assertTrue(finV01.mensaje().contains("quedó libre"));
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V01).obtenerValor().orElseThrow().estaLibre());

        // RF-10 & SCRUM-31: historial completo y terminales
        List<Turno> historialCompleto = servicio.consultarHistorial().obtenerValor().orElseThrow();
        assertEquals(5, historialCompleto.size());
        assertEquals(EstadoTurno.ATENDIDO, historialCompleto.get(0).estado());
        assertEquals(EstadoTurno.ATENDIDO, historialCompleto.get(1).estado());
        assertEquals(EstadoTurno.EN_ATENCION, historialCompleto.get(2).estado());
        assertEquals(EstadoTurno.CANCELADO, historialCompleto.get(3).estado());
        assertEquals(EstadoTurno.EN_ATENCION, historialCompleto.get(4).estado());

        List<Turno> terminales = servicio.consultarHistorialTerminales().obtenerValor().orElseThrow();
        assertEquals(3, terminales.size());
        assertEquals(List.of(t1.id(), t2.id(), t4.id()), terminales.stream().map(Turno::id).toList());

        ResultadoOperacion<EstadoSistema> estado = servicio.consultarEstadoSistema();
        assertTrue(estado.esConfirmado());
        assertEquals(5L, estado.obtenerValor().orElseThrow().ultimaSecuencia());
        assertTrue(estado.obtenerValor().orElseThrow().filaEspera().isEmpty());
    }

    @Test
    @DisplayName("RF-07, RF-09, RNF-U02, RNF-S04: Rechazos controlados y entradas inválidas")
    void rechazosYValidacionDeEntradas() {
        RepositorioMemoria repo = new RepositorioMemoria();
        TurnoService servicio = new TurnoService(repo, RELOJ_FIJO);

        // Finalizar en ventanilla libre
        ResultadoOperacion<Turno> finalizarLibre = servicio.finalizarAtencion(IdVentanilla.V03);
        assertTrue(finalizarLibre.esRechazado());
        assertTrue(finalizarLibre.mensaje().contains("V03"));

        // Códigos de ventanilla inválidos (RNF-S04)
        assertTrue(servicio.finalizarAtencion("X").esRechazado());
        assertTrue(servicio.finalizarAtencion("").esRechazado());
        assertTrue(servicio.finalizarAtencion((String) null).esRechazado());
        assertTrue(servicio.consultarVentanilla("V04").esRechazado());
        assertTrue(servicio.consultarVentanilla((IdVentanilla) null).esRechazado());

        // Registrar T-001 (autoasignado a V01)
        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        assertEquals(IdVentanilla.V01, t1.ventanillaAsignada());

        // Cancelaciones inválidas
        assertTrue(servicio.cancelarTurno(null).esRechazado());
        assertTrue(servicio.cancelarTurno("  ").esRechazado());
        assertTrue(servicio.cancelarTurno("T-999").esRechazado());
        assertTrue(servicio.cancelarTurno("T-001\n").esRechazado());

        ResultadoOperacion<Turno> cancelarEnAtencion = servicio.cancelarTurno(t1.id());
        assertTrue(cancelarEnAtencion.esRechazado());
        assertTrue(cancelarEnAtencion.mensaje().contains(t1.id()));

        // Consultar turno inválido o inexistente
        assertTrue(servicio.consultarTurno("").esRechazado());
        assertTrue(servicio.consultarTurno("T-999").esRechazado());
        assertTrue(servicio.consultarTurno(t1.id()).esConfirmado());
    }

    @Test
    @DisplayName("RF-12, RD-02, RD-03: Fallo de persistencia devuelve PersistenceFailed y revierte memoria")
    void falloDePersistenciaRevierteEstadoEnMemoria() {
        RepositorioMemoria repo = new RepositorioMemoria();
        TurnoService servicio = new TurnoService(repo, RELOJ_FIJO);

        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow(); // V01
        servicio.registrarTurno(); // V02
        servicio.registrarTurno(); // V03
        Turno t4 = servicio.registrarTurno().obtenerValor().orElseThrow(); // En espera

        EstadoSistema antesDelFallo = servicio.consultarEstadoSistema().obtenerValor().orElseThrow();
        repo.fallarAlGuardar = true;

        // Fallo al registrar (con fila)
        ResultadoOperacion<Turno> regFallido = servicio.registrarTurno();
        assertTrue(regFallido.esFalloPersistencia());
        assertFalse(regFallido.esConfirmado());
        assertEquals(antesDelFallo, servicio.consultarEstadoSistema().obtenerValor().orElseThrow());

        // Fallo al finalizar V01 (revierte tanto finalización de T-001 como autoasignación de T-004)
        ResultadoOperacion<Turno> finFallido = servicio.finalizarAtencion(IdVentanilla.V01);
        assertTrue(finFallido.esFalloPersistencia());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V01).obtenerValor().orElseThrow().estaOcupada());
        assertEquals(t1.id(), servicio.consultarVentanilla(IdVentanilla.V01)
                .obtenerValor().orElseThrow().turnoActual().id());
        assertEquals(List.of(t4), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // Fallo al cancelar T-004
        ResultadoOperacion<Turno> cancelFallida = servicio.cancelarTurno(t4.id());
        assertTrue(cancelFallida.esFalloPersistencia());
        assertEquals(EstadoTurno.EN_ESPERA, servicio.consultarTurno(t4.id())
                .obtenerValor().orElseThrow().estado());

        // Fallo al recargar conserva estado en memoria intacto
        repo.fallarAlCargar = true;
        ResultadoOperacion<EstadoSistema> recargaFallida = servicio.recargarDesdePersistencia();
        assertTrue(recargaFallida.esFalloPersistencia());
        assertEquals(antesDelFallo, servicio.consultarEstadoSistema().obtenerValor().orElseThrow());
    }

    private static final class RepositorioMemoria implements TurnoRepository {

        private EstadoPersistido estado = EstadoPersistido.vacio();
        private boolean fallarAlCargar;
        private boolean fallarAlGuardar;

        @Override
        public EstadoPersistido cargar() {
            if (fallarAlCargar) {
                throw new ExcepcionPersistencia("Fallo simulado de lectura.");
            }
            return estado;
        }

        @Override
        public void guardar(EstadoPersistido nuevoEstado) {
            if (fallarAlGuardar) {
                throw new ExcepcionPersistencia("Fallo simulado de escritura.");
            }
            this.estado = nuevoEstado;
        }
    }
}
