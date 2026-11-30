package mx.uady.persistencia;

import mx.uady.dominio.Turno;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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