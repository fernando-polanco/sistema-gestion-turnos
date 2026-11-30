# Sistema de Gestión de Turnos Universitarios

## Construcción de Software

### Integrantes del equipo
- Basto Chavarría Joel Humberto
- Basulto Camara José Luis
- Osorno Herrera José Alberto
- Polanco Casares Fernando

## Requisitos del entorno
- JDK 21
- Apache Maven 3.9+

## Estructura por capas
- `mx.uady.dominio`: Modelo inmutable, reglas FIFO, estados y motor de ventanillas `V01`–`V03` (sin JavaFX ni I/O).
- `mx.uady.aplicacion`: Capa de casos de uso y servicios.
- `mx.uady.persistencia`: Capa de almacenamiento local.
- `mx.uady.interfaz`: Capa de presentación JavaFX.

Más detalles en [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

## Ejecutar pruebas automatizadas (JUnit 6 + Maven Surefire)
```bash
mvn test
```
