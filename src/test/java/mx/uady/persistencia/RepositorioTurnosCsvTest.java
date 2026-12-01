package mx.uady.persistencia;

import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.GestorTurnos;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas de persistencia CSV en RepositorioTurnosCsv")
class RepositorioTurnosCsvTest {

    private static final ZoneId ZONA = ZoneId.of("America/Merida");
    private static final Clock RELOJ_FIJO = Clock.fixed(Instant.parse("2026-11-29T16:00:00Z"), ZONA);
    private static final String ENCABEZADO_TURNOS =
            "id,secuencia,fecha_hora_registro,estado,ventanilla_asignada\n";
    private static final String SECUENCIA_INICIAL = "ultima_secuencia\n0\n";

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("El repositorio por defecto apunta a datos/ en la raíz del proyecto")
    void configuracionPorDefectoApuntaACarpetaDatos() {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv();

        assertEquals(Path.of("datos"), repositorio.directorioDatos());
        assertEquals(Path.of("datos", "turnos.csv"), repositorio.archivoTurnos());
        assertEquals(Path.of("datos", "secuencia.csv"), repositorio.archivoSecuencia());
    }

    @Test
    @DisplayName("Primera ejecución sin carpeta ni archivos crea datos/, turnos.csv y secuencia.csv en estado vacío")
    void primeraEjecucionCreaCarpetaYArchivosBaseVacios() throws IOException {
        Path directorioInexistente = tempDir.resolve("datos-nuevos");
        RepositorioTurnosCsv repoDesdeCero = new RepositorioTurnosCsv(directorioInexistente);

        EstadoPersistido cargado = repoDesdeCero.cargar();
        assertTrue(cargado.turnos().isEmpty());
        assertEquals(0L, cargado.ultimaSecuencia());
        assertTrue(Files.isDirectory(directorioInexistente));
        assertTrue(Files.isRegularFile(repoDesdeCero.archivoTurnos()));
        assertTrue(Files.isRegularFile(repoDesdeCero.archivoSecuencia()));
        assertEquals(ENCABEZADO_TURNOS, Files.readString(repoDesdeCero.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals(SECUENCIA_INICIAL, Files.readString(repoDesdeCero.archivoSecuencia(), StandardCharsets.UTF_8));
        assertSinTemporalesNiRespaldos(directorioInexistente);

        EstadoPersistido recargado = repoDesdeCero.cargar();
        assertTrue(recargado.turnos().isEmpty());
        assertEquals(0L, recargado.ultimaSecuencia());

        Path directorioVacioExistente = tempDir.resolve("datos-vacios");
        Files.createDirectories(directorioVacioExistente);
        RepositorioTurnosCsv repoCarpetaVacia = new RepositorioTurnosCsv(directorioVacioExistente);

        EstadoPersistido cargadoCarpetaVacia = repoCarpetaVacia.cargar();
        assertTrue(cargadoCarpetaVacia.turnos().isEmpty());
        assertEquals(0L, cargadoCarpetaVacia.ultimaSecuencia());
        assertEquals(ENCABEZADO_TURNOS, Files.readString(repoCarpetaVacia.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals(SECUENCIA_INICIAL, Files.readString(repoCarpetaVacia.archivoSecuencia(), StandardCharsets.UTF_8));
        assertSinTemporalesNiRespaldos(directorioVacioExistente);
    }

    @Test
    @DisplayName("Si falla la inicialización automática de la primera ejecución no quedan archivos huérfanos")
    void falloEnInicializacionDePrimeraEjecucionNoDejaArchivosHuerfanos() throws IOException {
        Path directorioFallo = tempDir.resolve("datos-fallo-inicio");
        RepositorioTurnosCsv repoConFallo = new RepositorioTurnosCsv(directorioFallo, etapa -> {
            if (etapa == EtapaGuardado.DESPUES_DE_APLICAR_TURNOS) {
                throw new UncheckedIOException(new IOException("Fallo simulado en inicialización"));
            }
        });

        assertThrows(ExcepcionPersistencia.class, repoConFallo::cargar);
        assertFalse(Files.exists(repoConFallo.archivoTurnos()));
        assertFalse(Files.exists(repoConFallo.archivoSecuencia()));
        assertSinTemporalesNiRespaldos(directorioFallo);
    }

    @Test
    @DisplayName("RF-11, CV-07, CV-10: Guardar y recuperar turnos en los cuatro estados, ventanillas y fila FIFO")
    void guardaYRecuperaTodosLosEstadosYVentanillas() throws IOException {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);
        LocalDateTime base = LocalDateTime.of(2026, 11, 29, 9, 30, 15);

        Turno t1Atendido = Turno.registrar("T-001", 1L, base)
                .iniciarAtencion(IdVentanilla.V01)
                .finalizarAtencion();
        Turno t2Cancelado = Turno.registrar("T-002", 2L, base.plusMinutes(1))
                .cancelar();
        Turno t3EnAtencionV02 = Turno.registrar("T-003", 3L, base.plusMinutes(2))
                .iniciarAtencion(IdVentanilla.V02);
        Turno t4EnEspera = Turno.registrar("T-004", 4L, base.plusMinutes(3));
        Turno t5EnEspera = Turno.registrar("T-005", 5L, base.plusMinutes(4));

        GestorTurnos gestorOriginal = GestorTurnos.reconstruir(
                List.of(t5EnEspera, t1Atendido, t3EnAtencionV02, t2Cancelado, t4EnEspera),
                5L,
                RELOJ_FIJO
        );

        repositorio.guardar(gestorOriginal);

        assertTrue(Files.exists(repositorio.archivoTurnos()));
        assertTrue(Files.exists(repositorio.archivoSecuencia()));
        assertSinTemporalesNiRespaldos(tempDir);

        GestorTurnos gestorRecuperado = repositorio.cargarGestor(RELOJ_FIJO);

        assertEquals(5L, gestorRecuperado.ultimaSecuencia());
        assertEquals(List.of(t4EnEspera, t5EnEspera), gestorRecuperado.consultarFilaEspera());
        assertTrue(gestorRecuperado.consultarVentanilla(IdVentanilla.V01).estaLibre());
        assertTrue(gestorRecuperado.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        assertEquals(t3EnAtencionV02, gestorRecuperado.consultarVentanilla(IdVentanilla.V02).turnoActual());
        assertTrue(gestorRecuperado.consultarVentanilla(IdVentanilla.V03).estaLibre());
        assertEquals(
                List.of(t1Atendido, t2Cancelado, t3EnAtencionV02, t4EnEspera, t5EnEspera),
                gestorRecuperado.consultarTurnos()
        );
    }

    @Test
    @DisplayName("CV-08: Al reiniciar se conserva el contador de secuencia y no se reutilizan IDs")
    void conservaSecuenciaYEvitaReutilizacionDeIdsTrasReinicio() {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);

        Turno t1 = gestor.registrarTurno(); // V01
        gestor.registrarTurno(); // V02
        gestor.registrarTurno(); // V03
        Turno t4 = gestor.registrarTurno(); // En espera
        gestor.finalizarAtencion(IdVentanilla.V01); // T-001 atendido, T-004 entra a V01

        repositorio.guardar(gestor);

        // Simular reinicio con una nueva instancia del repositorio sobre los mismos CSV
        RepositorioTurnosCsv trasReinicio = new RepositorioTurnosCsv(tempDir);
        GestorTurnos recuperado = trasReinicio.cargarGestor(RELOJ_FIJO);

        Turno t5 = recuperado.registrarTurno();
        assertEquals("T-005", t5.id());
        assertEquals(5L, t5.secuencia());
        assertEquals(5L, recuperado.ultimaSecuencia());
        assertEquals(List.of(t5), recuperado.consultarFilaEspera());
        assertEquals(t4.id(), recuperado.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
        assertEquals(EstadoTurno.ATENDIDO, recuperado.consultarTurno(t1.id()).orElseThrow().estado());

        // También cuando secuencia.csv está por encima de los turnos almacenados
        trasReinicio.guardar(new EstadoPersistido(List.of(), 10L));
        GestorTurnos desdeSecuenciaAlta = new RepositorioTurnosCsv(tempDir).cargarGestor(RELOJ_FIJO);
        Turno t11 = desdeSecuenciaAlta.registrarTurno();
        assertEquals("T-011", t11.id());
        assertEquals(11L, t11.secuencia());
    }

    @Test
    @DisplayName("RD-03: Rechaza archivo faltante cuando su par existe sin sobrescribir el existente")
    void rechazaArchivoFaltanteSinSobrescribirExistente() throws IOException {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);
        String contenidoTurnos = ENCABEZADO_TURNOS + "T-001,1,2026-11-29T10:00:00,EN_ESPERA,\n";
        Files.writeString(repositorio.archivoTurnos(), contenidoTurnos, StandardCharsets.UTF_8);

        ExcepcionPersistencia errorSinSecuencia = assertThrows(ExcepcionPersistencia.class, repositorio::cargar);
        assertTrue(errorSinSecuencia.getMessage().contains("secuencia.csv"));
        assertEquals(contenidoTurnos, Files.readString(repositorio.archivoTurnos(), StandardCharsets.UTF_8));
        assertFalse(Files.exists(repositorio.archivoSecuencia()));

        Files.delete(repositorio.archivoTurnos());
        String contenidoSecuencia = """
                ultima_secuencia
                4
                """;
        Files.writeString(repositorio.archivoSecuencia(), contenidoSecuencia, StandardCharsets.UTF_8);

        ExcepcionPersistencia errorSinTurnos = assertThrows(ExcepcionPersistencia.class, repositorio::cargar);
        assertTrue(errorSinTurnos.getMessage().contains("turnos.csv"));
        assertEquals(contenidoSecuencia, Files.readString(repositorio.archivoSecuencia(), StandardCharsets.UTF_8));
        assertFalse(Files.exists(repositorio.archivoTurnos()));
    }

    @Test
    @DisplayName("SCRUM-35, RD-03: Rechaza archivos vacíos, encabezados inválidos o filas malformadas sin modificarlos")
    void rechazaCsvCorruptosOMalformadosSinSobrescribir() throws IOException {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);

        // 1. Ambos archivos vacíos (0 bytes) o solo turnos.csv vacío (0 bytes)
        escribirCrudos(repositorio, "", "");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);
        assertEquals("", Files.readString(repositorio.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals("", Files.readString(repositorio.archivoSecuencia(), StandardCharsets.UTF_8));

        escribirCrudos(repositorio, "", "ultima_secuencia\n1\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);
        assertEquals("", Files.readString(repositorio.archivoTurnos(), StandardCharsets.UTF_8));

        // 2. Encabezados incorrectos o en distinto orden
        escribirCrudos(repositorio,
                "secuencia,id,fecha_hora_registro,estado,ventanilla_asignada\n",
                "ultima_secuencia\n0\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // 3. secuencia.csv sin registros de datos o con múltiples registros
        escribirCrudos(repositorio, ENCABEZADO_TURNOS, "ultima_secuencia\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        escribirCrudos(repositorio, ENCABEZADO_TURNOS, "ultima_secuencia\n1\n2\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // 4. Valor de secuencia negativo, no numérico o con signos/espacios
        for (String seqInvalida : List.of("-1", "abc", "+1", " 1 ", "")) {
            escribirCrudos(repositorio, ENCABEZADO_TURNOS, "ultima_secuencia\n" + seqInvalida + "\n");
            assertThrows(ExcepcionPersistencia.class, repositorio::cargar,
                    "Debió rechazar secuencia: '" + seqInvalida + "'");
        }

        // 5. Número incorrecto de columnas en turnos.csv
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS + "T-001,1,2026-11-29T10:00:00,EN_ESPERA\n",
                "ultima_secuencia\n1\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // 6. Campos inválidos en fila: ID vacío, secuencia <= 0, fecha inválida, estado desconocido, ventanilla inválida
        List<String> filasInvalidas = List.of(
                ",1,2026-11-29T10:00:00,EN_ESPERA,",
                "T-001,0,2026-11-29T10:00:00,EN_ESPERA,",
                "T-001,xyz,2026-11-29T10:00:00,EN_ESPERA,",
                "T-001,1,29/11/2026 10:00,EN_ESPERA,",
                "T-001,1,2026-11-29T10:00:00,En espera,",
                "T-001,1,2026-11-29T10:00:00,DESCONOCIDO,",
                "T-001,1,2026-11-29T10:00:00,EN_ATENCION,V04",
                "\"T-001,1,2026-11-29T10:00:00,EN_ESPERA,"
        );
        for (String fila : filasInvalidas) {
            String contenido = ENCABEZADO_TURNOS + fila + "\n";
            escribirCrudos(repositorio, contenido, "ultima_secuencia\n1\n");
            assertThrows(ExcepcionPersistencia.class, repositorio::cargar,
                    "Debió rechazar fila inválida: " + fila);
            assertEquals(contenido, Files.readString(repositorio.archivoTurnos(), StandardCharsets.UTF_8));
        }

        // 7. Ruta de archivo CSV reemplazada por un directorio
        Path dirConArchivoComoCarpeta = tempDir.resolve("datos-archivo-directorio");
        Files.createDirectories(dirConArchivoComoCarpeta.resolve(ContratoCsv.ARCHIVO_TURNOS));
        Files.writeString(
                dirConArchivoComoCarpeta.resolve(ContratoCsv.ARCHIVO_SECUENCIA),
                SECUENCIA_INICIAL,
                StandardCharsets.UTF_8
        );
        RepositorioTurnosCsv repoArchivoEsDirectorio = new RepositorioTurnosCsv(dirConArchivoComoCarpeta);
        assertThrows(ExcepcionPersistencia.class, repoArchivoEsDirectorio::cargar);
        assertTrue(Files.isDirectory(repoArchivoEsDirectorio.archivoTurnos()));
    }

    @Test
    @DisplayName("SCRUM-35: Rechaza violaciones de invariantes de dominio y relaciones entre archivos")
    void rechazaInconsistenciasDeDominioAlCargar() throws IOException {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);

        // EN_ESPERA con ventanilla asignada
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS + "T-001,1,2026-11-29T10:00:00,EN_ESPERA,V01\n",
                "ultima_secuencia\n1\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // EN_ATENCION sin ventanilla asignada
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS + "T-001,1,2026-11-29T10:00:00,EN_ATENCION,\n",
                "ultima_secuencia\n1\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // Dos turnos EN_ATENCION en la misma ventanilla V01
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS
                        + "T-001,1,2026-11-29T10:00:00,EN_ATENCION,V01\n"
                        + "T-002,2,2026-11-29T10:01:00,EN_ATENCION,V01\n",
                "ultima_secuencia\n2\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // ID duplicado
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS
                        + "T-001,1,2026-11-29T10:00:00,EN_ESPERA,\n"
                        + "T-001,2,2026-11-29T10:01:00,EN_ESPERA,\n",
                "ultima_secuencia\n2\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // Secuencia duplicada
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS
                        + "T-001,1,2026-11-29T10:00:00,EN_ESPERA,\n"
                        + "T-002,1,2026-11-29T10:01:00,EN_ESPERA,\n",
                "ultima_secuencia\n2\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);

        // Turno con secuencia mayor que ultima_secuencia
        escribirCrudos(repositorio,
                ENCABEZADO_TURNOS + "T-005,5,2026-11-29T10:00:00,EN_ESPERA,\n",
                "ultima_secuencia\n3\n");
        assertThrows(ExcepcionPersistencia.class, repositorio::cargar);
    }

    @Test
    @DisplayName("CV-09, RD-02, SCRUM-37: Interrupción controlada entre archivos revierte el guardado sin estados parciales")
    void interrupcionControladaRevierteCambiosSinEstadosParciales() throws IOException {
        RepositorioTurnosCsv repositorioNormal = new RepositorioTurnosCsv(tempDir);
        GestorTurnos gestorInicial = new GestorTurnos(RELOJ_FIJO);
        Turno t1 = gestorInicial.registrarTurno(); // V01
        gestorInicial.registrarTurno(); // V02
        gestorInicial.registrarTurno(); // V03
        Turno t4 = gestorInicial.registrarTurno(); // En espera
        repositorioNormal.guardar(gestorInicial);

        String turnosPrevios = Files.readString(repositorioNormal.archivoTurnos(), StandardCharsets.UTF_8);
        String secuenciaPrevia = Files.readString(repositorioNormal.archivoSecuencia(), StandardCharsets.UTF_8);

        GestorTurnos gestorNuevo = repositorioNormal.cargarGestor(RELOJ_FIJO);
        gestorNuevo.finalizarAtencion(IdVentanilla.V01);
        gestorNuevo.registrarTurno();

        for (EtapaGuardado etapaFallo : EtapaGuardado.values()) {
            RepositorioTurnosCsv repositorioConFallo = new RepositorioTurnosCsv(tempDir, etapa -> {
                if (etapa == etapaFallo) {
                    throw new UncheckedIOException(new IOException("Fallo simulado en " + etapa));
                }
            });

            assertThrows(ExcepcionPersistencia.class, () -> repositorioConFallo.guardar(gestorNuevo));
            assertEquals(turnosPrevios, Files.readString(repositorioNormal.archivoTurnos(), StandardCharsets.UTF_8));
            assertEquals(secuenciaPrevia, Files.readString(repositorioNormal.archivoSecuencia(), StandardCharsets.UTF_8));
            assertSinTemporalesNiRespaldos(tempDir);

            GestorTurnos recuperado = repositorioNormal.cargarGestor(RELOJ_FIJO);
            assertEquals(4L, recuperado.ultimaSecuencia());
            assertEquals(t1.id(), recuperado.consultarVentanilla(IdVentanilla.V01).turnoActual().id());
            assertEquals(List.of(t4), recuperado.consultarFilaEspera());
        }
    }

    @Test
    @DisplayName("CV-09 en primer guardado: Interrupción al aplicar segundo archivo elimina el primero y deja estado limpio")
    void interrupcionEnPrimerGuardadoNoDejaArchivoHuerfano() throws IOException {
        Path directorioNuevo = tempDir.resolve("primer-guardado");
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        gestor.registrarTurno();

        RepositorioTurnosCsv repositorioConFallo = new RepositorioTurnosCsv(directorioNuevo, etapa -> {
            if (etapa == EtapaGuardado.DESPUES_DE_APLICAR_TURNOS) {
                throw new ExcepcionPersistencia("Fallo simulado antes de confirmar secuencia.csv");
            }
        });

        assertThrows(ExcepcionPersistencia.class, () -> repositorioConFallo.guardar(gestor));
        assertFalse(Files.exists(repositorioConFallo.archivoTurnos()));
        assertFalse(Files.exists(repositorioConFallo.archivoSecuencia()));
        assertSinTemporalesNiRespaldos(directorioNuevo);

        EstadoPersistido recuperado = new RepositorioTurnosCsv(directorioNuevo).cargar();
        assertTrue(recuperado.turnos().isEmpty());
        assertEquals(0L, recuperado.ultimaSecuencia());
        assertTrue(Files.isRegularFile(repositorioConFallo.archivoTurnos()));
        assertTrue(Files.isRegularFile(repositorioConFallo.archivoSecuencia()));
    }

    @Test
    @DisplayName("SCRUM-36, SCRUM-37: Rechaza guardar estado nulo o inconsistente y rutas inválidas sin dañar disco")
    void rechazaGuardadoDeEstadoInvalidoYRutasInvalidas() throws IOException {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);
        GestorTurnos gestorValido = new GestorTurnos(RELOJ_FIJO);
        gestorValido.registrarTurno();
        repositorio.guardar(gestorValido);

        String turnosAntes = Files.readString(repositorio.archivoTurnos(), StandardCharsets.UTF_8);
        String secuenciaAntes = Files.readString(repositorio.archivoSecuencia(), StandardCharsets.UTF_8);

        assertThrows(ExcepcionPersistencia.class, () -> repositorio.guardar((EstadoPersistido) null));
        assertThrows(ExcepcionPersistencia.class, () -> repositorio.guardar((GestorTurnos) null));

        LocalDateTime fecha = LocalDateTime.now(RELOJ_FIJO);
        Turno conflicto1 = Turno.registrar("T-001", 1L, fecha).iniciarAtencion(IdVentanilla.V01);
        Turno conflicto2 = Turno.registrar("T-002", 2L, fecha).iniciarAtencion(IdVentanilla.V01);
        EstadoPersistido inconsistente = new EstadoPersistido(List.of(conflicto1, conflicto2), 2L);

        assertThrows(ExcepcionPersistencia.class, () -> repositorio.guardar(inconsistente));
        assertEquals(turnosAntes, Files.readString(repositorio.archivoTurnos(), StandardCharsets.UTF_8));
        assertEquals(secuenciaAntes, Files.readString(repositorio.archivoSecuencia(), StandardCharsets.UTF_8));

        Path archivoNoDirectorio = tempDir.resolve("archivo.txt");
        Files.writeString(archivoNoDirectorio, "contenido", StandardCharsets.UTF_8);
        RepositorioTurnosCsv repoRutaInvalida = new RepositorioTurnosCsv(archivoNoDirectorio);
        assertThrows(ExcepcionPersistencia.class, repoRutaInvalida::cargar);
        assertThrows(ExcepcionPersistencia.class, () -> repoRutaInvalida.guardar(EstadoPersistido.vacio()));

        assertThrows(ExcepcionPersistencia.class, () -> new RepositorioTurnosCsv(null));
        assertThrows(ExcepcionPersistencia.class, () -> new RepositorioTurnosCsv(tempDir, null));
    }

    @Test
    @DisplayName("RNF-P01: Guardar y recuperar 200 turnos en CSV responde muy por debajo de 2 segundos")
    void rendimientoConDoscientosTurnos() {
        RepositorioTurnosCsv repositorio = new RepositorioTurnosCsv(tempDir);
        GestorTurnos gestor = new GestorTurnos(RELOJ_FIJO);
        for (int i = 0; i < 200; i++) {
            gestor.registrarTurno();
        }
        gestor.finalizarAtencion(IdVentanilla.V01);
        gestor.finalizarAtencion(IdVentanilla.V02);

        assertTimeoutPreemptively(Duration.ofSeconds(2), () -> {
            repositorio.guardar(gestor);
            GestorTurnos recuperado = repositorio.cargarGestor(RELOJ_FIJO);
            assertEquals(200, recuperado.consultarTurnos().size());
            assertEquals(200L, recuperado.ultimaSecuencia());
            assertEquals(195, recuperado.consultarFilaEspera().size());
            assertTrue(recuperado.consultarVentanilla(IdVentanilla.V02).estaOcupada());
        });
    }

    private void escribirCrudos(RepositorioTurnosCsv repo, String contenidoTurnos, String contenidoSecuencia)
            throws IOException {
        Files.writeString(repo.archivoTurnos(), contenidoTurnos, StandardCharsets.UTF_8);
        Files.writeString(repo.archivoSecuencia(), contenidoSecuencia, StandardCharsets.UTF_8);
    }

    private void assertSinTemporalesNiRespaldos(Path directorio) throws IOException {
        if (!Files.exists(directorio)) {
            return;
        }
        try (Stream<Path> archivos = Files.list(directorio)) {
            List<String> residuales = archivos
                    .map(path -> path.getFileName().toString())
                    .filter(nombre -> nombre.endsWith(".tmp") || nombre.endsWith(".bak"))
                    .toList();
            assertTrue(residuales.isEmpty(), "Quedaron archivos temporales o respaldos: " + residuales);
        }
    }
}
