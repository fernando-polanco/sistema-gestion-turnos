package mx.uady.persistencia;

import mx.uady.dominio.EstadoTurno;
import mx.uady.dominio.ExcepcionDominio;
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
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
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
        if (directorioDatos == null) {
            throw new ExcepcionPersistencia("El directorio de datos CSV no puede ser nulo.");
        }
        if (interceptorGuardado == null) {
            throw new ExcepcionPersistencia("El interceptor de guardado no puede ser nulo.");
        }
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
        if (!Files.isDirectory(directorioDatos)) {
            throw new ExcepcionPersistencia(
                    "La ruta configurada para persistencia no es un directorio válido: " + directorioDatos);
        }

        boolean existeTurnos = Files.exists(archivoTurnos);
        boolean existeSecuencia = Files.exists(archivoSecuencia);

        if (!existeTurnos && !existeSecuencia) {
            return EstadoPersistido.vacio();
        }
        if (!existeTurnos) {
            throw new ExcepcionPersistencia(
                    "Falta el archivo '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' aunque existe '" + ContratoCsv.ARCHIVO_SECUENCIA
                            + "'. No se sobrescribirán los datos existentes.");
        }
        if (!existeSecuencia) {
            throw new ExcepcionPersistencia(
                    "Falta el archivo '" + ContratoCsv.ARCHIVO_SECUENCIA
                            + "' aunque existe '" + ContratoCsv.ARCHIVO_TURNOS
                            + "'. No se sobrescribirán los datos existentes.");
        }

        validarArchivoLegible(archivoTurnos, ContratoCsv.ARCHIVO_TURNOS);
        validarArchivoLegible(archivoSecuencia, ContratoCsv.ARCHIVO_SECUENCIA);

        long ultimaSecuencia = leerSecuencia();
        List<Turno> turnos = leerTurnos();

        try {
            GestorTurnos.reconstruir(turnos, ultimaSecuencia);
        } catch (ExcepcionDominio e) {
            throw new ExcepcionPersistencia(
                    "Los archivos CSV contienen datos inconsistentes: " + e.getMessage(), e);
        }

        return new EstadoPersistido(turnos, ultimaSecuencia);
    }

    /**
     * Verifica que la ruta indicada corresponda a un archivo regular y tenga permisos de lectura.
     *
     * @param archivo       ruta del archivo a validar.
     * @param nombreArchivo nombre lógico del archivo para mensajes de error.
     */
    private void validarArchivoLegible(Path archivo, String nombreArchivo) {
        if (!Files.isRegularFile(archivo)) {
            throw new ExcepcionPersistencia(
                    "La ruta '" + nombreArchivo + "' no corresponde a un archivo regular válido.");
        }
        if (!Files.isReadable(archivo)) {
            throw new ExcepcionPersistencia(
                    "No se tienen permisos de lectura sobre el archivo '" + nombreArchivo + "'.");
        }
    }

    /**
     * Crea el directorio de datos si no existe y valida que las rutas destino no sean directorios.
     */
    private void prepararDirectorioYDestinos() {
        try {
            if (Files.exists(directorioDatos) && !Files.isDirectory(directorioDatos)) {
                throw new ExcepcionPersistencia(
                        "La ruta de almacenamiento no es un directorio válido: " + directorioDatos);
            }
            Files.createDirectories(directorioDatos);
            if (Files.exists(archivoTurnos) && Files.isDirectory(archivoTurnos)) {
                throw new ExcepcionPersistencia(
                        "No se puede escribir '" + ContratoCsv.ARCHIVO_TURNOS + "' porque es un directorio.");
            }
            if (Files.exists(archivoSecuencia) && Files.isDirectory(archivoSecuencia)) {
                throw new ExcepcionPersistencia(
                        "No se puede escribir '" + ContratoCsv.ARCHIVO_SECUENCIA + "' porque es un directorio.");
            }
        } catch (IOException e) {
            throw new ExcepcionPersistencia(
                    "No se pudo preparar el directorio de persistencia '" + directorioDatos + "': "
                            + e.getMessage(), e);
        }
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

            validarEncabezados(
                    parser.getHeaderNames(),
                    ContratoCsv.ENCABEZADOS_SECUENCIA,
                    ContratoCsv.ARCHIVO_SECUENCIA
            );

            String valor = extraerValorSecuencia(parser);
            return parsearEnteroNoNegativo(
                    valor,
                    "El valor de 'ultima_secuencia' en '" + ContratoCsv.ARCHIVO_SECUENCIA + "' es inválido"
            );
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException e) {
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
        if (registros.isEmpty()) {
            throw new ExcepcionPersistencia(
                    "El archivo '" + ContratoCsv.ARCHIVO_SECUENCIA
                            + "' no contiene ningún registro de secuencia.");
        }
        if (registros.size() > 1) {
            throw new ExcepcionPersistencia(
                    "El archivo '" + ContratoCsv.ARCHIVO_SECUENCIA
                            + "' debe contener exactamente un registro, pero contiene " + registros.size() + ".");
        }

        CSVRecord registro = registros.getFirst();
        if (!registro.isConsistent() || registro.size() != ContratoCsv.ENCABEZADOS_SECUENCIA.size()) {
            throw new ExcepcionPersistencia(
                    "El registro en '" + ContratoCsv.ARCHIVO_SECUENCIA
                            + "' tiene un número inválido de columnas.");
        }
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

            validarEncabezados(
                    parser.getHeaderNames(),
                    ContratoCsv.ENCABEZADOS_TURNOS,
                    ContratoCsv.ARCHIVO_TURNOS
            );

            List<Turno> turnos = new ArrayList<>();
            for (CSVRecord registro : parser) {
                turnos.add(parsearTurno(registro));
            }
            return turnos;
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException e) {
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
        long numeroRegistro = registro.getRecordNumber();
        if (!registro.isConsistent() || registro.size() != ContratoCsv.ENCABEZADOS_TURNOS.size()) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' tiene " + registro.size() + " columnas; se esperaban "
                            + ContratoCsv.ENCABEZADOS_TURNOS.size() + ".");
        }

        String id = validarId(registro.get("id"), numeroRegistro);
        long secuencia = parsearSecuenciaPositiva(registro.get("secuencia"), numeroRegistro);
        LocalDateTime fechaHora = parsearFechaHora(registro.get("fecha_hora_registro"), numeroRegistro);
        EstadoTurno estado = parsearEstado(registro.get("estado"), numeroRegistro);
        IdVentanilla ventanilla = parsearVentanilla(registro.get("ventanilla_asignada"), numeroRegistro);

        try {
            return new Turno(id, secuencia, fechaHora, estado, ventanilla);
        } catch (ExcepcionDominio e) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' viola las invariantes del turno: " + e.getMessage(), e);
        }
    }

    /**
     * Valida que el identificador del turno no sea nulo, vacío, contenga espacios extremos ni caracteres de control.
     *
     * @param id             identificador leído del CSV.
     * @param numeroRegistro número de registro en {@code turnos.csv} para contextualizar errores.
     * @return identificador validado.
     */
    private String validarId(String id, long numeroRegistro) {
        if (id == null || id.isBlank() || !id.equals(id.strip())
                || id.indexOf('\n') >= 0 || id.indexOf('\r') >= 0 || id.indexOf('\0') >= 0) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' tiene un identificador inválido: '" + id + "'.");
        }
        return id;
    }

    /**
     * Parsea y valida que el número de secuencia del turno sea un entero positivo mayor que cero.
     *
     * @param valor          cadena numérica de secuencia.
     * @param numeroRegistro número de registro en {@code turnos.csv}.
     * @return valor de secuencia positivo.
     */
    private long parsearSecuenciaPositiva(String valor, long numeroRegistro) {
        long secuencia = parsearEnteroNoNegativo(
                valor,
                "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                        + "' tiene una secuencia inválida"
        );
        if (secuencia <= 0) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' debe tener una secuencia mayor que cero (valor: " + secuencia + ").");
        }
        return secuencia;
    }

    /**
     * Parsea una cadena de dígitos ASCII como un entero {@code long} no negativo.
     *
     * @param valor       cadena a parsear.
     * @param prefijoError prefijo descriptivo para el mensaje de excepción.
     * @return valor {@code long} parseado.
     */
    private long parsearEnteroNoNegativo(String valor, String prefijoError) {
        if (valor == null || valor.isEmpty() || !sonDigitosAscii(valor)) {
            throw new ExcepcionPersistencia(prefijoError + ": '" + valor + "'.");
        }
        try {
            return Long.parseLong(valor);
        } catch (NumberFormatException e) {
            throw new ExcepcionPersistencia(prefijoError + ": '" + valor + "'.", e);
        }
    }

    /**
     * Comprueba si todos los caracteres de la cadena son dígitos ASCII entre {@code '0'} y {@code '9'}.
     *
     * @param valor cadena a evaluar.
     * @return {@code true} si la cadena contiene únicamente dígitos ASCII; {@code false} en caso contrario.
     */
    private boolean sonDigitosAscii(String valor) {
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    /**
     * Parsea y valida la fecha y hora de registro conforme al formato definido en {@link ContratoCsv}.
     *
     * @param valor          representación textual de la fecha y hora.
     * @param numeroRegistro número de registro en {@code turnos.csv}.
     * @return instancia {@link LocalDateTime} resultante.
     */
    private LocalDateTime parsearFechaHora(String valor, long numeroRegistro) {
        if (valor == null || valor.isBlank() || !valor.equals(valor.strip())) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' tiene una fecha/hora vacía o malformada: '" + valor + "'.");
        }
        try {
            return LocalDateTime.parse(valor, ContratoCsv.FORMATO_FECHA_HORA);
        } catch (DateTimeParseException e) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' tiene una fecha/hora inválida: '" + valor + "'.", e);
        }
    }

    /**
     * Parsea el nombre del estado del turno hacia el enum {@link EstadoTurno}.
     *
     * @param valor          nombre del estado leído del CSV.
     * @param numeroRegistro número de registro en {@code turnos.csv}.
     * @return valor correspondiente de {@link EstadoTurno}.
     */
    private EstadoTurno parsearEstado(String valor, long numeroRegistro) {
        if (valor == null || valor.isEmpty()) {
            throw new ExcepcionPersistencia(
                    "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                            + "' tiene el estado vacío.");
        }
        for (EstadoTurno estado : EstadoTurno.values()) {
            if (estado.name().equals(valor)) {
                return estado;
            }
        }
        throw new ExcepcionPersistencia(
                "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                        + "' tiene un estado desconocido: '" + valor + "'.");
    }

    /**
     * Parsea la ventanilla asignada desde su representación textual, devolviendo {@code null} si está vacía.
     *
     * @param valor          nombre de la ventanilla leído del CSV.
     * @param numeroRegistro número de registro en {@code turnos.csv}.
     * @return instancia de {@link IdVentanilla} o {@code null} si no hay ventanilla asignada.
     */
    private IdVentanilla parsearVentanilla(String valor, long numeroRegistro) {
        if (valor == null || valor.isEmpty()) {
            return null;
        }
        for (IdVentanilla id : IdVentanilla.values()) {
            if (id.name().equals(valor)) {
                return id;
            }
        }
        throw new ExcepcionPersistencia(
                "Registro #" + numeroRegistro + " en '" + ContratoCsv.ARCHIVO_TURNOS
                        + "' tiene una ventanilla inválida: '" + valor + "'.");
    }

    /**
     * Verifica que los encabezados leídos coincidan exactamente con los encabezados esperados del contrato.
     *
     * @param encabezadosLeidos   lista de encabezados obtenidos del parser CSV.
     * @param encabezadosEsperados lista de encabezados requeridos.
     * @param nombreArchivo        nombre del archivo CSV para mensajes de error.
     */
    private void validarEncabezados(
            List<String> encabezadosLeidos,
            List<String> encabezadosEsperados,
            String nombreArchivo
    ) {
        if (encabezadosLeidos == null || encabezadosLeidos.isEmpty()) {
            throw new ExcepcionPersistencia(
                    "El archivo '" + nombreArchivo + "' está vacío o carece de encabezados CSV.");
        }
        if (!encabezadosLeidos.equals(encabezadosEsperados)) {
            throw new ExcepcionPersistencia(
                    "Los encabezados de '" + nombreArchivo + "' no cumplen el contrato esperado. "
                            + "Esperados: " + encabezadosEsperados + ", encontrados: " + encabezadosLeidos + ".");
        }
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