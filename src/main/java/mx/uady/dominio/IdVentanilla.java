package mx.uady.dominio;

import java.util.Locale;

/**
 * Identificadores fijos de las tres ventanillas lógicas de atención (RN-03).
 */
public enum IdVentanilla {

    /** Ventanilla lógica 01. */
    V01,

    /** Ventanilla lógica 02. */
    V02,

    /** Ventanilla lógica 03. */
    V03;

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
