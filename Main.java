import Controlador.ConexionBD;
import Controlador.InicializadorBD;
import Controlador.Read;
import Excepciones.FileyException;
import Vista.VistaConsola;
import Vista.VistaFILEY;

import javax.swing.*;
import java.awt.GraphicsEnvironment;
import java.sql.Connection;
import java.sql.SQLException;


public class Main {
    public static void main(String[] args) {

        try (Connection conexion = ConexionBD.conectar()) {
            System.out.println("Estado: conexion exitosa (H2) -> " + conexion.getMetaData().getURL()); 
            boolean pagosNuevos = !InicializadorBD.existeTabla(conexion, "PAGOS");
            InicializadorBD.crearTablas(conexion);
            InicializadorBD.insertarDatosIniciales(conexion); // solo al crear la tabla 
            if (pagosNuevos) {
                InicializadorBD.insertarPagosIniciales(conexion); // abonos de ejemplo, solo al crear la tabla. 
            }
            System.out.println("Estado: base de datos lista (stand, editorial, reservaciones, pagos)");
        } catch (SQLException | FileyException e) {
            if (GraphicsEnvironment.isHeadless()) {
                System.err.println("No se pudo iniciar la base de datos: " + e.getMessage());
            } else {
                JOptionPane.showMessageDialog(null, e.getMessage(),
                        "No se pudo iniciar la base de datos", JOptionPane.ERROR_MESSAGE);
            }
            return;
        }

        VistaConsola vista = new VistaConsola(new Read());
        vista.demostrar();
        vista.demostrarCumplimientoReservaciones(); // reservaciones saldadas y saldos pendientes

        boolean sinVentana = args.length > 0 && "--sin-ventana".equals(args[0]);
        if (sinVentana || GraphicsEnvironment.isHeadless()) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            VistaFILEY ventana = new VistaFILEY();
            ventana.setVisible(true);
        });
    }
}
