package Controlador;

import Excepciones.ErroresSQL;
import Excepciones.FileyException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class InicializadorBD {

    public static void crearTablas(Connection conexion) throws FileyException {
        String sqlStand =
                "CREATE TABLE IF NOT EXISTS stand (" +
                "id VARCHAR(20) PRIMARY KEY, " +
                "m2 DOUBLE, " +
                "precio DOUBLE, " +
                "estado VARCHAR(30))";

        String sqlEditorial =
                "CREATE TABLE IF NOT EXISTS editorial (" +
                "id VARCHAR(20) PRIMARY KEY, " +
                "nombre VARCHAR(100), " +
                "correo VARCHAR(100))";

        String sqlReservacion =
                "CREATE TABLE IF NOT EXISTS reservaciones (" +
                "id VARCHAR(20) PRIMARY KEY, " +
                "stand_id VARCHAR(20), " +
                "editorial_id VARCHAR(20), " +
                "fecha_reserva DATE, " +
                "fecha_vigencia DATE, " +
                "activa BOOLEAN, " +
                "FOREIGN KEY (stand_id) REFERENCES stand(id), " +
                "FOREIGN KEY (editorial_id) REFERENCES editorial(id))";


        String sqlPago =
                "CREATE TABLE IF NOT EXISTS pagos (" +
                "id VARCHAR(20) PRIMARY KEY, " +
                "reservacion_id VARCHAR(20) NOT NULL, " +
                "fecha_pago DATE NOT NULL, " +
                "monto DECIMAL(12,2) NOT NULL CHECK (monto > 0), " +
                "FOREIGN KEY (reservacion_id) REFERENCES reservaciones(id))";

        String sqlIndicePagos = "CREATE INDEX IF NOT EXISTS idx_pagos_fecha ON pagos(fecha_pago)";

        try (Statement statement = conexion.createStatement()) {
            statement.execute(sqlStand);
            statement.execute(sqlEditorial);
            statement.execute(sqlReservacion);
            statement.execute(sqlPago);
            statement.execute(sqlIndicePagos);
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "crear las tablas");
        }
    }

    /** Solo inserta si las tres tablas están vacías */
    public static void insertarDatosIniciales(Connection conexion) throws FileyException {
        if (!estaVacia(conexion, "stand") || !estaVacia(conexion, "editorial")
                || !estaVacia(conexion, "reservaciones")) {
            return;
        }

        String sqlStand =
                "INSERT INTO stand (id, m2, precio, estado) VALUES " +
                "('A-01', 9.0, 13500.00, 'OCUPADO')," +
                "('A-02', 9.0, 13500.00, 'RESERVADO')," +
                "('A-03', 12.0, 18000.00, 'RESERVADO')," +
                "('A-04', 12.0, 18000.00, 'DISPONIBLE')," +
                "('B-01', 18.0, 27000.00, 'OCUPADO')," +
                "('B-02', 18.0, 27000.00, 'RESERVADO')," +
                "('B-03', 24.0, 36000.00, 'BLOQUEADO')," +
                "('B-04', 36.0, 54000.00, 'RESERVADO')";

        String sqlEditorial =
                "INSERT INTO editorial (id, nombre, correo) VALUES " +
                "('E-1', 'Editorial Dante', 'contacto@dante.example')," +
                "('E-2', 'Editorial Universidad ', 'Universidad@Uady.example')," +
                "('E-3', 'Editorial Kamite', 'info@Kamite.example')," +
                "('E-4', 'Editorial El Estudiante', 'El@estudiante.example')";

        String sqlReservaciones =
                "INSERT INTO reservaciones " +
                "(id, stand_id, editorial_id, fecha_reserva, fecha_vigencia, activa) VALUES " +
                "('R-1', 'A-01', 'E-1', '2026-10-31', '2026-11-15', TRUE)," +
                "('R-2', 'A-02', 'E-2', '2026-11-02', '2026-11-17', TRUE)," +
                "('R-3', 'B-01', 'E-3', '2026-11-05', '2026-11-20', TRUE)," +
                "('R-4', 'A-03', 'E-1', '2026-11-11', '2026-11-26', TRUE)," +
                "('R-5', 'B-02', 'E-2', '2026-11-14', '2026-11-29', TRUE)," +
                "('R-6', 'B-04', 'E-4', '2026-11-14', '2026-11-29', TRUE)";

        try (Statement statement = conexion.createStatement()) {
            statement.executeUpdate(sqlStand);
            statement.executeUpdate(sqlEditorial);
            statement.executeUpdate(sqlReservaciones);
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "insertar los datos iniciales");
        }
    }

    /** ¿Ya existe la tabla? Sirve para sembrar los pagos de ejemplo solo la primera vez que se crea la tabla. */
    public static boolean existeTabla(Connection conexion, String tabla) throws FileyException {
        String sql = "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_NAME = ?";
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, tabla.toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "revisar si existe la tabla " + tabla);
        }
    }


    public static void insertarPagosIniciales(Connection conexion) throws FileyException {
        Object[][] pagos = {
                {"P-1",  "R-1", "2026-10-31",  5000.00}, {"P-2",  "R-1", "2026-11-10",  8500.00},   // liquidada
                {"P-3",  "R-2", "2026-11-02",  6000.00}, {"P-4",  "R-2", "2026-11-12",  4000.00},   // vencida
                {"P-5",  "R-3", "2026-11-05", 10000.00},                                            // vencida
                {"P-6",  "R-4", "2026-11-11",  9000.00}, {"P-7",  "R-4", "2026-11-20",  9000.00},   // liquidada
                {"P-8",  "R-5", "2026-11-14",  7000.00}, {"P-9",  "R-5", "2026-11-25",  5000.00},   // pendiente
                {"P-10", "R-6", "2026-11-14", 20000.00}                                             // pendiente
        };
        String sql = "INSERT INTO pagos (id, reservacion_id, fecha_pago, monto) " +
                     "SELECT ?, id, ?, ? FROM reservaciones WHERE id = ?";
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            for (Object[] p : pagos) {
                ps.setString(1, (String) p[0]);
                ps.setObject(2, java.time.LocalDate.parse((String) p[2]));
                ps.setBigDecimal(3, java.math.BigDecimal.valueOf((Double) p[3]));
                ps.setString(4, (String) p[1]);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "insertar los pagos iniciales");
        }
    }

    private static boolean estaVacia(Connection conexion, String tabla) throws FileyException {
      
        try (Statement statement = conexion.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM " + tabla)) {
            rs.next();
            return rs.getInt(1) == 0;
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "revisar la tabla " + tabla);
        }
    }
}
