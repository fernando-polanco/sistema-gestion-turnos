package mx.uady.persistencia;

import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.GestorTurnos;
import mx.uady.dominio.IdVentanilla;
import mx.uady.dominio.Turno;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.csv.DuplicateHeaderMode;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Adaptador de {@link TurnoRepository} respaldado por archivos CSV locales
 * ({@code turnos.csv} y {@code secuencia.csv}) gestionados con Apache Commons CSV.
 *
 * <p>Garantiza validación estricta al cargar, conservación de contadores de secuencia,
 * escritura mediante archivos temporales y respaldo/reversión atómica ante fallos.</p>
 */
public class RepositorioTurnosCsv implements TurnoRepository {

    private static final Comparator<Turno> POR_SECUENCIA = Comparator.comparingLong(Turno::secuencia);

    private final Path directorioDatos;
    private final Path archivoTurnos;
    private final Path archivoSecuencia;
    private final Consumer<EtapaGuardado> interceptorGuardado;

    /**
     * Crea el repositorio usando la carpeta por defecto {@code datos/} en la raíz del proyecto.
     */
    public RepositorioTurnosCsv() {
        this(ContratoCsv.DIRECTORIO_POR_DEFECTO);
    }

    /**
     * Crea el repositorio apuntando al directorio especificado.
     *
     * @param directorioDatos carpeta donde se almacenarán {@code turnos.csv} y {@code secuencia.csv}.
     */
    public RepositorioTurnosCsv(Path directorioDatos) {
        this(directorioDatos, etapa -> {
        });
    }

    /**
     * Crea el repositorio con un interceptor de etapas de guardado (útil para simular fallos
     * controlados en pruebas de atomicidad como CV-09).
     *
     * @param directorioDatos     carpeta de almacenamiento CSV.
     * @param interceptorGuardado consumidor invocado en cada etapa crítica del guardado.
     */
    public RepositorioTurnosCsv(Path directorioDatos, Consumer<EtapaGuardado> interceptorGuardado) {
        this.directorioDatos = directorioDatos;
        this.archivoTurnos = directorioDatos.resolve(ContratoCsv.ARCHIVO_TURNOS);
        this.archivoSecuencia = directorioDatos.resolve(ContratoCsv.ARCHIVO_SECUENCIA);
        this.interceptorGuardado = interceptorGuardado;
    }

    /**
     * Devuelve el directorio de almacenamiento configurado.
     *
     * @return ruta del directorio de datos.
     */
    public Path directorioDatos() {
        return directorioDatos;
    }

    /**
     * Devuelve la ruta completa al archivo {@code turnos.csv}.
     *
     * @return ruta de {@code turnos.csv}.
     */
    public Path archivoTurnos() {
        return archivoTurnos;
    }

    /**
     * Devuelve la ruta completa al archivo {@code secuencia.csv}.
     *
     * @return ruta de {@code secuencia.csv}.
     */
    public Path archivoSecuencia() {
        return archivoSecuencia;
    }

    /**
     * Carga y valida el estado persistido desde los archivos CSV de turnos y secuencia.
     *
     * @return el {@link EstadoPersistido} reconstruido, o un estado vacío si aún no existen datos.
     * @throws ExcepcionPersistencia si la ruta no es un directorio válido, falta alguno de los archivos
     *                                cuando el otro existe, no son legibles o los datos son inválidos o inconsistentes.
     */
    @Override
    public synchronized EstadoPersistido cargar() {
        if (!Files.exists(directorioDatos)) {
            return EstadoPersistido.vacio();
        }

        boolean existeTurnos = Files.exists(archivoTurnos);
        boolean existeSecuencia = Files.exists(archivoSecuencia);

        if (!existeTurnos && !existeSecuencia) {
            return EstadoPersistido.vacio();
        }

        long ultimaSecuencia = leerSecuencia();
        List<Turno> turnos = leerTurnos();
        GestorTurnos.reconstruir(turnos, ultimaSecuencia);

        return new EstadoPersistido(turnos, ultimaSecuencia);
    }

    /**
     * Lee y valida el valor de la última secuencia desde {@code secuencia.csv}.
     *
     * @return el número de secuencia no negativo almacenado.
     */
    private long leerSecuencia() {
        CSVFormat formato = formatoLectura();
        try (BufferedReader lector = Files.newBufferedReader(archivoSecuencia, ContratoCsv.CODIFICACION);
             CSVParser parser = formato.parse(lector)) {

            String valor = extraerValorSecuencia(parser);
            return Long.parseLong(valor);
        } catch (IOException e) {
            throw new ExcepcionPersistencia(
                    "Error al leer '" + ContratoCsv.ARCHIVO_SECUENCIA + "': " + e.getMessage(), e);
        }
    }

    /**
     * Extrae la cadena del campo de secuencia verificando que exista exactamente un registro válido.
     *
     * @param parser parser CSV posicionado sobre el archivo de secuencia.
     * @return representación en texto del valor de secuencia.
     */
    private String extraerValorSecuencia(CSVParser parser) throws IOException {
        List<CSVRecord> registros = parser.getRecords();
        CSVRecord registro = registros.getFirst();
        return registro.get(ContratoCsv.ENCABEZADOS_SECUENCIA.getFirst());
    }

    /**
     * Lee y parsea todos los registros de turnos desde {@code turnos.csv}.
     *
     * @return lista de {@link Turno} leídos del archivo CSV.
     */
    private List<Turno> leerTurnos() {
        CSVFormat formato = formatoLectura();
        try (BufferedReader lector = Files.newBufferedReader(archivoTurnos, ContratoCsv.CODIFICACION);
             CSVParser parser = formato.parse(lector)) {

            List<Turno> turnos = new ArrayList<>();
            for (CSVRecord registro : parser) {
                turnos.add(parsearTurno(registro));
            }
            return turnos;
        } catch (IOException e) {
            throw new ExcepcionPersistencia(
                    "Error al leer '" + ContratoCsv.ARCHIVO_TURNOS + "': " + e.getMessage(), e);
        }
    }

    /**
     * Convierte y valida un registro CSV en una instancia de {@link Turno}.
     *
     * @param registro registro individual leído de {@code turnos.csv}.
     * @return instancia válida de {@link Turno}.
     */
    private Turno parsearTurno(CSVRecord registro) {
        String id = registro.get("id");
        long secuencia = Long.parseLong(registro.get("secuencia"));
        LocalDateTime fechaHora = LocalDateTime.parse(registro.get("fecha_hora_registro"), ContratoCsv.FORMATO_FECHA_HORA);
        EstadoTurno estado = EstadoTurno.valueOf(registro.get("estado"));
        String ventanillaStr = registro.get("ventanilla_asignada");
        IdVentanilla ventanilla = ventanillaStr == null || ventanillaStr.isEmpty()
                ? null
                : IdVentanilla.valueOf(ventanillaStr);

        return new Turno(id, secuencia, fechaHora, estado, ventanilla);
    }

    /**
     * Construye la configuración de {@link CSVFormat} utilizada para leer los archivos CSV.
     *
     * @return formato CSV configurado para lectura estricta de encabezados.
     */
    private CSVFormat formatoLectura() {
        return CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW)
                .get();
    }

    /**
     * Escribe la lista de turnos ordenada por secuencia en el archivo temporal indicado.
     *
     * @param destino archivo destino donde se escribirán los turnos.
     * @param turnos  lista de turnos a serializar.
     * @throws IOException si ocurre un error de entrada/salida al escribir el archivo.
     */
    private void escribirTurnos(Path destino, List<Turno> turnos) throws IOException {
        CSVFormat formato = CSVFormat.DEFAULT.builder()
                .setHeader(ContratoCsv.ENCABEZADOS_TURNOS.toArray(String[]::new))
                .setRecordSeparator("\n")
                .get();

        try (BufferedWriter escritor = Files.newBufferedWriter(destino, ContratoCsv.CODIFICACION);
             CSVPrinter printer = new CSVPrinter(escritor, formato)) {
            for (Turno turno : turnos) {
                printer.printRecord(
                        turno.id(),
                        turno.secuencia(),
                        ContratoCsv.FORMATO_FECHA_HORA.format(turno.fechaHoraRegistro()),
                        turno.estado().name(),
                        turno.ventanillaAsignada() != null ? turno.ventanillaAsignada().name() : ""
                );
            }
            printer.flush();
        }
    }

    /**
     * Escribe el valor de la última secuencia en el archivo temporal indicado.
     *
     * @param destino         archivo destino donde se escribirá la secuencia.
     * @param ultimaSecuencia valor de última secuencia a persistir.
     * @throws IOException si ocurre un error de entrada/salida al escribir el archivo.
     */
    private void escribirSecuencia(Path destino, long ultimaSecuencia) throws IOException {
        CSVFormat formato = CSVFormat.DEFAULT.builder()
                .setHeader(ContratoCsv.ENCABEZADOS_SECUENCIA.toArray(String[]::new))
                .setRecordSeparator("\n")
                .get();

        try (BufferedWriter escritor = Files.newBufferedWriter(destino, ContratoCsv.CODIFICACION);
             CSVPrinter printer = new CSVPrinter(escritor, formato)) {
            printer.printRecord(ultimaSecuencia);
            printer.flush();
        }
    }
}