package mx.uady.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas del motor FIFO, ventanillas, cancelación e historial en GestorTurnos")
class GestorTurnosTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @Test
    @DisplayName("Registrar turnos genera IDs únicos, secuencias monotónicas y estado En espera")
    void registrarTurnosGeneraIdentificadoresYSecuenciasCrecientes() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();

        assertEquals("T-001", t1.id());
        assertEquals(1L, t1.secuencia());
        assertEquals(EstadoTurno.EN_ESPERA, t1.estado());
        assertEquals(LocalDateTime.now(RELOJ_FIJO), t1.fechaHoraRegistro());

        assertEquals("T-002", t2.id());
        assertEquals(2L, t2.secuencia());
        assertEquals("T-003", t3.id());
        assertEquals(3L, t3.secuencia());
        assertEquals(3L, gestor.ultimaSecuencia());

        List<Turno> fila = gestor.consultarFilaEspera();
        assertEquals(List.of(t1, t2, t3), fila);
    }

    @Test
    @DisplayName("SCRUM-46: El orden FIFO depende de la secuencia, maneja cola vacía y excluye cancelados")
    void ordenFifoDependeDeSecuenciaYExcluyeCanceladosYColaVacia() {
        GestorTurnos vacio = new GestorTurnos(RELOJ_FIJO);
        assertTrue(vacio.consultarFilaEspera().isEmpty());
        assertTrue(vacio.obtenerSiguienteEnEspera().isEmpty());

        LocalDateTime mismaHora = LocalDateTime.of(2026, 11, 29, 10, 0);
        Turno t10 = Turno.registrar("T-010", 1L, mismaHora);
        Turno t2 = Turno.registrar("T-002", 2L, mismaHora);
        Turno t1 = Turno.registrar("T-001", 3L, mismaHora);
        Turno cancelado = Turno.registrar("T-000", 4L, mismaHora).cancelar();

        GestorTurnos gestor = GestorTurnos.reconstruir(List.of(t1, t2, t10, cancelado), 4L, RELOJ_FIJO);

        List<Turno> fila = gestor.consultarFilaEspera();
        assertEquals(List.of(t10, t2, t1), fila);
        assertEquals(t10, gestor.obtenerSiguienteEnEspera().orElseThrow());

        gestor.cancelarTurno("T-002");
        assertEquals(List.of(t10, t1), gestor.consultarFilaEspera());
        assertEquals(t10.id(), gestor.asignarSiguienteTurno(IdVentanilla.V01).id());
        assertEquals(t1.id(), gestor.asignarSiguienteTurno(IdVentanilla.V02).id());
        assertTrue(gestor.consultarFilaEspera().isEmpty());
        assertTrue(gestor.obtenerSiguienteEnEspera().isEmpty());
    }

    @Test
    @DisplayName("CV-01 y SCRUM-48: Consultar ventanillas libres y asignar en orden FIFO desde V02 y V01")
    void asignarSiguienteTurnoRespetaFifoYVentanillas() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        List<Ventanilla> iniciales = gestor.consultarVentanillas();
        assertEquals(3, iniciales.size());
        assertTrue(iniciales.stream().allMatch(Ventanilla::estaLibre));

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();

        Turno asignadoV02 = gestor.asignarSiguienteTurno(IdVentanilla.V02);
        Turno asignadoV01 = gestor.asignarSiguienteTurno(IdVentanilla.V01);

        assertEquals(t1.id(), asignadoV02.id());
        assertEquals(EstadoTurno.EN_ATENCION, asignadoV02.estado());
        assertEquals(IdVentanilla.V02, asignadoV02.ventanillaAsignada());

        assertEquals(t2.id(), asignadoV01.id());
        assertEquals(EstadoTurno.EN_ATENCION, asignadoV01.estado());
        assertEquals(IdVentanilla.V01, asignadoV01.ventanillaAsignada());

        assertTrue(gestor.consultarVentanilla(IdVentanilla.V01).estaOcupada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V03).estaLibre());

        assertEquals(List.of(t3), gestor.consultarFilaEspera());
    }

    @Test
    @DisplayName("CV-02, CV-03 y SCRUM-48: Rechazar asignaciones con fila vacía, ventanilla ocupada o entrada nula")
    void rechazarAsignacionesInvalidasSinAlterarEstado() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        ExcepcionDominio errorColaVacia = assertThrows(ExcepcionDominio.class,
                () -> gestor.asignarSiguienteTurno(IdVentanilla.V01));
        assertTrue(errorColaVacia.getMessage().contains("No hay turnos en espera"));
        assertTrue(gestor.consultarVentanillas().stream().allMatch(Ventanilla::estaLibre));

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();
        Turno t4 = gestor.registrarTurno();

        gestor.asignarSiguienteTurno(IdVentanilla.V01);
        gestor.asignarSiguienteTurno(IdVentanilla.V02);
        gestor.asignarSiguienteTurno(IdVentanilla.V03);

        ExcepcionDominio errorOcupada = assertThrows(ExcepcionDominio.class,
                () -> gestor.asignarSiguienteTurno(IdVentanilla.V02));
        assertTrue(errorOcupada.getMessage().contains("V02"));
        assertTrue(errorOcupada.getMessage().contains(t2.id()));

        assertThrows(ExcepcionDominio.class, () -> gestor.asignarSiguienteTurno(null));

        assertEquals(t1.id(), gestor.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
        assertEquals(t2.id(), gestor.consultarVentanilla(IdVentanilla.V02).turnoActual().id());
        assertEquals(t3.id(), gestor.consultarVentanilla(IdVentanilla.V03).turnoActual().id());
        assertEquals(List.of(t4), gestor.consultarFilaEspera());
    }

    @Test
    @DisplayName("CV-04 y SCRUM-48: Finalizar atención libera la ventanilla y permite asignar el siguiente turno")
    void finalizarAtencionLiberaVentanillaYPermiteNuevaAsignacion() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();

        gestor.asignarSiguienteTurno(IdVentanilla.V02);
        Turno finalizado = gestor.finalizarAtencion(IdVentanilla.V02);

        assertEquals(t1.id(), finalizado.id());
        assertEquals(EstadoTurno.ATENDIDO, finalizado.estado());
        assertEquals(IdVentanilla.V02, finalizado.ventanillaAsignada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaLibre());

        Turno siguienteAsignado = gestor.asignarSiguienteTurno(IdVentanilla.V02);
        assertEquals(t2.id(), siguienteAsignado.id());
        assertEquals(EstadoTurno.EN_ATENCION, siguienteAsignado.estado());
        assertTrue(gestor.consultarFilaEspera().isEmpty());
    }

    @Test
    @DisplayName("Rechazar finalización en ventanilla libre o nula sin modificar el resto del sistema")
    void rechazarFinalizacionInvalidaSinAlterarEstado() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();
        gestor.asignarSiguienteTurno(IdVentanilla.V01);

        ExcepcionDominio errorLibre = assertThrows(ExcepcionDominio.class,
                () -> gestor.finalizarAtencion(IdVentanilla.V02));
        assertTrue(errorLibre.getMessage().contains("V02"));
        assertThrows(ExcepcionDominio.class, () -> gestor.finalizarAtencion(null));

        assertTrue(gestor.consultarVentanilla(IdVentanilla.V01).estaOcupada());
        assertEquals(t1.id(), gestor.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
        assertFalse(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
    }

    @Test
    @DisplayName("CV-05, SCRUM-28 y SCRUM-49: Cancelar un turno En espera lo excluye de la fila y lo conserva en historial")
    void cancelarTurnoEnEsperaLoExcluyeDeFilaYLoConservaEnHistorial() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();

        Turno cancelado = gestor.cancelarTurno(" " + t2.id() + " ");

        assertEquals(t2.id(), cancelado.id());
        assertEquals(EstadoTurno.CANCELADO, cancelado.estado());
        assertNull(cancelado.ventanillaAsignada());
        assertEquals(t2.fechaHoraRegistro(), cancelado.fechaHoraRegistro());

        assertEquals(List.of(t1, t3), gestor.consultarFilaEspera());

        Turno asignado1 = gestor.asignarSiguienteTurno(IdVentanilla.V01);
        Turno asignado2 = gestor.asignarSiguienteTurno(IdVentanilla.V02);
        assertEquals(t1.id(), asignado1.id());
        assertEquals(t3.id(), asignado2.id());
        assertTrue(gestor.consultarFilaEspera().isEmpty());

        assertEquals(cancelado, gestor.consultarTurno(t2.id()).orElseThrow());
        assertEquals(List.of(cancelado), gestor.consultarHistorialTerminales());
        assertEquals(3, gestor.consultarTurnos().size());
    }

    @Test
    @DisplayName("CV-06, RF-09, SCRUM-29 y SCRUM-49: Rechazar cancelaciones inválidas sin alterar estado ni cola")
    void rechazarCancelacionesInvalidasSinAlterarEstado() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1Atendido = gestor.registrarTurno();
        Turno t2EnAtencion = gestor.registrarTurno();
        Turno t3Cancelado = gestor.registrarTurno();
        Turno t4EnEspera = gestor.registrarTurno();

        gestor.asignarSiguienteTurno(IdVentanilla.V01);
        gestor.finalizarAtencion(IdVentanilla.V01);
        gestor.asignarSiguienteTurno(IdVentanilla.V02);
        gestor.cancelarTurno(t3Cancelado.id());

        List<Turno> filaAntes = gestor.consultarFilaEspera();
        List<Turno> todosAntes = gestor.consultarTurnos();

        assertThrows(ExcepcionDominio.class, () -> gestor.cancelarTurno(null));
        assertThrows(ExcepcionDominio.class, () -> gestor.cancelarTurno("   "));
        assertThrows(ExcepcionDominio.class, () -> gestor.cancelarTurno("T-001\n"));
        assertThrows(ExcepcionDominio.class, () -> gestor.cancelarTurno("T-999"));

        ExcepcionDominio errorEnAtencion = assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(t2EnAtencion.id()));
        assertTrue(errorEnAtencion.getMessage().contains(t2EnAtencion.id()));

        ExcepcionDominio errorAtendido = assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(t1Atendido.id()));
        assertTrue(errorAtendido.getMessage().contains(t1Atendido.id()));

        ExcepcionDominio errorYaCancelado = assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(t3Cancelado.id()));
        assertTrue(errorYaCancelado.getMessage().contains(t3Cancelado.id()));

        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertEquals(t2EnAtencion.id(), gestor.consultarVentanilla(IdVentanilla.V02).turnoActual().id());
        assertEquals(List.of(t4EnEspera), gestor.consultarFilaEspera());
        assertEquals(filaAntes, gestor.consultarFilaEspera());
        assertEquals(todosAntes, gestor.consultarTurnos());
    }

    @Test
    @DisplayName("RF-10, SCRUM-31 y CV-10: Consultar historial completo y de estados terminales")
    void consultarHistorialCompletoYTerminales() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();
        Turno t4 = gestor.registrarTurno();

        gestor.asignarSiguienteTurno(IdVentanilla.V01);
        Turno atendido = gestor.finalizarAtencion(IdVentanilla.V01);
        Turno enAtencion = gestor.asignarSiguienteTurno(IdVentanilla.V02);
        Turno cancelado = gestor.cancelarTurno(t3.id());

        List<Turno> todos = gestor.consultarTurnos();
        assertEquals(4, todos.size());
        assertEquals(List.of(atendido, enAtencion, cancelado, t4), todos);

        List<Turno> terminales = gestor.consultarHistorialTerminales();
        assertEquals(List.of(atendido, cancelado), terminales);
        assertEquals(t1.fechaHoraRegistro(), atendido.fechaHoraRegistro());
        assertEquals(t3.fechaHoraRegistro(), cancelado.fechaHoraRegistro());
    }

    @Test
    @DisplayName("Reconstruir el dominio conserva secuencias e impide conflictos de asignación")
    void reconstruirValidaIntegridadYNoReutilizaSecuencias() {
        LocalDateTime fecha = LocalDateTime.now(RELOJ_FIJO);
        Turno atendido = Turno.registrar("T-001", 1L, fecha)
                .iniciarAtencion(IdVentanilla.V01)
                .finalizarAtencion();
        Turno enAtencion = Turno.registrar("T-002", 2L, fecha)
                .iniciarAtencion(IdVentanilla.V03);
        Turno enEspera = Turno.registrar("T-004", 4L, fecha);

        GestorTurnos reconstruido = GestorTurnos.reconstruir(
                List.of(atendido, enAtencion, enEspera), 4L, RELOJ_FIJO);

        assertTrue(reconstruido.consultarVentanilla(IdVentanilla.V01).estaLibre());
        assertTrue(reconstruido.consultarVentanilla(IdVentanilla.V03).estaOcupada());
        assertEquals(List.of(enEspera), reconstruido.consultarFilaEspera());

        Turno nuevo = reconstruido.registrarTurno();
        assertEquals("T-005", nuevo.id());
        assertEquals(5L, nuevo.secuencia());

        Turno conflictoA = Turno.registrar("T-010", 10L, fecha).iniciarAtencion(IdVentanilla.V01);
        Turno conflictoB = Turno.registrar("T-011", 11L, fecha).iniciarAtencion(IdVentanilla.V01);
        assertThrows(ExcepcionDominio.class,
                () -> GestorTurnos.reconstruir(List.of(conflictoA, conflictoB), 11L));

        Turno secuenciaFueraDeRango = Turno.registrar("T-012", 12L, fecha);
        assertThrows(ExcepcionDominio.class,
                () -> GestorTurnos.reconstruir(List.of(secuenciaFueraDeRango), 5L));

        Turno dup1 = Turno.registrar("T-001", 1L, fecha);
        Turno dup2 = Turno.registrar("T-001", 2L, fecha);
        assertThrows(ExcepcionDominio.class,
                () -> GestorTurnos.reconstruir(List.of(dup1, dup2), 2L));
    }

    @Test
    @DisplayName("Consultar turno valida entradas vacías, nulas o con caracteres de control")
    void consultarTurnoValidaEntrada() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();

        assertEquals(t1, gestor.consultarTurno("T-001").orElseThrow());
        assertEquals(t1, gestor.consultarTurno(" T-001 ").orElseThrow());
        assertTrue(gestor.consultarTurno("T-999").isEmpty());
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno(null));
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno("   "));
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno("T-001\r\n"));
    }
}
