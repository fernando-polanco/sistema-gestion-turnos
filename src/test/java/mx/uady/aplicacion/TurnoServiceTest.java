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

@DisplayName("Pruebas unitarias de TurnoService y resultados tipados")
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
    @DisplayName("RF-01 a RF-10: Flujo completo de casos de uso a través de TurnoService")
    void flujoCompletoCasosDeUso() {
        RepositorioMemoria repo = new RepositorioMemoria();
        TurnoService servicio = new TurnoService(repo, RELOJ_FIJO);

        // RF-01: ventanillas libres inicialmente
        ResultadoOperacion<List<Ventanilla>> vInicial = servicio.consultarVentanillas();
        assertTrue(vInicial.esConfirmado());
        assertEquals(3, vInicial.obtenerValor().orElseThrow().size());
        assertTrue(vInicial.obtenerValor().orElseThrow().stream().allMatch(Ventanilla::estaLibre));

        // RF-02: registrar 4 turnos
        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t2 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t3 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t4 = servicio.registrarTurno().obtenerValor().orElseThrow();

        // RF-03: fila en espera en orden FIFO
        assertEquals(List.of(t1, t2, t3, t4), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // RF-04: asignar a V02 (texto) y V01 (enum)
        ResultadoOperacion<Turno> asigV02 = servicio.asignarSiguienteTurno("v02");
        assertTrue(asigV02.esConfirmado());
        assertEquals(t1.id(), asigV02.obtenerValor().orElseThrow().id());
        assertTrue(asigV02.mensaje().contains("V02"));

        ResultadoOperacion<Turno> asigV01 = servicio.asignarSiguienteTurno(IdVentanilla.V01);
        assertTrue(asigV01.esConfirmado());
        assertEquals(t2.id(), asigV01.obtenerValor().orElseThrow().id());

        // RF-08: cancelar T-003 en espera
        ResultadoOperacion<Turno> cancelT3 = servicio.cancelarTurno(t3.id());
        assertTrue(cancelT3.esConfirmado());
        assertEquals(EstadoTurno.CANCELADO, cancelT3.obtenerValor().orElseThrow().estado());
        assertTrue(cancelT3.mensaje().contains(t3.id()));

        // RF-06: finalizar atención en V02
        ResultadoOperacion<Turno> finV02 = servicio.finalizarAtencion("V02");
        assertTrue(finV02.esConfirmado());
        assertEquals(EstadoTurno.ATENDIDO, finV02.obtenerValor().orElseThrow().estado());
        assertTrue(servicio.consultarVentanilla("V02").obtenerValor().orElseThrow().estaLibre());

        // RF-10 & SCRUM-31: historial completo (4 estados) y terminales (Atendido + Cancelado)
        List<Turno> historialCompleto = servicio.consultarHistorial().obtenerValor().orElseThrow();
        assertEquals(4, historialCompleto.size());
        assertEquals(EstadoTurno.ATENDIDO, historialCompleto.get(0).estado());
        assertEquals(EstadoTurno.EN_ATENCION, historialCompleto.get(1).estado());
        assertEquals(EstadoTurno.CANCELADO, historialCompleto.get(2).estado());
        assertEquals(EstadoTurno.EN_ESPERA, historialCompleto.get(3).estado());

        List<Turno> terminales = servicio.consultarHistorialTerminales().obtenerValor().orElseThrow();
        assertEquals(2, terminales.size());
        assertEquals(List.of(t1.id(), t3.id()), terminales.stream().map(Turno::id).toList());

        ResultadoOperacion<EstadoSistema> estado = servicio.consultarEstadoSistema();
        assertTrue(estado.esConfirmado());
        assertEquals(4L, estado.obtenerValor().orElseThrow().ultimaSecuencia());
        assertEquals(List.of(t4), estado.obtenerValor().orElseThrow().filaEspera());
    }

    @Test
    @DisplayName("RF-05, RF-07, RF-09, RNF-U02, RNF-S04: Rechazos controlados y entradas inválidas")
    void rechazosYValidacionDeEntradas() {
        RepositorioMemoria repo = new RepositorioMemoria();
        TurnoService servicio = new TurnoService(repo, RELOJ_FIJO);

        // Fila vacía
        ResultadoOperacion<Turno> asignarVacio = servicio.asignarSiguienteTurno(IdVentanilla.V01);
        assertTrue(asignarVacio.esRechazado());
        assertTrue(asignarVacio.mensaje().contains("No hay turnos en espera"));

        // Finalizar en ventanilla libre
        ResultadoOperacion<Turno> finalizarLibre = servicio.finalizarAtencion(IdVentanilla.V03);
        assertTrue(finalizarLibre.esRechazado());
        assertTrue(finalizarLibre.mensaje().contains("V03"));

        // Códigos de ventanilla inválidos (RNF-S04)
        assertTrue(servicio.asignarSiguienteTurno("V99").esRechazado());
        assertTrue(servicio.asignarSiguienteTurno("").esRechazado());
        assertTrue(servicio.asignarSiguienteTurno((String) null).esRechazado());
        assertTrue(servicio.finalizarAtencion("X").esRechazado());
        assertTrue(servicio.consultarVentanilla("V04").esRechazado());
        assertTrue(servicio.consultarVentanilla((IdVentanilla) null).esRechazado());

        // Registrar y asignar T-001 en V01
        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        servicio.asignarSiguienteTurno(IdVentanilla.V01);

        // Ventanilla ocupada
        ResultadoOperacion<Turno> ventanillaOcupada = servicio.asignarSiguienteTurno(IdVentanilla.V01);
        assertTrue(ventanillaOcupada.esRechazado());
        assertTrue(ventanillaOcupada.mensaje().contains("V01"));
        assertTrue(ventanillaOcupada.mensaje().contains(t1.id()));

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

        Turno t1 = servicio.registrarTurno().obtenerValor().orElseThrow();
        Turno t2 = servicio.registrarTurno().obtenerValor().orElseThrow();
        servicio.asignarSiguienteTurno(IdVentanilla.V01);

        EstadoSistema antesDelFallo = servicio.consultarEstadoSistema().obtenerValor().orElseThrow();
        repo.fallarAlGuardar = true;

        // Fallo al registrar
        ResultadoOperacion<Turno> regFallido = servicio.registrarTurno();
        assertTrue(regFallido.esFalloPersistencia());
        assertFalse(regFallido.esConfirmado());
        assertEquals(antesDelFallo, servicio.consultarEstadoSistema().obtenerValor().orElseThrow());

        // Fallo al asignar V02
        ResultadoOperacion<Turno> asigFallida = servicio.asignarSiguienteTurno(IdVentanilla.V02);
        assertTrue(asigFallida.esFalloPersistencia());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V02).obtenerValor().orElseThrow().estaLibre());
        assertEquals(List.of(t2), servicio.consultarFilaEspera().obtenerValor().orElseThrow());

        // Fallo al finalizar V01
        ResultadoOperacion<Turno> finFallido = servicio.finalizarAtencion(IdVentanilla.V01);
        assertTrue(finFallido.esFalloPersistencia());
        assertTrue(servicio.consultarVentanilla(IdVentanilla.V01).obtenerValor().orElseThrow().estaOcupada());
        assertEquals(t1.id(), servicio.consultarVentanilla(IdVentanilla.V01)
                .obtenerValor().orElseThrow().turnoActual().id());

        // Fallo al cancelar T-002
        ResultadoOperacion<Turno> cancelFallida = servicio.cancelarTurno(t2.id());
        assertTrue(cancelFallida.esFalloPersistencia());
        assertEquals(EstadoTurno.EN_ESPERA, servicio.consultarTurno(t2.id())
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
