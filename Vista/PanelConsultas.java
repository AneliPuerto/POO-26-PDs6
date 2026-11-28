package Vista;

import Controlador.Read;
import Datos.ResumenPagos;
import Excepciones.FileyException;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/*las tres tablas:*/
class PanelConsultas extends JPanel implements Refrescable {

    private final Read controlador;
    private final DefaultTableModel modeloStands = nuevoModelo("Stand", "m²", "Precio", "Estado", "Editorial", "Vigencia hasta");
    private final DefaultTableModel modeloEditoriales = nuevoModelo("ID", "Editorial", "Nº de stands", "Stands reservados");
    private final DefaultTableModel modeloPagos = nuevoModelo("Reservación", "Editorial", "Stand", "Costo total",
            "Pagado", "Saldo", "Fecha límite", "Estatus");

    PanelConsultas(Read controlador) {
        super(new GridLayout(3, 1, 8, 8));
        this.controlador = controlador;
        setBorder(new EmptyBorder(10, 10, 10, 10));
        add(envolver("Stands y su editorial (reservación activa)", modeloStands));
        add(envolver("Editoriales y sus stands", modeloEditoriales));
        add(envolver("Estado de pagos por reservación (costo total, abonos y saldo)", modeloPagos));
    }

    
    public void refrescar() {
        try {
            llenar(modeloStands, controlador.listarStandsConEditorial());
            llenar(modeloEditoriales, controlador.listarEditorialesConStands());
            llenarPagos(controlador.resumenPagosDeReservaciones());
        } catch (FileyException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "No se pudo leer la información",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void llenarPagos(List<ResumenPagos> resumenes) {
        modeloPagos.setRowCount(0);
        LocalDate hoy = LocalDate.now();
        for (ResumenPagos r : resumenes) {
            modeloPagos.addRow(new String[]{
                    r.getReservacionId(), r.getEditorialNombre(), r.getStandId(),
                    dinero(r.getCostoTotal()), dinero(r.getTotalPagado()), dinero(r.getSaldo()),
                    r.getFechaLimite().toString(), r.getEstatus(hoy)});
        }
    }

    static String dinero(java.math.BigDecimal cantidad) {
        return String.format(Locale.US, "$%,.2f", cantidad);
    }

    private static DefaultTableModel nuevoModelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int fila, int columna) {
                return false;
            }
        };
    }

    private static JScrollPane envolver(String titulo, DefaultTableModel modelo) {
        JTable tabla = new JTable(modelo);
        tabla.setRowHeight(24);
        tabla.setAutoCreateRowSorter(true);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createTitledBorder(titulo));
        return scroll;
    }

    private static void llenar(DefaultTableModel modelo, List<String[]> filas) {
        modelo.setRowCount(0);
        for (String[] fila : filas) {
            modelo.addRow(fila);
        }
    }
}
