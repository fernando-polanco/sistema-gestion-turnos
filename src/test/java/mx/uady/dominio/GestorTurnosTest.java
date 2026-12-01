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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas del motor FIFO y ventanillas en GestorTurnos")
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
    @DisplayName("El orden FIFO se determina por secuencia incluso con reloj fijo e IDs desordenados")
    void ordenFifoDependeDeSecuenciaYNoDeRelojNiId() {
        LocalDateTime mismaHora = LocalDateTime.of(2026, 11, 29, 10, 0);
        Turno t10 = Turno.registrar("T-010", 1L, mismaHora);
        Turno t2 = Turno.registrar("T-002", 2L, mismaHora);
        Turno t1 = Turno.registrar("T-001", 3L, mismaHora);
        Turno cancelado = Turno.registrar("T-000", 4L, mismaHora).cancelar();

        GestorTurnos gestor = GestorTurnos.reconstruir(List.of(t1, t2, t10, cancelado), 4L, RELOJ_FIJO);

        List<Turno> fila = gestor.consultarFilaEspera();
        assertEquals(List.of(t10, t2, t1), fila);
        assertEquals(t10, gestor.obtenerSiguienteEnEspera().orElseThrow());
    }

    @Test
    @DisplayName("CV-01: Consultar ventanillas libres y asignar en orden FIFO desde V02 y V01")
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
    @DisplayName("CV-02 y CV-03: Rechazar asignaciones con fila vacía, ventanilla ocupada o entrada nula")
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
    @DisplayName("CV-04: Finalizar atención libera la ventanilla y permite asignar el siguiente turno")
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
    @DisplayName("Consultar turno valida entradas vacías o nulas")
    void consultarTurnoValidaEntrada() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();

        assertEquals(t1, gestor.consultarTurno("T-001").orElseThrow());
        assertTrue(gestor.consultarTurno("T-999").isEmpty());
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno(null));
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno("   "));
    }

    @Test
    @DisplayName("SCRUM-28: Cancelar turno en espera lo excluye de la fila y lo conserva en historial")
    void cancelarTurnoEnEsperaLoExcluyeDeFilaYLoConservaEnHistorial() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();

        Turno cancelado = gestor.cancelarTurno(" " + t2.id() + " ");

        assertEquals(t2.id(), cancelado.id());
        assertEquals(EstadoTurno.CANCELADO, cancelado.estado());
        assertEquals(null, cancelado.ventanillaAsignada());

        assertEquals(List.of(t1, t3), gestor.consultarFilaEspera());

        assertEquals(t1.id(),
                gestor.asignarSiguienteTurno(IdVentanilla.V01).id());

        assertEquals(t3.id(),
                gestor.asignarSiguienteTurno(IdVentanilla.V02).id());

        assertTrue(gestor.consultarFilaEspera().isEmpty());

        assertEquals(cancelado,
                gestor.consultarTurno(t2.id()).orElseThrow());

        assertEquals(3, gestor.consultarTurnos().size());
    }

    @Test
    @DisplayName("SCRUM-29: Rechazar cancelaciones inválidas sin alterar el sistema")
    void rechazarCancelacionesInvalidasSinAlterarEstado() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();
        Turno t4 = gestor.registrarTurno();

        // Crear un turno atendido.
        gestor.asignarSiguienteTurno(IdVentanilla.V01);
        gestor.finalizarAtencion(IdVentanilla.V01);

        // Crear un turno en atención.
        gestor.asignarSiguienteTurno(IdVentanilla.V02);

        // Crear un turno previamente cancelado.
        gestor.cancelarTurno(t3.id());

        List<Turno> filaAntes = gestor.consultarFilaEspera();
        List<Turno> turnosAntes = gestor.consultarTurnos();

        // Identificadores inválidos.
        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(null));

        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno("   "));

        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno("T-001\n"));

        // Turno inexistente.
        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno("T-999"));

        // Turno en atención.
        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(t2.id()));

        // Turno atendido.
        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(t1.id()));

        // Turno previamente cancelado.
        assertThrows(ExcepcionDominio.class,
                () -> gestor.cancelarTurno(t3.id()));

        // Comprobar que el sistema no sufrió modificaciones.
        assertEquals(filaAntes, gestor.consultarFilaEspera());
        assertEquals(turnosAntes, gestor.consultarTurnos());

        assertTrue(gestor.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertEquals(t2.id(),
                gestor.consultarVentanilla(IdVentanilla.V02).turnoActual().id());

        assertEquals(EstadoTurno.EN_ESPERA, t4.estado());
    }

    @Test
    @DisplayName("SCRUM-31: Consultar historial completo y terminales")
    void consultarHistorialCompletoYTerminales() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        Turno t3 = gestor.registrarTurno();
        Turno t4 = gestor.registrarTurno();

        // T1 pasa a ATENDIDO.
        gestor.asignarSiguienteTurno(IdVentanilla.V01);
        gestor.finalizarAtencion(IdVentanilla.V01);

        // T2 pasa a CANCELADO.
        gestor.cancelarTurno(t2.id());

        // T3 permanece EN_ESPERA.
        // T4 permanece EN_ESPERA.

        List<Turno> historialCompleto = gestor.consultarTurnos();
        List<Turno> historialTerminales = gestor.consultarHistorialTerminales();

        // Comprobar identificadores del historial completo.
        assertEquals(
                List.of(t1.id(), t2.id(), t3.id(), t4.id()),
                historialCompleto.stream()
                        .map(Turno::id)
                        .toList()
        );

        // Comprobar estados actuales.
        assertEquals(
                List.of(
                        EstadoTurno.ATENDIDO,
                        EstadoTurno.CANCELADO,
                        EstadoTurno.EN_ESPERA,
                        EstadoTurno.EN_ESPERA
                ),
                historialCompleto.stream()
                        .map(Turno::estado)
                        .toList()
        );

        // Comprobar identificadores del historial terminal.
        assertEquals(
                List.of(t1.id(), t2.id()),
                historialTerminales.stream()
                        .map(Turno::id)
                        .toList()
        );

        assertEquals(EstadoTurno.ATENDIDO, historialTerminales.get(0).estado());
        assertEquals(EstadoTurno.CANCELADO, historialTerminales.get(1).estado());

        assertEquals(List.of(t3, t4), gestor.consultarFilaEspera());
    }
}
