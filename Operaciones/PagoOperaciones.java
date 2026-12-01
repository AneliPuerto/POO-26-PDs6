package Operaciones;

import Datos.Pago;
import Datos.Reservacion;
import Datos.ResumenPagos;
import Datos.Stand;
import Excepciones.ErroresSQL;
import Excepciones.FileyException;
import Excepciones.RegistroNoEncontradoException;
import Excepciones.ReglaNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PagoOperaciones {

    private static final String COLUMNAS = "id, reservacion_id, fecha_pago, monto";

    private final Connection conexion;

    public PagoOperaciones(Connection conexion) {
        this.conexion = conexion;
    }

    // ---------- CREATE ----------
    public void crear(Pago p) throws FileyException {
        Transaccion.ejecutar(conexion, "registrar el pago", () -> {
            validar(p, "");
            String sql = "INSERT INTO pagos (id, reservacion_id, fecha_pago, monto) VALUES (?, ?, ?, ?)";
            try (PreparedStatement ps = conexion.prepareStatement(sql)) {
                ps.setString(1, p.getId());
                ps.setString(2, p.getReservacionId());
                ps.setObject(3, p.getFechaPago());
                ps.setBigDecimal(4, p.getMonto());
                ps.executeUpdate();
            }
        });
    }

    // READ 
    public List<Pago> leerTodos() throws FileyException {
        return consultarLista("SELECT " + COLUMNAS + " FROM pagos ORDER BY fecha_pago, id",
                "leer los pagos");
    }

    /** Lista de pagos realizados en un mes específico (de enero a diciembre de cualquier año). */
    public List<Pago> leerPorMes(YearMonth mes) throws FileyException {
        // rango [primer día del mes, primer día del mes siguiente): aprovecha el índice de fecha_pago
        String sql = "SELECT " + COLUMNAS + " FROM pagos WHERE fecha_pago >= ? AND fecha_pago < ? "
                   + "ORDER BY fecha_pago, id";
        return consultarLista(sql, "leer los pagos del mes " + mes,
                mes.atDay(1), mes.plusMonths(1).atDay(1));
    }

    /*Lista de pagos realizados para una reservación en específico. */
    public List<Pago> leerPorReservacion(String reservacionId) throws FileyException {
        new ReservacionOperaciones(conexion).buscarPorId(reservacionId); // distingue "sin pagos" de "no existe"
        String sql = "SELECT " + COLUMNAS + " FROM pagos WHERE reservacion_id = ? ORDER BY fecha_pago, id";
        return consultarLista(sql, "leer los pagos de la reservación", reservacionId);
    }

    /*Resumen de todos los pagos de todas las reservaciones de una editorial. */
    public List<Pago> leerPorEditorial(String editorialId) throws FileyException {
        new EditorialOperaciones(conexion).buscarPorId(editorialId);
        String sql = "SELECT p.id, p.reservacion_id, p.fecha_pago, p.monto FROM pagos p " +
                     "JOIN reservaciones r ON r.id = p.reservacion_id " +
                     "WHERE r.editorial_id = ? ORDER BY p.reservacion_id, p.fecha_pago, p.id";
        return consultarLista(sql, "leer los pagos de la editorial", editorialId);
    }

    public Pago buscarPorId(String id) throws FileyException {
        String sql = "SELECT " + COLUMNAS + " FROM pagos WHERE id = ?";
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return desdeFila(rs);
                }
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "buscar el pago");
        }
        throw new RegistroNoEncontradoException("No existe el pago " + id + ".");
    }

    public String siguienteId() throws FileyException {
        return GeneradorId.siguiente(conexion, "pagos", "P");
    }

    /*Costo total, pagado y saldo de una reservación. */
    public ResumenPagos resumen(String reservacionId) throws FileyException {
        List<ResumenPagos> lista = consultarResumenes(reservacionId);
        if (lista.isEmpty()) {
            throw new RegistroNoEncontradoException("No existe la reservación " + reservacionId + ".");
        }
        return lista.get(0);
    }

    /*Costo total, pagado y saldo de todas las reservaciones. */
    public List<ResumenPagos> resumenTodas() throws FileyException {
        return consultarResumenes(null);
    }

    public List<ResumenPagos> reservacionesSaldadas() throws FileyException {
        List<ResumenPagos> saldadas = new ArrayList<>();
        for (ResumenPagos r : consultarResumenes(null)) {
            if (r.estaLiquidada()) {
                saldadas.add(r);
            }
        }
        saldadas.sort(Comparator.comparing(ResumenPagos::getEditorialId)
                .thenComparing(ResumenPagos::getReservacionId));
        return saldadas;
    }

    /* Reservaciones activas que todavía tienen saldo por pagar (pagado menor al costo).*/
    public List<ResumenPagos> saldosPendientes() throws FileyException {
        List<ResumenPagos> pendientes = new ArrayList<>();
        for (ResumenPagos r : consultarResumenes(null)) {
            if (r.isActiva() && !r.estaLiquidada()) {
                pendientes.add(r);
            }
        }
        pendientes.sort(Comparator.comparing(ResumenPagos::getEditorialId)
                .thenComparing(ResumenPagos::getReservacionId));
        return pendientes;
    }

    // ---------- UPDATE ----------
    public void actualizar(Pago p) throws FileyException {
        buscarPorId(p.getId()); // lanza RegistroNoEncontradoException si no existe
        Transaccion.ejecutar(conexion, "actualizar el pago", () -> {
            validar(p, p.getId());
            String sql = "UPDATE pagos SET reservacion_id = ?, fecha_pago = ?, monto = ? WHERE id = ?";
            try (PreparedStatement ps = conexion.prepareStatement(sql)) {
                ps.setString(1, p.getReservacionId());
                ps.setObject(2, p.getFechaPago());
                ps.setBigDecimal(3, p.getMonto());
                ps.setString(4, p.getId());
                ps.executeUpdate();
            }
        });
    }

    // ---------- DELETE ----------
    public void eliminar(String id) throws FileyException {
        String sql = "DELETE FROM pagos WHERE id = ?";
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, id);
            if (ps.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("No existe el pago " + id + ".");
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "eliminar el pago");
        }
    }

    // ---------- consultas de apoyo para las demás clases de Operaciones ----------
    int contarPorReservacion(String reservacionId) throws FileyException {
        return contar("SELECT COUNT(*) FROM pagos WHERE reservacion_id = ?", reservacionId);
    }

    int contarPorStand(String standId) throws FileyException {
        return contar("SELECT COUNT(*) FROM pagos p JOIN reservaciones r ON r.id = p.reservacion_id " +
                      "WHERE r.stand_id = ?", standId);
    }

    /** ¿Hay pagos de esa reservación que quedarían fuera del rango de fechas [desde, hasta]? */
    boolean hayPagosFueraDeRango(String reservacionId, LocalDate desde, LocalDate hasta) throws FileyException {
        return contar("SELECT COUNT(*) FROM pagos WHERE reservacion_id = ? AND (fecha_pago < ? OR fecha_pago > ?)",
                reservacionId, desde, hasta) > 0;
    }

    // ---------- reglas de negocio ----------

    private void validar(Pago p, String idExcluir) throws FileyException {
        if (p.getMonto().signum() <= 0) {
            throw new ReglaNegocioException("El monto del pago debe ser mayor que cero.");
        }
        Reservacion reservacion = new ReservacionOperaciones(conexion).buscarPorId(p.getReservacionId());
        if (!reservacion.isActiva()) {
            throw new ReglaNegocioException("La reservación " + reservacion.getId()
                    + " está inactiva y no admite pagos.");
        }
        if (p.getFechaPago().isBefore(reservacion.getFechaReserva())) {
            throw new ReglaNegocioException("La fecha de pago no puede ser anterior a la fecha de reserva ("
                    + reservacion.getFechaReserva() + ").");
        }
        if (p.getFechaPago().isAfter(reservacion.getFechaVigencia())) {
            throw new ReglaNegocioException("El pago está fuera de plazo: la fecha límite de la reservación "
                    + reservacion.getId() + " fue el " + reservacion.getFechaVigencia() + ".");
        }

        if (p.getFechaPago().isAfter(LocalDate.now())) {
            throw new ReglaNegocioException("La fecha de pago no puede ser futura: solo se registran pagos ya realizados.");
        }

        BigDecimal costo = costoTotal(reservacion);
        BigDecimal otrosPagos = sumarPagos(reservacion.getId(), idExcluir);
        BigDecimal saldo = costo.subtract(otrosPagos);
        if (p.getMonto().compareTo(saldo) > 0) {
            throw new ReglaNegocioException("El pago excede el saldo pendiente de la reservación "
                    + reservacion.getId() + ": saldo $" + saldo.toPlainString()
                    + ", pago $" + p.getMonto().toPlainString() + ".");
        }
    }

    /** El costo total de una reservación es el precio del stand reservado. */
    private BigDecimal costoTotal(Reservacion reservacion) throws FileyException {
        Stand stand = new StandOperaciones(conexion).buscarPorId(reservacion.getStandId());
        return BigDecimal.valueOf(stand.getPrecio()).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal sumarPagos(String reservacionId, String idExcluir) throws FileyException {
        String sql = "SELECT COALESCE(SUM(monto), 0) FROM pagos WHERE reservacion_id = ? AND id <> ?";
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, reservacionId);
            ps.setString(2, idExcluir);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "sumar los pagos de la reservación");
        }
    }


    private Pago desdeFila(ResultSet rs) throws SQLException {
        return new Pago(
                rs.getString("id"),
                rs.getString("reservacion_id"),
                rs.getObject("fecha_pago", LocalDate.class),
                rs.getBigDecimal("monto"));
    }

    private List<Pago> consultarLista(String sql, String contexto, Object... parametros) throws FileyException {
        List<Pago> pagos = new ArrayList<>();
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            asignar(ps, parametros);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    pagos.add(desdeFila(rs));
                }
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, contexto);
        }
        return pagos;
    }

    private int contar(String sql, Object... parametros) throws FileyException {
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            asignar(ps, parametros);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "contar los pagos");
        }
    }

    private List<ResumenPagos> consultarResumenes(String reservacionId) throws FileyException {
        String sql = "SELECT r.id, r.editorial_id, e.nombre, r.stand_id, s.precio, r.fecha_vigencia, r.activa, " +
                     "COALESCE(SUM(p.monto), 0) AS pagado " +
                     "FROM reservaciones r " +
                     "JOIN stand s ON s.id = r.stand_id " +
                     "JOIN editorial e ON e.id = r.editorial_id " +
                     "LEFT JOIN pagos p ON p.reservacion_id = r.id " +
                     (reservacionId == null ? "" : "WHERE r.id = ? ") +
                     "GROUP BY r.id, r.editorial_id, e.nombre, r.stand_id, s.precio, r.fecha_vigencia, r.activa " +
                     "ORDER BY r.id";
        List<ResumenPagos> resumenes = new ArrayList<>();
        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            if (reservacionId != null) {
                ps.setString(1, reservacionId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resumenes.add(new ResumenPagos(
                            rs.getString("id"),
                            rs.getString("editorial_id"),
                            rs.getString("nombre").trim(),
                            rs.getString("stand_id"),
                            BigDecimal.valueOf(rs.getDouble("precio")).setScale(2, RoundingMode.HALF_UP),
                            rs.getBigDecimal("pagado"),
                            rs.getObject("fecha_vigencia", LocalDate.class),
                            rs.getBoolean("activa")));
                }
            }
        } catch (SQLException e) {
            throw ErroresSQL.traducir(e, "calcular el saldo de las reservaciones");
        }
        return resumenes;
    }

    private static void asignar(PreparedStatement ps, Object[] parametros) throws SQLException {
        for (int i = 0; i < parametros.length; i++) {
            ps.setObject(i + 1, parametros[i]);
        }
    }
}
