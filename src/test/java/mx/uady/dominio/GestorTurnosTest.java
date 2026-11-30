package mx.uady.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    @DisplayName("Seleccionar siguiente en espera elige el turno de menor secuencia aunque compartan hora")
    void seleccionarSiguienteEligeMenorSecuencia() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        assertTrue(gestor.obtenerSiguienteEnEspera().isEmpty());

        Turno t1 = gestor.registrarTurno();
        gestor.registrarTurno();
        gestor.registrarTurno();

        assertEquals(t1, gestor.obtenerSiguienteEnEspera().orElseThrow());
    }

    @Test
    @DisplayName("Consultar las tres ventanillas iniciales las muestra libres en orden fijo")
    void consultarVentanillasInicialesLibres() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        List<Ventanilla> ventanillas = gestor.consultarVentanillas();
        assertEquals(3, ventanillas.size());
        assertEquals(IdVentanilla.V01, ventanillas.get(0).id());
        assertEquals(IdVentanilla.V02, ventanillas.get(1).id());
        assertEquals(IdVentanilla.V03, ventanillas.get(2).id());
        assertTrue(ventanillas.stream().allMatch(Ventanilla::estaLibre));
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarVentanilla(null));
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
}
