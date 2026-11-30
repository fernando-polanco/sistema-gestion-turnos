package mx.uady.persistencia;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Contrato de almacenamiento local en archivos CSV para el Sistema de Gestión de Turnos (SGT).
 */
public final class ContratoCsv {

    /** Carpeta por defecto en la raíz del proyecto donde se almacenan los archivos CSV. */
    public static final Path DIRECTORIO_POR_DEFECTO = Path.of("datos");

    /** Nombre del archivo CSV que almacena los turnos y sus asignaciones vigentes. */
    public static final String ARCHIVO_TURNOS = "turnos.csv";

    /** Nombre del archivo CSV que almacena el último número secuencial emitido. */
    public static final String ARCHIVO_SECUENCIA = "secuencia.csv";

    /** Codificación de caracteres obligatoria para lectura y escritura. */
    public static final Charset CODIFICACION = StandardCharsets.UTF_8;

    /** Formato ISO-8601 sin zona horaria para la fecha y hora de registro. */
    public static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /** Encabezados exactos y ordenados del archivo {@code turnos.csv}. */
    public static final List<String> ENCABEZADOS_TURNOS = List.of(
            "id",
            "secuencia",
            "fecha_hora_registro",
            "estado",
            "ventanilla_asignada"
    );

    /** Encabezados exactos del archivo {@code secuencia.csv}. */
    public static final List<String> ENCABEZADOS_SECUENCIA = List.of("ultima_secuencia");

    private ContratoCsv() {
    }
}