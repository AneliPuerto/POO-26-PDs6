Modificaciones para el PD7:
La consulta es Read.listarReservacionesSaldadas(), que llama a PagoOperaciones.reservacionesSaldadas().
Intervienen Editorial, Reservacion, Stand y Pago.
El metodo ResumenPagos junta todo, y su método estaLiquidada() indica si lo pagado cubre el costo.
La consulta es Read.listarSaldosPendientes(), que llama a PagoOperaciones.saldosPendientes().
Muestra costo, pagado, saldo y estatus de las reservaciones activas con saldo.
En el main esta el metodo demostrarCumplimientoReservaciones() el cual  realiza la reservaciones saldadas y saldos  pendientes.