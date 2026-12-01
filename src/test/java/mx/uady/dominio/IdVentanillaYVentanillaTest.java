package mx.uady.dominio;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas de IdVentanilla y Ventanilla")
class IdVentanillaYVentanillaTest {

    private static final LocalDateTime FECHA_BASE = LocalDateTime.of(2026, 11, 29, 10, 0);

    @Test
    @DisplayName("Solo existen exactamente las tres ventanillas fijas V01, V02 y V03 en orden de prioridad")
    void existenTresVentanillasFijas() {
        assertArrayEquals(
                new IdVentanilla[]{IdVentanilla.V01, IdVentanilla.V02, IdVentanilla.V03},
                IdVentanilla.values()
        );
        assertEquals(
                List.of(IdVentanilla.V01, IdVentanilla.V02, IdVentanilla.V03),
                IdVentanilla.ordenPrioridad()
        );
    }

    @Test
    @DisplayName("Convertir texto válido a IdVentanilla y rechazar entradas inválidas")
    void validaConversionDesdeTexto() {
        assertEquals(IdVentanilla.V01, IdVentanilla.desdeTexto("V01"));
        assertEquals(IdVentanilla.V02, IdVentanilla.desdeTexto(" v02 "));
        assertEquals(IdVentanilla.V03, IdVentanilla.desdeTexto("V03"));

        assertThrows(ExcepcionDominio.class, () -> IdVentanilla.desdeTexto(null));
        assertThrows(ExcepcionDominio.class, () -> IdVentanilla.desdeTexto("   "));
        assertThrows(ExcepcionDominio.class, () -> IdVentanilla.desdeTexto("V04"));
        assertThrows(ExcepcionDominio.class, () -> IdVentanilla.desdeTexto("1"));
    }

    @Test
    @DisplayName("Ventanilla libre y ocupada mantienen sus invariantes")
    void ventanillaValidaIntegridadConTurno() {
        Ventanilla libre = Ventanilla.libre(IdVentanilla.V01);
        assertTrue(libre.estaLibre());
        assertFalse(libre.estaOcupada());
        assertTrue(libre.obtenerTurnoActual().isEmpty());

        Turno enAtencionV01 = Turno.registrar("T-001", 1L, FECHA_BASE)
                .iniciarAtencion(IdVentanilla.V01);
        Ventanilla ocupada = Ventanilla.ocupada(IdVentanilla.V01, enAtencionV01);
        assertFalse(ocupada.estaLibre());
        assertTrue(ocupada.estaOcupada());
        assertEquals(enAtencionV01, ocupada.obtenerTurnoActual().orElseThrow());

        Turno enEspera = Turno.registrar("T-002", 2L, FECHA_BASE);
        assertThrows(ExcepcionDominio.class, () -> Ventanilla.ocupada(IdVentanilla.V01, null));
        assertThrows(ExcepcionDominio.class, () -> Ventanilla.ocupada(IdVentanilla.V01, enEspera));
        assertThrows(ExcepcionDominio.class, () -> Ventanilla.ocupada(IdVentanilla.V02, enAtencionV01));
    }
}
