package mx.uady.dominio;

import java.util.List;
import java.util.Locale;

/**
 * Identificadores fijos de las tres ventanillas lógicas de atención (RN-03)
 * con prioridad de asignación automática {@code V01 > V02 > V03}.
 */
public enum IdVentanilla {

    /** Ventanilla lógica 01 (máxima prioridad de asignación). */
    V01,

    /** Ventanilla lógica 02 (segunda prioridad de asignación). */
    V02,

    /** Ventanilla lógica 03 (tercera prioridad de asignación). */
    V03;

    private static final List<IdVentanilla> ORDEN_PRIORIDAD = List.of(V01, V02, V03);

    /**
     * Devuelve los identificadores de ventanilla en el orden estricto de prioridad
     * de asignación automática ({@code V01}, luego {@code V02} y por último {@code V03}).
     *
     * @return lista inmutable con las ventanillas ordenadas por prioridad.
     */
    public static List<IdVentanilla> ordenPrioridad() {
        return ORDEN_PRIORIDAD;
    }

    /**
     * Convierte una cadena de texto en un {@link IdVentanilla} válido.
     *
     * @param codigo texto con el identificador (por ejemplo, {@code "V01"}).
     * @return identificador de ventanilla correspondiente.
     * @throws ExcepcionDominio si el texto es nulo, vacío o no corresponde a V01, V02 o V03.
     */
    public static IdVentanilla desdeTexto(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new ExcepcionDominio("El identificador de ventanilla no puede estar vacío.");
        }
        String normalizado = codigo.strip().toUpperCase(Locale.ROOT);
        for (IdVentanilla id : values()) {
            if (id.name().equals(normalizado)) {
                return id;
            }
        }
        throw new ExcepcionDominio(
                "Ventanilla inválida: '" + codigo.strip() + "'. Solo existen V01, V02 y V03.");
    }
}
