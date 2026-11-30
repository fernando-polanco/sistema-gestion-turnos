package mx.uady.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas del motor FIFO y ventanillas en GestorTurnos")
class GestorTurnosTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @Test
    @DisplayName("Registrar un nuevo turno lo inicializa En espera con fecha y hora de registro")
    void registrarTurnoInicializaEstadoYFecha() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno turno = gestor.registrarTurno();

        assertEquals(EstadoTurno.EN_ESPERA, turno.estado());
        assertEquals(LocalDateTime.now(RELOJ_FIJO), turno.fechaHoraRegistro());
        assertNull(turno.ventanillaAsignada());
        assertEquals(turno, gestor.consultarTurno(turno.id()).orElseThrow());
    }

    @Test
    @DisplayName("Consultar turno valida entradas vacías o nulas")
    void consultarTurnoValidaEntrada() {
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();

        assertEquals(t1, gestor.consultarTurno(t1.id()).orElseThrow());
        assertTrue(gestor.consultarTurno("T-999").isEmpty());
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno(null));
        assertThrows(ExcepcionDominio.class, () -> gestor.consultarTurno("   "));
    }
}
