package Vista;

import Controlador.Read;
import Datos.Editorial;
import Datos.Pago;
import Datos.Reservacion;
import Datos.ResumenPagos;
import Datos.Stand;
import Excepciones.FileyException;
import Excepciones.RegistroNoEncontradoException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


public class VistaConsola {

    private static final String STAND = "S-DEMO";
    private static final String EDITORIAL = "E-DEMO";
    private static final String RESERVACION = "R-DEMO";
    private static final String PAGO_1 = "P-DEMO-1";
    private static final String PAGO_2 = "P-DEMO-2";

    private final Read controlador;

    public VistaConsola(Read controlador) {
        this.controlador = controlador;
    }

    public void demostrar() {
        LocalDate hoy = LocalDate.now();
        try {
            titulo("1. LECTURA (READ) DE LAS CUATRO ENTIDADES");
            mostrarEntidades();
            mostrarListasDePagos();

            titulo("2. CRUD DE CADA ENTIDAD (registros temporales DEMO)");
            limpiarDemo(); // por si una ejecución anterior se interrumpió
            try {
                crudStand();
                crudEditorial();
                crudReservacion(hoy);
                crudPagos(hoy);
                erroresDePagos(hoy);
            } finally {
                limpiarDemo();
            }
            System.out.println("\nRegistros DEMO eliminados: la base de datos quedó como estaba.");
        } catch (FileyException e) {
            System.out.println("\n[" + e.getClass().getSimpleName() + "] " + e.getMessage());
        }
    }


    // ====================== CUMPLIMIENTO DE RESERVACIONES (simulado, sin UI) ======================

    private static final String[] DEMO_STANDS = {"S-CUM-1", "S-CUM-2", "S-CUM-3", "S-CUM-4"};
    private static final String[] DEMO_EDITORIALES = {"E-CUM-A", "E-CUM-B"};
    private static final String[] DEMO_RESERVACIONES = {"R-CUM-1", "R-CUM-2", "R-CUM-3", "R-CUM-4"};
    private static final String[] DEMO_PAGOS = {"P-CUM-1", "P-CUM-2", "P-CUM-3", "P-CUM-4"};

    /**
     * Tarea 1 (editoriales con reservación saldada) y Tarea 2 (saldos pendientes).
     * Primero consulta los datos reales de la base y luego crea casos DEMO (con fecha límite y pagos incompletos)
     * para comprobar que las dos consultas existen y responden bien. Al final borra lo que creó.
     */
    public void demostrarCumplimientoReservaciones() {
        LocalDate hoy = LocalDate.now();
        try {
            titulo("3. CUMPLIMIENTO DE RESERVACIONES (fecha límite = vigencia)");
            subtitulo("Datos actuales de la base de datos (hoy = " + hoy + ")");
            mostrarSaldadasYPendientes();

            limpiarCumplimiento(); // por si una ejecución anterior se interrumpió
            try {
                crearCasosDeCumplimiento(hoy);
                titulo("3.1 CASOS DEMO: una editorial con dos reservaciones y pagos sin cubrir");
                mostrarSaldadasYPendientes();
                verificarCumplimiento();
            } finally {
                limpiarCumplimiento();
            }
            System.out.println("\nRegistros DEMO de cumplimiento eliminados: la base de datos quedó como estaba.");
        } catch (FileyException e) {
            System.out.println("\n[" + e.getClass().getSimpleName() + "] " + e.getMessage());
        }
    }

    private void mostrarSaldadasYPendientes() throws FileyException {
        LocalDate hoy = LocalDate.now();
        List<ResumenPagos> todas = controlador.resumenPagosDeReservaciones();

        subtitulo("TAREA 1  Editoriales que ya cumplieron (reservación saldada)");
        System.out.println("    Ruta: Read.listarReservacionesSaldadas() -> PagoOperaciones.reservacionesSaldadas()");
        System.out.println("          -> SQL une Reservacion + Stand (precio) + Editorial y suma los Pago de cada reservación;");
        System.out.println("          -> ResumenPagos.estaLiquidada() (pagado >= precio del stand).");
        Map<String, List<ResumenPagos>> porEditorial = new LinkedHashMap<>();
        for (ResumenPagos r : controlador.listarReservacionesSaldadas()) {
            porEditorial.computeIfAbsent(r.getEditorialId(), k -> new java.util.ArrayList<>()).add(r);
        }
        if (porEditorial.isEmpty()) {
            System.out.println("    (ninguna editorial tiene una reservación saldada)");
        }
        for (Map.Entry<String, List<ResumenPagos>> e : porEditorial.entrySet()) {
            List<ResumenPagos> saldadas = e.getValue();
            int total = 0;
            for (ResumenPagos r : todas) {
                if (r.getEditorialId().equals(e.getKey())) {
                    total++;
                }
            }
            System.out.printf("    %-8s %-26s %d de %d reservación(es) saldada(s)%n", e.getKey(),
                    saldadas.get(0).getEditorialNombre(), saldadas.size(), total);
            for (ResumenPagos r : saldadas) {
                System.out.printf(Locale.US, "        saldada: %-8s stand %-8s costo %12s  pagado %12s  límite %s%n",
                        r.getReservacionId(), r.getStandId(), dinero(r.getCostoTotal()),
                        dinero(r.getTotalPagado()), r.getFechaLimite());
            }
            for (ResumenPagos r : todas) {
                if (r.getEditorialId().equals(e.getKey()) && !r.estaLiquidada()) {
                    System.out.printf(Locale.US, "        no saldada: %-8s (%s, saldo %s)%n", r.getReservacionId(),
                            r.getEstatus(hoy), dinero(r.getSaldo()));
                }
            }
        }

        subtitulo("TAREA 2  Saldos pendientes por reservación");
        System.out.println("    Ruta: Read.listarSaldosPendientes() -> PagoOperaciones.saldosPendientes() -> ResumenPagos.getSaldo()");
        List<ResumenPagos> pendientes = controlador.listarSaldosPendientes();
        if (pendientes.isEmpty()) {
            System.out.println("    (no hay saldos pendientes)");
            return;
        }
        imprimirResumenes(pendientes);
        BigDecimal suma = BigDecimal.ZERO;
        for (ResumenPagos r : pendientes) {
            suma = suma.add(r.getSaldo());
        }
        System.out.printf(Locale.US, "    %d reservación(es) con saldo, total por cobrar %s%n", pendientes.size(), dinero(suma));
    }

    /** Dos editoriales: A con una reservación saldada y otra vencida; B con una a tiempo y otra vencida sin pagos. */
    private void crearCasosDeCumplimiento(LocalDate hoy) throws FileyException {
        controlador.crearStand(DEMO_STANDS[0], "9", "10000", "DISPONIBLE");
        controlador.crearStand(DEMO_STANDS[1], "12", "20000", "DISPONIBLE");
        controlador.crearStand(DEMO_STANDS[2], "10", "15000", "DISPONIBLE");
        controlador.crearStand(DEMO_STANDS[3], "6", "8000", "DISPONIBLE");
        controlador.crearEditorial(DEMO_EDITORIALES[0], "Editorial Demo Norte", "norte@demo.example");
        controlador.crearEditorial(DEMO_EDITORIALES[1], "Editorial Demo Sur", "sur@demo.example");

        // Editorial Norte: R-CUM-1 saldada a tiempo; R-CUM-2 con abono parcial y fecha límite ya pasada
        controlador.crearReservacion(DEMO_RESERVACIONES[0], DEMO_STANDS[0], DEMO_EDITORIALES[0],
                hoy.minusDays(30).toString(), hoy.minusDays(10).toString(), true);
        controlador.crearReservacion(DEMO_RESERVACIONES[1], DEMO_STANDS[1], DEMO_EDITORIALES[0],
                hoy.minusDays(30).toString(), hoy.minusDays(5).toString(), true);
        // Editorial Sur: R-CUM-3 a tiempo con abono parcial; R-CUM-4 vencida sin ningún pago
        controlador.crearReservacion(DEMO_RESERVACIONES[2], DEMO_STANDS[2], DEMO_EDITORIALES[1],
                hoy.minusDays(3).toString(), hoy.plusDays(10).toString(), true);
        controlador.crearReservacion(DEMO_RESERVACIONES[3], DEMO_STANDS[3], DEMO_EDITORIALES[1],
                hoy.minusDays(20).toString(), hoy.minusDays(2).toString(), true);

        controlador.crearPago("P-CUM-1", DEMO_RESERVACIONES[0], hoy.minusDays(28).toString(), "4000");
        controlador.crearPago("P-CUM-2", DEMO_RESERVACIONES[0], hoy.minusDays(15).toString(), "6000");
        controlador.crearPago("P-CUM-3", DEMO_RESERVACIONES[1], hoy.minusDays(20).toString(), "5000");
        controlador.crearPago("P-CUM-4", DEMO_RESERVACIONES[2], hoy.minusDays(1).toString(), "6000");
        System.out.println("  Creados: 4 stands, 2 editoriales, 4 reservaciones y 4 pagos DEMO.");
    }

    /** Comprueba (sin UI) que las consultas devuelven justo lo esperado para los casos DEMO. */
    private void verificarCumplimiento() throws FileyException {
        subtitulo("VERIFICACIÓN de los casos DEMO");
        List<ResumenPagos> saldadas = controlador.listarReservacionesSaldadas();
        List<ResumenPagos> pendientes = controlador.listarSaldosPendientes();

        comprobar("R-CUM-1 (Norte) aparece como saldada", contiene(saldadas, "R-CUM-1"));
        comprobar("R-CUM-2 (misma editorial, abono parcial) NO aparece como saldada", !contiene(saldadas, "R-CUM-2"));
        comprobar("R-CUM-3 y R-CUM-4 (Sur) NO aparecen como saldadas",
                !contiene(saldadas, "R-CUM-3") && !contiene(saldadas, "R-CUM-4"));
        comprobar("R-CUM-1 no aparece en saldos pendientes", !contiene(pendientes, "R-CUM-1"));
        comprobar("R-CUM-2: pagado $5,000.00 y saldo $15,000.00", tiene(pendientes, "R-CUM-2", "5000.00", "15000.00"));
        comprobar("R-CUM-3: pagado $6,000.00 y saldo $9,000.00", tiene(pendientes, "R-CUM-3", "6000.00", "9000.00"));
        comprobar("R-CUM-4: pagado $0.00 y saldo $8,000.00 (sin ningún pago)", tiene(pendientes, "R-CUM-4", "0.00", "8000.00"));

        LocalDate hoy = LocalDate.now();
        comprobar("estatus: R-CUM-2 y R-CUM-4 VENCIDA, R-CUM-3 PENDIENTE",
                estatus(pendientes, "R-CUM-2", hoy).equals(ResumenPagos.VENCIDA)
                        && estatus(pendientes, "R-CUM-4", hoy).equals(ResumenPagos.VENCIDA)
                        && estatus(pendientes, "R-CUM-3", hoy).equals(ResumenPagos.PENDIENTE));
    }

    private static boolean contiene(List<ResumenPagos> lista, String reservacionId) {
        for (ResumenPagos r : lista) {
            if (r.getReservacionId().equals(reservacionId)) {
                return true;
            }
        }
        return false;
    }

    private static boolean tiene(List<ResumenPagos> lista, String reservacionId, String pagado, String saldo) {
        for (ResumenPagos r : lista) {
            if (r.getReservacionId().equals(reservacionId)) {
                return r.getTotalPagado().compareTo(new BigDecimal(pagado)) == 0
                        && r.getSaldo().compareTo(new BigDecimal(saldo)) == 0;
            }
        }
        return false;
    }

    private static String estatus(List<ResumenPagos> lista, String reservacionId, LocalDate hoy) {
        for (ResumenPagos r : lista) {
            if (r.getReservacionId().equals(reservacionId)) {
                return r.getEstatus(hoy);
            }
        }
        return "(no está en la lista)";
    }

    private static void comprobar(String descripcion, boolean ok) {
        System.out.println("  " + (ok ? "OK    " : "FALLO ") + descripcion);
    }

    private void limpiarCumplimiento() {
        for (String id : DEMO_PAGOS) {
            quietamente(() -> controlador.eliminarPago(id));
        }
        for (String id : DEMO_RESERVACIONES) {
            quietamente(() -> controlador.eliminarReservacion(id));
        }
        for (String id : DEMO_EDITORIALES) {
            quietamente(() -> controlador.eliminarEditorial(id));
        }
        for (String id : DEMO_STANDS) {
            quietamente(() -> controlador.eliminarStand(id));
        }
    }

    private void mostrarEntidades() throws FileyException {
        subtitulo("Stands");
        for (Stand s : controlador.listarStands()) {
            System.out.printf(Locale.US, "  %-6s %5.1f m2  %s  %s%n", s.getId(), s.getM2(),
                    dinero(s.getPrecio()), s.getEstado());
        }
        subtitulo("Editoriales");
        for (Editorial e : controlador.listarEditoriales()) {
            System.out.printf("  %-5s %-26s %s%n", e.getId(), e.getNombre().trim(), e.getCorreo());
        }
        subtitulo("Reservaciones");
        for (Reservacion r : controlador.listarReservaciones()) {
            System.out.printf("  %-5s stand %-5s editorial %-4s reserva %s  límite %s  %s%n", r.getId(),
                    r.getStandId(), r.getEditorialId(), r.getFechaReserva(), r.getFechaVigencia(),
                    r.isActiva() ? "activa" : "inactiva");
        }
        subtitulo("Pagos");
        imprimirPagos(controlador.listarPagos());
        subtitulo("Estado de pagos por reservación (costo total = precio del stand)");
        imprimirResumenes(controlador.resumenPagosDeReservaciones());
    }

    private void mostrarListasDePagos() throws FileyException {
        subtitulo("Lista de pagos realizados en un mes específico: 2026-11");
        imprimirPagos(controlador.listarPagosPorMes("2026-11"));
        subtitulo("Lista de pagos realizados en un mes específico: 2026-10");
        imprimirPagos(controlador.listarPagosPorMes("2026-10"));
        subtitulo("Lista de pagos de una reservación de una editorial: R-2 (Editorial Universidad)");
        imprimirPagos(controlador.listarPagosPorReservacion("R-2"));
        subtitulo("Pagos de todas las reservaciones de una editorial: E-1 (Editorial Dante)");
        imprimirPagos(controlador.listarPagosPorEditorial("E-1"));
    }

    private void crudStand() throws FileyException {
        subtitulo("STAND  create / read / update");
        controlador.crearStand(STAND, "10", "20000", "DISPONIBLE");
        System.out.println("  CREATE  stand " + STAND + " (10 m2, $20,000.00)");
        System.out.println("  READ    " + describir(buscarStand(STAND)));
        controlador.actualizarStand(STAND, "12", "20000", "DISPONIBLE");
        System.out.println("  UPDATE  m2 -> 12: " + describir(buscarStand(STAND)));
    }

    private void crudEditorial() throws FileyException {
        subtitulo("EDITORIAL  create / read / update");
        controlador.crearEditorial(EDITORIAL, "Editorial Demo", "demo@demo.example");
        System.out.println("  CREATE  editorial " + EDITORIAL);
        controlador.actualizarEditorial(EDITORIAL, "Editorial Demo Actualizada", "demo@demo.example");
        for (Editorial e : controlador.listarEditoriales()) {
            if (e.getId().equals(EDITORIAL)) {
                System.out.println("  READ/UPDATE  " + e + "  <" + e.getCorreo() + ">");
            }
        }
    }

    private void crudReservacion(LocalDate hoy) throws FileyException {
        subtitulo("RESERVACIÓN  create / read / update");
        // fecha límite = vigencia: 5 días a partir de hoy
        controlador.crearReservacion(RESERVACION, STAND, EDITORIAL, hoy.minusDays(10).toString(),
                hoy.plusDays(5).toString(), true);
        System.out.println("  CREATE  reservación " + RESERVACION + " (stand " + STAND + ", editorial " + EDITORIAL
                + ", límite " + hoy.plusDays(5) + ")");
        controlador.actualizarReservacion(RESERVACION, STAND, EDITORIAL, hoy.minusDays(10).toString(),
                hoy.plusDays(7).toString(), true);
        for (Reservacion r : controlador.listarReservaciones()) {
            if (r.getId().equals(RESERVACION)) {
                System.out.println("  READ/UPDATE  límite ampliado a " + r.getFechaVigencia());
            }
        }
    }

    private void crudPagos(LocalDate hoy) throws FileyException {
        subtitulo("PAGOS  create / read / update / delete");
        controlador.crearPago(PAGO_1, RESERVACION, hoy.minusDays(3).toString(), "5000");
        controlador.crearPago(PAGO_2, RESERVACION, hoy.toString(), "7500.50");
        System.out.println("  CREATE  " + PAGO_1 + " ($5,000.00) y " + PAGO_2 + " ($7,500.50)");
        imprimirResumenes(java.util.Collections.singletonList(controlador.resumenPagosDeReservacion(RESERVACION)));

        controlador.actualizarPago(PAGO_2, RESERVACION, hoy.toString(), "8000.00");
        System.out.println("  UPDATE  " + PAGO_2 + " monto -> $8,000.00");

        System.out.println("  READ    pagos de la reservación " + RESERVACION + ":");
        imprimirPagos(controlador.listarPagosPorReservacion(RESERVACION));
        System.out.println("  READ    pagos del mes " + YearMonth.from(hoy) + " (incluye los DEMO):");
        imprimirPagos(controlador.listarPagosPorMes(YearMonth.from(hoy).toString()));

        controlador.eliminarPago(PAGO_1);
        System.out.println("  DELETE  " + PAGO_1 + "; quedan:");
        imprimirPagos(controlador.listarPagosPorReservacion(RESERVACION));
        imprimirResumenes(java.util.Collections.singletonList(controlador.resumenPagosDeReservacion(RESERVACION)));
    }

    private void erroresDePagos(LocalDate hoy) {
        subtitulo("PAGOS  errores que el sistema detecta (cada uno con su excepción)");
        // el saldo de R-DEMO es $20,000 - $8,000 = $12,000
        intentar("abono que excede el saldo ($12,000.01)",
                () -> controlador.crearPago("P-DEMO-3", RESERVACION, hoy.toString(), "12000.01"));
        intentar("monto cero", () -> controlador.crearPago("P-DEMO-3", RESERVACION, hoy.toString(), "0"));
        intentar("monto con tres decimales", () -> controlador.crearPago("P-DEMO-3", RESERVACION, hoy.toString(), "10.555"));
        intentar("pago después de la fecha límite",
                () -> controlador.crearPago("P-DEMO-3", RESERVACION, hoy.plusDays(8).toString(), "100"));
        intentar("pago con fecha futura",
                () -> controlador.crearPago("P-DEMO-3", RESERVACION, hoy.plusDays(1).toString(), "100"));
        intentar("pago anterior a la fecha de reserva",
                () -> controlador.crearPago("P-DEMO-3", RESERVACION, hoy.minusDays(11).toString(), "100"));
        intentar("reservación inexistente", () -> controlador.crearPago("P-DEMO-3", "R-999", hoy.toString(), "100"));
        intentar("ID de pago repetido", () -> controlador.crearPago(PAGO_2, RESERVACION, hoy.toString(), "100"));
        intentar("pago inexistente", () -> controlador.eliminarPago("P-999"));
        intentar("mes con formato inválido", () -> controlador.listarPagosPorMes("noviembre"));
        intentar("eliminar una reservación que ya tiene pagos", () -> controlador.eliminarReservacion(RESERVACION));
        intentar("cambiar el precio de un stand con pagos", () -> controlador.actualizarStand(STAND, "12", "99999", "RESERVADO"));
        intentar("cambiar la editorial de una reservación con pagos",
                () -> controlador.actualizarReservacion(RESERVACION, STAND, "E-1", hoy.minusDays(10).toString(),
                        hoy.plusDays(7).toString(), true));
    }

    private interface Intento {
        void hacer() throws FileyException;
    }

    private void intentar(String descripcion, Intento intento) {
        try {
            intento.hacer();
            System.out.println("  !! SE ESPERABA UN ERROR y no ocurrió: " + descripcion);
        } catch (FileyException e) {
            System.out.printf("  %-52s -> %s: %s%n", descripcion, e.getClass().getSimpleName(), e.getMessage());
        }
    }

    private void limpiarDemo() {
        quietamente(() -> controlador.eliminarPago(PAGO_1));
        quietamente(() -> controlador.eliminarPago(PAGO_2));
        quietamente(() -> controlador.eliminarReservacion(RESERVACION));
        quietamente(() -> controlador.eliminarEditorial(EDITORIAL));
        quietamente(() -> controlador.eliminarStand(STAND));
    }

    private void quietamente(Intento intento) {
        try {
            intento.hacer();
        } catch (RegistroNoEncontradoException ignorada) {
            // no existía: nada que borrar
        } catch (FileyException e) {
            System.out.println("  (limpieza) " + e.getMessage());
        }
    }

    private Stand buscarStand(String id) throws FileyException {
        for (Stand s : controlador.listarStands()) {
            if (s.getId().equals(id)) {
                return s;
            }
        }
        throw new RegistroNoEncontradoException("No existe el stand " + id + ".");
    }

    private static String describir(Stand s) {
        return String.format(Locale.US, "%s %.1f m2 %s %s", s.getId(), s.getM2(), dinero(s.getPrecio()), s.getEstado());
    }

    private static void imprimirPagos(List<Pago> pagos) {
        if (pagos.isEmpty()) {
            System.out.println("    (sin pagos)");
            return;
        }
        java.math.BigDecimal total = java.math.BigDecimal.ZERO;
        for (Pago p : pagos) {
            System.out.printf(Locale.US, "    %-9s reservación %-7s %s  %12s%n", p.getId(), p.getReservacionId(),
                    p.getFechaPago(), dinero(p.getMonto()));
            total = total.add(p.getMonto());
        }
        System.out.printf(Locale.US, "    %d pago(s), suma %s%n", pagos.size(), dinero(total));
    }

    private static void imprimirResumenes(List<ResumenPagos> resumenes) {
        LocalDate hoy = LocalDate.now();
        System.out.printf("    %-8s %-26s %-6s %12s %12s %12s  %-11s %s%n", "Reserv.", "Editorial", "Stand",
                "Costo", "Pagado", "Saldo", "Límite", "Estatus");
        for (ResumenPagos r : resumenes) {
            System.out.printf(Locale.US, "    %-8s %-26s %-6s %12s %12s %12s  %-11s %s%n", r.getReservacionId(),
                    r.getEditorialNombre(), r.getStandId(), dinero(r.getCostoTotal()), dinero(r.getTotalPagado()),
                    dinero(r.getSaldo()), r.getFechaLimite(), r.getEstatus(hoy));
        }
    }

    private static String dinero(Number cantidad) {
        return cantidad instanceof java.math.BigDecimal
                ? String.format(Locale.US, "$%,.2f", (java.math.BigDecimal) cantidad)
                : String.format(Locale.US, "$%,.2f", cantidad.doubleValue());
    }

    private static void titulo(String texto) {
        System.out.println("\n==============================================================================");
        System.out.println(" " + texto);
        System.out.println("==============================================================================");
    }

    private static void subtitulo(String texto) {
        System.out.println("\n-- " + texto);
    }
}
