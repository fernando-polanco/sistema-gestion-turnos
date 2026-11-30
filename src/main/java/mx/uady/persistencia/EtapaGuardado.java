package mx.uady.persistencia;

/**
 * Etapas críticas del proceso de guardado atómico de los archivos CSV.
 *
 * <p>Permite observar o simular interrupciones controladas durante pruebas de
 * atomicidad y recuperación (CV-09, RD-02).</p>
 */
public enum EtapaGuardado {

    /** Antes de generar los archivos temporales en el directorio de datos. */
    ANTES_DE_ESCRIBIR_TEMPORALES,

    /** Después de escribir los archivos temporales y antes de crear respaldos o aplicar cambios. */
    DESPUES_DE_ESCRIBIR_TEMPORALES,

    /** Después de reemplazar {@code turnos.csv} y antes de reemplazar {@code secuencia.csv}. */
    DESPUES_DE_APLICAR_TURNOS,

    /** Después de reemplazar ambos archivos CSV y antes de limpiar respaldos temporales. */
    DESPUES_DE_APLICAR_SECUENCIA
}