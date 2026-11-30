package mx.uady.persistencia;

import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.ExcepcionDominio;
import mx.uady.dominio.GestorTurnos;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas de EstadoPersistido")
class EstadoPersistidoTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);

    @Test
    @DisplayName("Estado vacío y captura desde GestorTurnos conservan inmutabilidad")
    void estadoVacioYDesdeGestor() {
        EstadoPersistido vacio = EstadoPersistido.vacio();
        assertTrue(vacio.turnos().isEmpty());
        assertEquals(0L, vacio.ultimaSecuencia());

        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestor.registrarTurno();
        Turno t2 = gestor.registrarTurno();
        gestor.asignarSiguienteTurno(IdVentanilla.V01);

        EstadoPersistido captura = EstadoPersistido.desde(gestor);
        assertEquals(2, captura.turnos().size());
        assertEquals(2L, captura.ultimaSecuencia());

        assertThrows(UnsupportedOperationException.class, () -> captura.turnos().add(t2));

        GestorTurnos reconstruido = captura.aGestorTurnos(RELOJ_FIJO);
        assertEquals(t1.id(), reconstruido.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
        assertEquals(EstadoTurno.EN_ATENCION,
                reconstruido.consultarVentanilla(IdVentanilla.V01).turnoActual().estado());
        assertEquals(List.of(t2), reconstruido.consultarFilaEspera());
        assertEquals(2L, reconstruido.ultimaSecuencia());
    }

    @Test
    @DisplayName("Rechazar entradas nulas o secuencias negativas al construir EstadoPersistido")
    void validaEntradasAlConstruir() {
        assertThrows(ExcepcionPersistencia.class, () -> new EstadoPersistido(null, 0L));

        List<Turno> conNulo = new ArrayList<>();
        conNulo.add(Turno.registrar("T-001", 1L, LocalDateTime.now(RELOJ_FIJO)));
        conNulo.add(null);
        assertThrows(ExcepcionPersistencia.class, () -> new EstadoPersistido(conNulo, 1L));

        assertThrows(ExcepcionPersistencia.class, () -> new EstadoPersistido(List.of(), -1L));
        assertThrows(ExcepcionPersistencia.class, () -> EstadoPersistido.desde(null));

        EstadoPersistido estado = new EstadoPersistido(List.of(), 0L);
        assertThrows(ExcepcionDominio.class, () -> estado.aGestorTurnos(null));
    }
}
