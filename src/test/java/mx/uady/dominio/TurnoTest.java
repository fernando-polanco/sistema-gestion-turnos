package mx.uady.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Pruebas del modelo de dominio Turno y sus estados")
class TurnoTest {

    private static final LocalDateTime FECHA_BASE = LocalDateTime.of(2026, 11, 29, 10, 0);

    @Test
    @DisplayName("Registrar turno crea una instancia en espera sin ventanilla asignada")
    void registrarTurnoInicializaEstadoEnEspera() {
        Turno turno = Turno.registrar("T-001", 1L, FECHA_BASE);

        assertEquals("T-001", turno.id());
        assertEquals(1L, turno.secuencia());
        assertEquals(FECHA_BASE, turno.fechaHoraRegistro());
        assertEquals(EstadoTurno.EN_ESPERA, turno.estado());
        assertNull(turno.ventanillaAsignada());
    }

    @Test
    @DisplayName("Validar invariantes al construir un turno con datos inválidos")
    void rechazaInvariantesInvalidasEnConstruccion() {
        assertThrows(ExcepcionDominio.class, () -> Turno.registrar(null, 1L, FECHA_BASE));
        assertThrows(ExcepcionDominio.class, () -> Turno.registrar("   ", 1L, FECHA_BASE));
        assertThrows(ExcepcionDominio.class, () -> Turno.registrar("T-001", 0L, FECHA_BASE));
        assertThrows(ExcepcionDominio.class, () -> Turno.registrar("T-001", -5L, FECHA_BASE));
        assertThrows(ExcepcionDominio.class, () -> Turno.registrar("T-001", 1L, null));
        assertThrows(ExcepcionDominio.class,
                () -> new Turno("T-001", 1L, FECHA_BASE, null, null));
        assertThrows(ExcepcionDominio.class,
                () -> new Turno("T-001", 1L, FECHA_BASE, EstadoTurno.EN_ESPERA, IdVentanilla.V01));
        assertThrows(ExcepcionDominio.class,
                () -> new Turno("T-001", 1L, FECHA_BASE, EstadoTurno.CANCELADO, IdVentanilla.V01));
        assertThrows(ExcepcionDominio.class,
                () -> new Turno("T-001", 1L, FECHA_BASE, EstadoTurno.EN_ATENCION, null));
        assertThrows(ExcepcionDominio.class,
                () -> new Turno("T-001", 1L, FECHA_BASE, EstadoTurno.ATENDIDO, null));
    }
}
