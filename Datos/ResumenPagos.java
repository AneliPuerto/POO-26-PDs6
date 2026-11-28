package Datos;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Estado de cuenta de una reservación: cuánto cuesta (precio del stand), cuánto lleva pagado
 * y cuánto falta antes de la fecha límite (la vigencia de la reservación).
 * Es un dato calculado, no una tabla: se obtiene sumando los pagos.
 */
public class ResumenPagos {

    public static final String LIQUIDADA = "LIQUIDADA";
    public static final String PENDIENTE = "PENDIENTE";
    public static final String VENCIDA = "VENCIDA";
    public static final String INACTIVA = "INACTIVA";

    private final String reservacionId;
    private final String editorialId;
    private final String editorialNombre;
    private final String standId;
    private final BigDecimal costoTotal;
    private final BigDecimal totalPagado;
    private final LocalDate fechaLimite;
    private final boolean activa;

    public ResumenPagos(String reservacionId, String editorialId, String editorialNombre, String standId,
                        BigDecimal costoTotal, BigDecimal totalPagado, LocalDate fechaLimite, boolean activa) {
        this.reservacionId = reservacionId;
        this.editorialId = editorialId;
        this.editorialNombre = editorialNombre;
        this.standId = standId;
        this.costoTotal = costoTotal;
        this.totalPagado = totalPagado;
        this.fechaLimite = fechaLimite;
        this.activa = activa;
    }

    public String getReservacionId() {
        return reservacionId;
    }

    public String getEditorialId() {
        return editorialId;
    }

    public String getEditorialNombre() {
        return editorialNombre;
    }

    public String getStandId() {
        return standId;
    }

    public BigDecimal getCostoTotal() {
        return costoTotal;
    }

    public BigDecimal getTotalPagado() {
        return totalPagado;
    }

    public LocalDate getFechaLimite() {
        return fechaLimite;
    }

    public boolean isActiva() {
        return activa;
    }

    public BigDecimal getSaldo() {
        return costoTotal.subtract(totalPagado);
    }

    public boolean estaLiquidada() {
        return getSaldo().signum() <= 0;
    }

    /** LIQUIDADA, VENCIDA (pasó la fecha límite con saldo), INACTIVA (reservación cancelada) o PENDIENTE. */
    public String getEstatus(LocalDate hoy) {
        if (estaLiquidada()) {
            return LIQUIDADA;
        }
        if (!activa) {
            return INACTIVA;
        }
        return hoy.isAfter(fechaLimite) ? VENCIDA : PENDIENTE;
    }
}
