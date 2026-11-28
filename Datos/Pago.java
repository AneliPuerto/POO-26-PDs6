package Datos;

import java.math.BigDecimal;
import java.time.LocalDate;


public class Pago {

    private String id;
    private String reservacionId;
    private LocalDate fechaPago;
    private BigDecimal monto;

    public Pago(String id, String reservacionId, LocalDate fechaPago, BigDecimal monto) {
        this.id = id;
        this.reservacionId = reservacionId;
        this.fechaPago = fechaPago;
        this.monto = monto;
    }

    public String getId() {
        return id;
    }

    public String getReservacionId() {
        return reservacionId;
    }

    public LocalDate getFechaPago() {
        return fechaPago;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public String toString() {
        return id + " - " + reservacionId + " - " + fechaPago + " - $" + monto;
    }
}
