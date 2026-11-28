package Vista;

import Controlador.Read;
import Datos.Editorial;
import Datos.Pago;
import Datos.Reservacion;
import Datos.ResumenPagos;
import Excepciones.FileyException;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* CRUD de pagos con tres listas: todos, de un mes específico y de una reservación de una editorial.
 */
class PanelPagos extends PanelCrud {

    private static final String MODO_TODOS = "Todos los pagos";
    private static final String MODO_MES = "Pagos de un mes";
    private static final String MODO_RESERVACION = "Pagos de una reservación";

    /** Elemento de las listas desplegables de reservaciones; id == null significa "todas las de la editorial". */
    private static class OpcionReservacion {
        final String id;
        final String texto;

        OpcionReservacion(String id, String texto) {
            this.id = id;
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    private final Read controlador;

    // formulario
    private final JTextField txtId = new JTextField(12);
    private final JComboBox<OpcionReservacion> cmbReservacion = new JComboBox<>();
    private final JTextField txtFecha = new JTextField(12);
    private final JTextField txtMonto = new JTextField(12);
    private final JLabel lblEstadoCuenta = new JLabel(" ");

    // filtros de la lista
    private final JComboBox<String> cmbModo = new JComboBox<>(new String[]{MODO_TODOS, MODO_MES, MODO_RESERVACION});
    private final JTextField txtMes = new JTextField(YearMonth.now().toString(), 8);
    private final JComboBox<Editorial> cmbFiltroEditorial = new JComboBox<>();
    private final JComboBox<OpcionReservacion> cmbFiltroReservacion = new JComboBox<>();
    private final JLabel lblTotalLista = new JLabel(" ");

    private final Map<String, Reservacion> reservacionesPorId = new HashMap<>();
    private final Map<String, String> editorialesPorId = new HashMap<>();
    private boolean cargando = false; // evita reaccionar a los cambios hechos al rellenar las listas

    PanelPagos(Read controlador) {
        super(new String[]{"ID", "Reservación", "Editorial", "Stand", "Fecha de pago", "Monto"});
        this.controlador = controlador;

        agregarCampo("ID:", txtId);
        agregarCampo("Reservación:", cmbReservacion);
        agregarCampo("Fecha de pago (AAAA-MM-DD):", txtFecha);
        agregarCampo("Monto del abono:", txtMonto);
        agregarCampo("Estado de cuenta:", lblEstadoCuenta);

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        filtros.add(new JLabel("Ver:"));
        filtros.add(cmbModo);
        filtros.add(new JLabel("Mes (AAAA-MM):"));
        filtros.add(txtMes);
        filtros.add(new JLabel("Editorial:"));
        filtros.add(cmbFiltroEditorial);
        filtros.add(new JLabel("Reservación:"));
        filtros.add(cmbFiltroReservacion);
        JButton btnFiltrar = new JButton("Aplicar");
        filtros.add(btnFiltrar);
        agregarFiltro(filtros);
        agregarFiltro(lblTotalLista);

        cmbModo.addActionListener(e -> {
            actualizarControlesFiltro();
            refrescar();
        });
        btnFiltrar.addActionListener(e -> refrescar());
        cmbFiltroEditorial.addActionListener(e -> {
            if (!cargando) {
                llenarFiltroReservaciones();
            }
        });
        cmbReservacion.addActionListener(e -> {
            if (!cargando) {
                actualizarEstadoCuenta();
            }
        });
        actualizarControlesFiltro();
    }

    // ---------- listas desplegables ----------
    @Override
    protected void recargarOpciones() throws FileyException {
        cargando = true;
        try {
            Object reservacionPrevia = cmbReservacion.getSelectedItem();
            Object editorialPrevia = cmbFiltroEditorial.getSelectedItem();
            Object filtroPrevio = cmbFiltroReservacion.getSelectedItem();

            editorialesPorId.clear();
            cmbFiltroEditorial.removeAllItems();
            for (Editorial e : controlador.listarEditoriales()) {
                editorialesPorId.put(e.getId(), e.getNombre().trim());
                cmbFiltroEditorial.addItem(e);
            }

            reservacionesPorId.clear();
            cmbReservacion.removeAllItems();
            for (Reservacion r : controlador.listarReservaciones()) {
                reservacionesPorId.put(r.getId(), r);
                cmbReservacion.addItem(opcion(r));
            }

            if (reservacionPrevia instanceof OpcionReservacion) {
                seleccionar(cmbReservacion, ((OpcionReservacion) reservacionPrevia).id);
            }
            if (editorialPrevia instanceof Editorial) {
                for (int i = 0; i < cmbFiltroEditorial.getItemCount(); i++) {
                    if (cmbFiltroEditorial.getItemAt(i).getId().equals(((Editorial) editorialPrevia).getId())) {
                        cmbFiltroEditorial.setSelectedIndex(i);
                    }
                }
            }
            llenarFiltroReservaciones();
            if (filtroPrevio instanceof OpcionReservacion) {
                seleccionar(cmbFiltroReservacion, ((OpcionReservacion) filtroPrevio).id);
            }
        } finally {
            cargando = false;
        }
    }

    private OpcionReservacion opcion(Reservacion r) {
        return new OpcionReservacion(r.getId(), r.getId() + " · " + editorialesPorId.get(r.getEditorialId())
                + " · stand " + r.getStandId());
    }

    /** El filtro de reservaciones solo muestra las de la editorial elegida (más la opción "todas"). */
    private void llenarFiltroReservaciones() {
        Object elegida = cmbFiltroEditorial.getSelectedItem();
        cmbFiltroReservacion.removeAllItems();
        if (!(elegida instanceof Editorial)) {
            return;
        }
        cmbFiltroReservacion.addItem(new OpcionReservacion(null, "(todas las de la editorial)"));
        for (Reservacion r : reservacionesPorId.values()) {
            if (r.getEditorialId().equals(((Editorial) elegida).getId())) {
                cmbFiltroReservacion.addItem(opcion(r));
            }
        }
    }

    private void actualizarControlesFiltro() {
        Object modo = cmbModo.getSelectedItem();
        txtMes.setEnabled(MODO_MES.equals(modo));
        cmbFiltroEditorial.setEnabled(MODO_RESERVACION.equals(modo));
        cmbFiltroReservacion.setEnabled(MODO_RESERVACION.equals(modo));
    }

    private static void seleccionar(JComboBox<OpcionReservacion> combo, String id) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            String actual = combo.getItemAt(i).id;
            if (actual == null ? id == null : actual.equals(id)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    // ---------- lectura ----------
    @Override
    protected List<Object[]> cargarFilas() throws FileyException {
        List<Pago> pagos;
        Object modo = cmbModo.getSelectedItem();
        if (MODO_MES.equals(modo)) {
            pagos = controlador.listarPagosPorMes(txtMes.getText());
        } else if (MODO_RESERVACION.equals(modo)) {
            pagos = pagosDeLaReservacionFiltrada();
        } else {
            pagos = controlador.listarPagos();
        }

        List<Object[]> filas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Pago p : pagos) {
            Reservacion r = reservacionesPorId.get(p.getReservacionId());
            filas.add(new Object[]{p.getId(), p.getReservacionId(),
                    r == null ? "—" : editorialesPorId.get(r.getEditorialId()),
                    r == null ? "—" : r.getStandId(),
                    String.valueOf(p.getFechaPago()), p.getMonto().toPlainString()});
            total = total.add(p.getMonto());
        }
        lblTotalLista.setText("   " + pagos.size() + " pago(s) en la lista · suma: " + PanelConsultas.dinero(total));
        actualizarEstadoCuenta();
        return filas;
    }

    private List<Pago> pagosDeLaReservacionFiltrada() throws FileyException {
        Object editorial = cmbFiltroEditorial.getSelectedItem();
        Object reservacion = cmbFiltroReservacion.getSelectedItem();
        if (!(editorial instanceof Editorial) || !(reservacion instanceof OpcionReservacion)) {
            return new ArrayList<>();
        }
        String id = ((OpcionReservacion) reservacion).id;
        return id == null
                ? controlador.listarPagosPorEditorial(((Editorial) editorial).getId())
                : controlador.listarPagosPorReservacion(id);
    }

    private void actualizarEstadoCuenta() {
        Object elegida = cmbReservacion.getSelectedItem();
        if (!(elegida instanceof OpcionReservacion)) {
            lblEstadoCuenta.setText(" ");
            return;
        }
        try {
            ResumenPagos r = controlador.resumenPagosDeReservacion(((OpcionReservacion) elegida).id);
            lblEstadoCuenta.setText("Costo total " + PanelConsultas.dinero(r.getCostoTotal())
                    + "  ·  Pagado " + PanelConsultas.dinero(r.getTotalPagado())
                    + "  ·  Saldo " + PanelConsultas.dinero(r.getSaldo())
                    + "  ·  Fecha límite " + r.getFechaLimite()
                    + "  ·  " + r.getEstatus(LocalDate.now()));
        } catch (FileyException e) {
            lblEstadoCuenta.setText(e.getMessage());
        }
    }

    // ---------- escritura ----------
    @Override
    protected void accionCrear() throws FileyException {
        controlador.crearPago(txtId.getText(), reservacionElegida(), txtFecha.getText(), txtMonto.getText());
    }

    @Override
    protected void accionActualizar() throws FileyException {
        controlador.actualizarPago(txtId.getText(), reservacionElegida(), txtFecha.getText(), txtMonto.getText());
    }

    @Override
    protected void accionEliminar() throws FileyException {
        controlador.eliminarPago(txtId.getText());
    }

    @Override
    protected void llenarFormulario(int fila) {
        txtId.setText(celda(fila, 0));
        seleccionar(cmbReservacion, celda(fila, 1));
        txtFecha.setText(celda(fila, 4));
        txtMonto.setText(celda(fila, 5));
    }

    @Override
    protected void limpiarFormulario() {
        try {
            txtId.setText(controlador.siguienteIdPago()); // sugerencia: P-11, P-12...
        } catch (FileyException e) {
            txtId.setText("");
        }
        if (cmbReservacion.getItemCount() > 0) {
            cmbReservacion.setSelectedIndex(0);
        }
        txtFecha.setText(LocalDate.now().toString());
        txtMonto.setText("");
    }

    private String reservacionElegida() {
        Object r = cmbReservacion.getSelectedItem();
        return r == null ? "" : ((OpcionReservacion) r).id;
    }
}
