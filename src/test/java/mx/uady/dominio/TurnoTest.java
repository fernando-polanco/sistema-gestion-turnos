package mx.uady.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    @Test
    @DisplayName("SCRUM-47: Transiciones válidas preservan inmutabilidad y etiquetas de estado")
    void transicionesValidasPreservanInmutabilidad() {
        Turno enEspera = Turno.registrar("T-001", 1L, FECHA_BASE);
        assertEquals("En espera", enEspera.estado().etiqueta());
        assertFalse(enEspera.estado().esTerminal());
        assertTrue(enEspera.estado().puedeTransicionarA(EstadoTurno.EN_ATENCION));
        assertTrue(enEspera.estado().puedeTransicionarA(EstadoTurno.CANCELADO));
        assertFalse(enEspera.estado().puedeTransicionarA(null));

        Turno enAtencion = enEspera.iniciarAtencion(IdVentanilla.V02);
        assertEquals("En atención", enAtencion.estado().etiqueta());
        assertFalse(enAtencion.estado().esTerminal());
        assertNotSame(enEspera, enAtencion);
        assertEquals(EstadoTurno.EN_ESPERA, enEspera.estado());
        assertNull(enEspera.ventanillaAsignada());
        assertEquals(EstadoTurno.EN_ATENCION, enAtencion.estado());
        assertEquals(IdVentanilla.V02, enAtencion.ventanillaAsignada());

        Turno atendido = enAtencion.finalizarAtencion();
        assertEquals("Atendido", atendido.estado().etiqueta());
        assertNotSame(enAtencion, atendido);
        assertEquals(EstadoTurno.EN_ATENCION, enAtencion.estado());
        assertEquals(EstadoTurno.ATENDIDO, atendido.estado());
        assertEquals(IdVentanilla.V02, atendido.ventanillaAsignada());

        Turno otroEnEspera = Turno.registrar("T-002", 2L, FECHA_BASE);
        Turno cancelado = otroEnEspera.cancelar();
        assertEquals("Cancelado", cancelado.estado().etiqueta());
        assertEquals(EstadoTurno.EN_ESPERA, otroEnEspera.estado());
        assertEquals(EstadoTurno.CANCELADO, cancelado.estado());
        assertNull(cancelado.ventanillaAsignada());
    }

    @Test
    @DisplayName("SCRUM-47: Rechazar transiciones inválidas y validar estados terminales")
    void rechazaTransicionesInvalidas() {
        Turno enEspera = Turno.registrar("T-001", 1L, FECHA_BASE);
        Turno enAtencion = enEspera.iniciarAtencion(IdVentanilla.V01);
        Turno atendido = enAtencion.finalizarAtencion();
        Turno cancelado = Turno.registrar("T-002", 2L, FECHA_BASE).cancelar();

        assertThrows(ExcepcionDominio.class, () -> enEspera.iniciarAtencion(null));
        assertThrows(ExcepcionDominio.class, enEspera::finalizarAtencion);
        assertThrows(ExcepcionDominio.class,
                () -> EstadoTurno.EN_ESPERA.validarTransicion("T-001", null));

        assertThrows(ExcepcionDominio.class, () -> enAtencion.iniciarAtencion(IdVentanilla.V02));
        assertThrows(ExcepcionDominio.class, enAtencion::cancelar);

        assertTrue(atendido.estado().esTerminal());
        assertThrows(ExcepcionDominio.class, () -> atendido.iniciarAtencion(IdVentanilla.V01));
        assertThrows(ExcepcionDominio.class, atendido::finalizarAtencion);
        assertThrows(ExcepcionDominio.class, atendido::cancelar);

        assertTrue(cancelado.estado().esTerminal());
        assertThrows(ExcepcionDominio.class, () -> cancelado.iniciarAtencion(IdVentanilla.V01));
        assertThrows(ExcepcionDominio.class, cancelado::finalizarAtencion);
        assertThrows(ExcepcionDominio.class, cancelado::cancelar);
    }
}
