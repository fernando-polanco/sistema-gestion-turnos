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

@DisplayName("Pruebas del motor FIFO, asignación automática por prioridad, cancelación e historial en GestorTurnos")
class GestorTurnosTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @Test
    @DisplayName("Registrar turnos asigna automáticamente por prioridad V01 > V02 > V03 y encola al saturarse")
    void registrarTurnosAsignaAutomaticamentePorPrioridadYEncolaSiOcupadas() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();
        Turno t4 = gestor.registrarTurno();
        Turno t5 = gestor.registrarTurno();

        assertEquals("T-001", t1.id());
        assertEquals(1L, t1.secuencia());
        assertEquals(EstadoTurno.EN_ATENCION, t1.estado());
        assertEquals(IdVentanilla.V01, t1.ventanillaAsignada());
        assertEquals(LocalDateTime.now(RELOJ_FIJO), t1.fechaHoraRegistro());

        assertEquals("T-002", t2.id());
        assertEquals(EstadoTurno.EN_ATENCION, t2.estado());
        assertEquals(IdVentanilla.V02, t2.ventanillaAsignada());

        assertEquals("T-003", t3.id());
        assertEquals(EstadoTurno.EN_ATENCION, t3.estado());
        assertEquals(IdVentanilla.V03, t3.ventanillaAsignada());

        assertEquals("T-004", t4.id());
        assertEquals(EstadoTurno.EN_ESPERA, t4.estado());
        assertNull(t4.ventanillaAsignada());

        assertEquals("T-005", t5.id());
        assertEquals(EstadoTurno.EN_ESPERA, t5.estado());
        assertNull(t5.ventanillaAsignada());
        assertEquals(5L, gestor.ultimaSecuencia());

        assertTrue(gestor.consultarVentanilla(IdVentanilla.V01).estaOcupada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V03).estaOcupada());
        assertEquals(List.of(t4, t5), gestor.consultarFilaEspera());
    }

    @Test
    @DisplayName("Prioridad V01 > V02 > V03 se respeta cuando hay varias ventanillas libres")
    void prioridadEntreVentanillasLibresRespetaOrdenV01V02V03() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        // Ocupar V01, V02 y V03
        gestor.registrarTurno(); // T-001 -> V01
        gestor.registrarTurno(); // T-002 -> V02
        gestor.registrarTurno(); // T-003 -> V03

        // Liberar V03 y luego V01 (con cola vacía) -> quedan libres V01 y V03; V02 sigue ocupada
        gestor.finalizarAtencion(IdVentanilla.V03);
        gestor.finalizarAtencion(IdVentanilla.V01);
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V01).estaLibre());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V03).estaLibre());

        // Nuevo turno debe elegir V01 antes que V03
        Turno t4 = gestor.registrarTurno();
        assertEquals(EstadoTurno.EN_ATENCION, t4.estado());
        assertEquals(IdVentanilla.V01, t4.ventanillaAsignada());

        // Ahora V01 y V02 están ocupadas; solo queda V03 libre
        Turno t5 = gestor.registrarTurno();
        assertEquals(IdVentanilla.V03, t5.ventanillaAsignada());

        // Liberar V02 y V03 -> quedan libres V02 y V03; nuevo turno debe elegir V02 antes que V03
        gestor.finalizarAtencion(IdVentanilla.V02);
        gestor.finalizarAtencion(IdVentanilla.V03);
        Turno t6 = gestor.registrarTurno();
        assertEquals(IdVentanilla.V02, t6.ventanillaAsignada());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V03).estaLibre());
    }

    @Test
    @DisplayName("SCRUM-46: El orden FIFO depende de la secuencia, maneja cola vacía y excluye cancelados")
    void ordenFifoDependeDeSecuenciaYExcluyeCanceladosYColaVacia() {
        GestorTurnos vacio = new GestorTurnos(RELOJ_FIJO);
        assertTrue(vacio.consultarFilaEspera().isEmpty());
        assertTrue(vacio.obtenerSiguienteEnEspera().isEmpty());

        LocalDateTime mismaHora = LocalDateTime.of(2026, 11, 29, 10, 0);
        Turno v1 = Turno.registrar("T-001", 1L, mismaHora).iniciarAtencion(IdVentanilla.V01);
        Turno v2 = Turno.registrar("T-002", 2L, mismaHora).iniciarAtencion(IdVentanilla.V02);
        Turno v3 = Turno.registrar("T-003", 3L, mismaHora).iniciarAtencion(IdVentanilla.V03);
        Turno t10 = Turno.registrar("T-010", 4L, mismaHora);
        Turno t2 = Turno.registrar("T-020", 5L, mismaHora);
        Turno t1 = Turno.registrar("T-030", 6L, mismaHora);
        Turno cancelado = Turno.registrar("T-040", 7L, mismaHora).cancelar();

        GestorTurnos gestor = GestorTurnos.reconstruir(
                List.of(v1, v2, v3, t1, t2, t10, cancelado), 7L, RELOJ_FIJO);

        List<Turno> fila = gestor.consultarFilaEspera();
        assertEquals(List.of(t10, t2, t1), fila);
        assertEquals(t10, gestor.obtenerSiguienteEnEspera().orElseThrow());

        gestor.cancelarTurno("T-020");
        assertEquals(List.of(t10, t1), gestor.consultarFilaEspera());

        GestorTurnos.ResultadoFinalizacion resV01 = gestor.finalizarAtencionYAsignar(IdVentanilla.V01);
        assertEquals(v1.id(), resV01.turnoFinalizado().id());
        assertEquals(t10.id(), resV01.turnoAsignado().orElseThrow().id());
        assertEquals(IdVentanilla.V01, resV01.turnoAsignado().orElseThrow().ventanillaAsignada());

        GestorTurnos.ResultadoFinalizacion resV02 = gestor.finalizarAtencionYAsignar(IdVentanilla.V02);
        assertEquals(v2.id(), resV02.turnoFinalizado().id());
        assertEquals(t1.id(), resV02.turnoAsignado().orElseThrow().id());
        assertEquals(IdVentanilla.V02, resV02.turnoAsignado().orElseThrow().ventanillaAsignada());

        assertTrue(gestor.consultarFilaEspera().isEmpty());
        assertTrue(gestor.obtenerSiguienteEnEspera().isEmpty());
    }

    @Test
    @DisplayName("CV-04: Finalizar atención con fila pendiente asigna automáticamente el siguiente FIFO a la ventanilla liberada")
    void finalizarAtencionLiberaVentanillaYAsignaAutomaticamenteElSiguienteTurno() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno(); // V01
        Turno t2 = gestor.registrarTurno(); // V02
        Turno t3 = gestor.registrarTurno(); // V03
        Turno t4 = gestor.registrarTurno(); // En espera
        Turno t5 = gestor.registrarTurno(); // En espera

        GestorTurnos.ResultadoFinalizacion resultado = gestor.finalizarAtencionYAsignar(IdVentanilla.V02);
        Turno finalizado = resultado.turnoFinalizado();
        Turno autoAsignado = resultado.turnoAsignado().orElseThrow();

        assertEquals(t2.id(), finalizado.id());
        assertEquals(EstadoTurno.ATENDIDO, finalizado.estado());
        assertEquals(IdVentanilla.V02, finalizado.ventanillaAsignada());

        assertEquals(t4.id(), autoAsignado.id());
        assertEquals(EstadoTurno.EN_ATENCION, autoAsignado.estado());
        assertEquals(IdVentanilla.V02, autoAsignado.ventanillaAsignada());
        assertEquals(t4.id(), gestor.consultarVentanilla(IdVentanilla.V02).turnoActual().id());
        assertEquals(List.of(t5), gestor.consultarFilaEspera());

        // Al vaciar las tres ventanillas restantes y no quedar fila, quedan libres
        gestor.finalizarAtencion(IdVentanilla.V01); // asigna T-005 a V01
        assertTrue(gestor.consultarFilaEspera().isEmpty());
        gestor.finalizarAtencion(IdVentanilla.V01);
        gestor.finalizarAtencion(IdVentanilla.V02);
        gestor.finalizarAtencion(IdVentanilla.V03);
        assertEquals(t1.id(), gestor.consultarTurno(t1.id()).orElseThrow().id());
        assertEquals(t3.id(), gestor.consultarTurno(t3.id()).orElseThrow().id());
        assertTrue(gestor.consultarVentanillas().stream().allMatch(Ventanilla::estaLibre));
    }

    @Test
    @DisplayName("Rechazar finalización en ventanilla libre o nula sin modificar el resto del sistema")
    void rechazarFinalizacionInvalidaSinAlterarEstado() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno(); // V01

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
        gestor.registrarTurno(); // T-001 -> V01
        gestor.registrarTurno(); // T-002 -> V02
        gestor.registrarTurno(); // T-003 -> V03
        Turno t4 = gestor.registrarTurno(); // En espera
        Turno t5 = gestor.registrarTurno(); // En espera
        Turno t6 = gestor.registrarTurno(); // En espera

        Turno cancelado = gestor.cancelarTurno(" " + t5.id() + " ");

        assertEquals(t5.id(), cancelado.id());
        assertEquals(EstadoTurno.CANCELADO, cancelado.estado());
        assertNull(cancelado.ventanillaAsignada());
        assertEquals(t5.fechaHoraRegistro(), cancelado.fechaHoraRegistro());

        assertEquals(List.of(t4, t6), gestor.consultarFilaEspera());

        // Al finalizar V01 y V02 se asignan T-004 y T-006 saltándose el cancelado T-005
        Turno asignadoV01 = gestor.finalizarAtencionYAsignar(IdVentanilla.V01).turnoAsignado().orElseThrow();
        Turno asignadoV02 = gestor.finalizarAtencionYAsignar(IdVentanilla.V02).turnoAsignado().orElseThrow();
        assertEquals(t4.id(), asignadoV01.id());
        assertEquals(t6.id(), asignadoV02.id());
        assertTrue(gestor.consultarFilaEspera().isEmpty());

        assertEquals(cancelado, gestor.consultarTurno(t5.id()).orElseThrow());
        assertEquals(3, gestor.consultarHistorialTerminales().size());
        assertEquals(6, gestor.consultarTurnos().size());
    }

    @Test
    @DisplayName("CV-06, RF-09, SCRUM-29 y SCRUM-49: Rechazar cancelaciones inválidas sin alterar estado ni cola")
    void rechazarCancelacionesInvalidasSinAlterarEstado() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1Atendido = gestor.registrarTurno(); // V01
        Turno t2EnAtencion = gestor.registrarTurno(); // V02
        gestor.registrarTurno(); // T-003 -> V03
        Turno t4Cancelado = gestor.registrarTurno(); // En espera
        Turno t5EnEspera = gestor.registrarTurno(); // En espera

        gestor.cancelarTurno(t4Cancelado.id());
        gestor.finalizarAtencion(IdVentanilla.V01); // T-001 atendido, T-005 entra a V01
        Turno t6EnEspera = gestor.registrarTurno(); // queda en espera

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
                () -> gestor.cancelarTurno(t4Cancelado.id()));
        assertTrue(errorYaCancelado.getMessage().contains(t4Cancelado.id()));

        assertTrue(gestor.consultarVentanilla(IdVentanilla.V01).estaOcupada());
        assertEquals(t5EnEspera.id(), gestor.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertEquals(t2EnAtencion.id(), gestor.consultarVentanilla(IdVentanilla.V02).turnoActual().id());
        assertEquals(List.of(t6EnEspera), gestor.consultarFilaEspera());
        assertEquals(filaAntes, gestor.consultarFilaEspera());
        assertEquals(todosAntes, gestor.consultarTurnos());
    }

    @Test
    @DisplayName("RF-10, SCRUM-31 y CV-10: Consultar historial completo y de estados terminales")
    void consultarHistorialCompletoYTerminales() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno(); // V01
        Turno t2 = gestor.registrarTurno(); // V02
        Turno t3 = gestor.registrarTurno(); // V03
        Turno t4 = gestor.registrarTurno(); // En espera
        Turno t5 = gestor.registrarTurno(); // En espera

        Turno atendido = gestor.finalizarAtencion(IdVentanilla.V01); // T-001 atendido, T-004 entra a V01
        Turno enAtencionV02 = gestor.consultarVentanilla(IdVentanilla.V02).turnoActual();
        Turno enAtencionV03 = gestor.consultarVentanilla(IdVentanilla.V03).turnoActual();
        Turno enAtencionV01 = gestor.consultarVentanilla(IdVentanilla.V01).turnoActual();
        Turno cancelado = gestor.cancelarTurno(t5.id());

        List<Turno> todos = gestor.consultarTurnos();
        assertEquals(5, todos.size());
        assertEquals(List.of(atendido, enAtencionV02, enAtencionV03, enAtencionV01, cancelado), todos);

        List<Turno> terminales = gestor.consultarHistorialTerminales();
        assertEquals(List.of(atendido, cancelado), terminales);
        assertEquals(t1.fechaHoraRegistro(), atendido.fechaHoraRegistro());
        assertEquals(t2.id(), enAtencionV02.id());
        assertEquals(t3.id(), enAtencionV03.id());
        assertEquals(t4.id(), enAtencionV01.id());
        assertEquals(t5.fechaHoraRegistro(), cancelado.fechaHoraRegistro());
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

        // Al registrar T-005, el motor drena primero T-004 en V01 (FIFO) y luego asigna T-005 a V02
        Turno nuevo = reconstruido.registrarTurno();
        assertEquals("T-005", nuevo.id());
        assertEquals(5L, nuevo.secuencia());
        assertEquals(IdVentanilla.V02, nuevo.ventanillaAsignada());
        assertEquals(enEspera.id(), reconstruido.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
        assertTrue(reconstruido.consultarFilaEspera().isEmpty());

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
