package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;

import java.time.LocalDate;
import java.util.Map;

import static pe.edu.ulima.is2.viajes.reportes.Comprobante.formatearMonto;

/**
 * Genera el texto del comprobante de pago (boleta o factura) de una reserva.
 * La parte que cambia según el tipo está en las subclases de {@link Comprobante}.
 */
public class GeneradorComprobante {

    static final String LINEA_DOBLE = "========================================\n";
    static final String LINEA_SIMPLE = "----------------------------------------\n";
    static final String RUC_AGENCIA = "20123456789";

    // cada tipo de comprobante lleva su propio correlativo
    private final Map<String, Comprobante> tiposDeComprobante = Map.of(
            "BOLETA", new Boleta(),
            "FACTURA", new Factura());

    public String generar(Reserva reserva, String tipo, String ruc, String razonSocial, String direccion,
                          boolean conDetalle, LocalDate fechaEmision) {
        double total = reserva.getMontoTotal().doubleValue();
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalStateException("No se emite comprobante de una reserva cancelada");
        }
        Comprobante comprobante = tiposDeComprobante.get(tipo);
        if (comprobante == null) {
            throw new IllegalArgumentException("Tipo de comprobante desconocido: " + tipo);
        }
        comprobante.validar(ruc, razonSocial);

        String texto = cabecera(comprobante.titulo(), comprobante.siguienteCorrelativo(), fechaEmision);
        texto += comprobante.datosDelCliente(reserva, ruc, razonSocial, direccion, total);
        texto += LINEA_SIMPLE;
        if (conDetalle) {
            texto += detallePaquete(reserva);
        }
        texto += comprobante.totales(reserva, total);
        texto += pie(reserva.getCliente().getCategoria());
        return texto;
    }

    private String cabecera(String tituloComprobante, int correlativo, LocalDate fechaEmision) {
        String cabecera = LINEA_DOBLE;
        cabecera += "       AGENCIA DE VIAJES ULIMA TOURS\n";
        cabecera += "            RUC " + RUC_AGENCIA + "\n";
        cabecera += LINEA_DOBLE;
        cabecera += tituloComprobante + String.format("%06d", correlativo) + "\n";
        cabecera += "Fecha de emision: " + formatearFecha(fechaEmision) + "\n";
        return cabecera;
    }

    private String detallePaquete(Reserva reserva) {
        PaqueteTuristico paquete = reserva.getPaquete();
        String detalle = "Paquete: " + paquete.getCodigo() + " - " + paquete.getDestino() + "\n";
        detalle += "Salida: " + formatearFecha(paquete.getFechaSalida()) + " (" + paquete.getDuracionDias()
                + " dias)\n";
        detalle += "Pasajeros: " + reserva.getPasajeros() + " x S/ "
                + formatearMonto(paquete.getPrecioPorPersona().doubleValue()) + "\n";
        if (reserva.isSeguroCancelacion()) {
            detalle += "Incluye seguro de cancelacion\n";
        }
        detalle += LINEA_SIMPLE;
        return detalle;
    }

    private String pie(CategoriaCliente categoria) {
        String pie = LINEA_DOBLE;
        if (categoria == CategoriaCliente.VIP) {
            pie += "Gracias por ser cliente VIP!\n";
        } else if (categoria == CategoriaCliente.FRECUENTE) {
            pie += "Gracias por viajar nuevamente con nosotros\n";
        } else {
            pie += "Gracias por su preferencia\n";
        }
        return pie;
    }

    private String formatearFecha(LocalDate fecha) {
        return (fecha.getDayOfMonth() < 10 ? "0" : "") + fecha.getDayOfMonth() + "/"
                + (fecha.getMonthValue() < 10 ? "0" : "") + fecha.getMonthValue() + "/" + fecha.getYear();
    }
}
