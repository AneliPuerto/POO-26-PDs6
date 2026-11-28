package Excepciones;

import java.sql.SQLException;

/*Errores técnicos de JDBC/H2 (SQLException) a excepciones propia, con un mensaje que el usuario sí puede entender.*/
public final class ErroresSQL {

    private ErroresSQL() {
    }

    public static FileyException traducir(SQLException e, String contexto) {
        switch (e.getErrorCode()) {
            case 23505: // llave primaria duplicada
                return new RegistroDuplicadoException("Ya existe un registro con ese ID.", e);
            case 23503: 
                return new ReglaNegocioException(
                        "No se puede eliminar: hay reservaciones o pagos que dependen de este registro.", e);
            case 23506: 
                return new ReglaNegocioException(
                        "El stand, la editorial o la reservación indicados no existen.", e);
            case 23513: // falla un CHECK (ej. monto del pago <= 0)
                return new ReglaNegocioException("Un valor no cumple la restricción de la base de datos "
                        + "(por ejemplo, el monto debe ser mayor que cero).", e);
            case 23502: // NOT NULL
                return new ReglaNegocioException("Falta un dato obligatorio.", e);
            case 22003: // número fuera del rango de la columna
                return new ReglaNegocioException("Un número excede el valor máximo permitido.", e);
            case 22001: // texto demasiado largo
                return new ReglaNegocioException("Alguno de los textos excede la longitud permitida.", e);
            default:
                return new FileyException("Error de base de datos al " + contexto + ": " + e.getMessage(), e);
        }
    }
}
