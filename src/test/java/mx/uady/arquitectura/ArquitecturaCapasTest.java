package mx.uady.arquitectura;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@DisplayName("Prueba automatizada de arquitectura por capas (SCRUM-57, RNF-M01)")
class ArquitecturaCapasTest {

    private static final Path CLASES_COMPILADAS = Path.of("target", "classes", "mx", "uady");

    @Test
    @DisplayName("La capa de dominio no depende de aplicación, persistencia, interfaz, JavaFX ni E/S")
    void dominioEsCompletamenteIndependiente() throws IOException {
        List<Path> clases = listarClasesEn("dominio");
        assertFalse(clases.isEmpty(), "Debe existir al menos una clase compilada en mx.uady.dominio");

        List<String> prefijosProhibidos = List.of(
                "mx.uady.aplicacion.",
                "mx.uady.persistencia.",
                "mx.uady.interfaz.",
                "javafx.",
                "org.apache.commons.",
                "java.io.",
                "java.nio.",
                "java.net."
        );

        assertSinDependenciasProhibidas("mx.uady.dominio", clases, prefijosProhibidos);
    }

    @Test
    @DisplayName("La capa de persistencia solo depende del dominio, JDK y Apache Commons CSV")
    void persistenciaSoloDependeDeDominio() throws IOException {
        List<Path> clases = listarClasesEn("persistencia");
        assertFalse(clases.isEmpty(), "Debe existir al menos una clase compilada en mx.uady.persistencia");

        List<String> prefijosProhibidos = List.of(
                "mx.uady.aplicacion.",
                "mx.uady.interfaz.",
                "javafx."
        );

        assertSinDependenciasProhibidas("mx.uady.persistencia", clases, prefijosProhibidos);
    }

    @Test
    @DisplayName("La capa de aplicación depende de dominio y persistencia, sin interfaz, JavaFX ni Commons CSV")
    void aplicacionNoDependeDeInterfazNiDetallesCsv() throws IOException {
        List<Path> clases = listarClasesEn("aplicacion");
        assertFalse(clases.isEmpty(), "Debe existir al menos una clase compilada en mx.uady.aplicacion");

        List<String> prefijosProhibidos = List.of(
                "mx.uady.interfaz.",
                "javafx.",
                "org.apache.commons.",
                "java.nio.file."
        );

        assertSinDependenciasProhibidas("mx.uady.aplicacion", clases, prefijosProhibidos);
    }

    @Test
    @DisplayName("La capa de interfaz no depende directamente de persistencia ni de Commons CSV")
    void interfazNoDependeDePersistencia() throws IOException {
        List<Path> clases = listarClasesEn("interfaz");
        if (clases.isEmpty()) {
            return;
        }

        List<String> prefijosProhibidos = List.of(
                "mx.uady.persistencia.",
                "org.apache.commons."
        );

        assertSinDependenciasProhibidas("mx.uady.interfaz", clases, prefijosProhibidos);
    }

    private static List<Path> listarClasesEn(String capa) throws IOException {
        Path directorioCapa = CLASES_COMPILADAS.resolve(capa);
        if (!Files.exists(directorioCapa)) {
            return List.of();
        }
        try (Stream<Path> flujo = Files.walk(directorioCapa)) {
            return flujo
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".class"))
                    .toList();
        }
    }

    private static void assertSinDependenciasProhibidas(
            String nombreCapa,
            List<Path> clases,
            List<String> prefijosProhibidos
    ) throws IOException {
        for (Path archivoClase : clases) {
            Set<String> referencias = extraerClasesReferenciadas(archivoClase);
            for (String referencia : referencias) {
                for (String prohibido : prefijosProhibidos) {
                    assertFalse(
                            referencia.startsWith(prohibido),
                            () -> "Violación de arquitectura en " + nombreCapa + " ("
                                    + archivoClase.getFileName() + "): referencia prohibida a '"
                                    + referencia + "'."
                    );
                }
            }
        }
    }

    /**
     * Lee las entradas {@code CONSTANT_Class} del constant pool de un archivo {@code .class}
     * según la especificación JVM, detectando toda referencia de compilación sin librerías externas.
     */
    private static Set<String> extraerClasesReferenciadas(Path archivoClase) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(archivoClase)))) {
            int magic = in.readInt();
            assertEquals(0xCAFEBABE, magic, "Archivo .class inválido: " + archivoClase);

            in.readUnsignedShort(); // minor_version
            in.readUnsignedShort(); // major_version
            int constantPoolCount = in.readUnsignedShort();

            Map<Integer, String> utf8PorIndice = new HashMap<>();
            Set<Integer> indicesDeClase = new HashSet<>();

            for (int i = 1; i < constantPoolCount; i++) {
                int tag = in.readUnsignedByte();
                switch (tag) {
                    case 1 -> utf8PorIndice.put(i, in.readUTF()); // CONSTANT_Utf8
                    case 3, 4 -> in.skipBytes(4);                // Integer, Float
                    case 5, 6 -> {                               // Long, Double (ocupan 2 slots)
                        in.skipBytes(8);
                        i++;
                    }
                    case 7 -> indicesDeClase.add(in.readUnsignedShort()); // CONSTANT_Class
                    case 8, 16, 19, 20 -> in.skipBytes(2);                // String, MethodType, Module, Package
                    case 9, 10, 11, 12, 17, 18 -> in.skipBytes(4);        // Field/Method/InterfaceMethod/NameAndType/Dynamic
                    case 15 -> in.skipBytes(3);                           // MethodHandle
                    default -> throw new IOException("Tag desconocido en constant pool: " + tag);
                }
            }

            Set<String> clasesReferenciadas = new HashSet<>();
            for (int indiceNombre : indicesDeClase) {
                String nombreInterno = utf8PorIndice.get(indiceNombre);
                if (nombreInterno != null) {
                    String limpio = nombreInterno.replace('/', '.');
                    while (limpio.startsWith("[")) {
                        limpio = limpio.substring(1);
                    }
                    if (limpio.startsWith("L") && limpio.endsWith(";")) {
                        limpio = limpio.substring(1, limpio.length() - 1);
                    }
                    clasesReferenciadas.add(limpio);
                }
            }
            return clasesReferenciadas;
        }
    }
}
