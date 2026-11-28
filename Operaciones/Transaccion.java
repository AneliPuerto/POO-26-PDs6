package Operaciones;

import Excepciones.ErroresSQL;
import Excepciones.FileyException;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Ejecuta varias sentencias como una sola unidad: o se guardan todas (commit) o ninguna (rollback).
 * La comparten ReservacionOperaciones y PagoOperaciones (antes estaba dentro de la primera).
 */
final class Transaccion {

    /** Un bloque de trabajo SQL que se ejecuta dentro de la transacción. */
    interface Trabajo {
        void hacer() throws SQLException, FileyException;
    }

    private Transaccion() {
    }

    static void ejecutar(Connection conexion, String contexto, Trabajo trabajo) throws FileyException {
        try {
            conexion.setAutoCommit(false);
            try {
                trabajo.hacer();
                conexion.commit();
            } catch (SQLException | FileyException e) {
                conexion.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, contexto);
        } finally {
            try {
                conexion.setAutoCommit(true);
            } catch (SQLException ignorada) {
                // la conexión se cierra 
            }
        }
    }
}
