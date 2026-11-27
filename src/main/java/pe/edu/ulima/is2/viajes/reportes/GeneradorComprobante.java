package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Genera el texto del comprobante de pago (boleta o factura) de una reserva.
 */
public class GeneradorComprobante {

    static final String LINEA_DOBLE = "========================================\n";
    static final String LINEA_SIMPLE = "----------------------------------------\n";
    static final String RUC_AGENCIA = "20123456789";
    static final double MONTO_MINIMO_PARA_MOSTRAR_DOCUMENTO = 700;
    static final double FACTOR_IGV = 1.18;
    static final int LONGITUD_RUC = 11;
    static final String PREFIJO_RUC_PERSONA_NATURAL = "10";
    static final String PREFIJO_RUC_EMPRESA = "20";

    private int c = 1;  // correlativo de boletas
    private int c2 = 1; // correlativo de facturas

    // Genera el comprobante
    public String generar(Reserva r, String tipo, String ruc, String razonSocial, String direccion,
                          boolean detalle, LocalDate fecha) {
        String s = "";
        // obtener el total
        double t = r.getMontoTotal().doubleValue();
        if (r.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalStateException("No se emite comprobante de una reserva cancelada");
        }
        if (tipo.equals("BOLETA")) {
            s += cabecera("BOLETA DE VENTA ELECTRONICA B001-", c, fecha);
            c++;
            s += "Cliente: " + r.getCliente().getNombres() + "\n";
            // si el monto supera el minimo se debe mostrar el documento del cliente
            if (t > MONTO_MINIMO_PARA_MOSTRAR_DOCUMENTO) {
                s += "Documento: " + r.getCliente().getTipoDocumento() + " "
                        + r.getCliente().getNumeroDocumento() + "\n";
            }
            s += LINEA_SIMPLE;
            if (detalle) {
                s += detallePaquete(r);
            }
            s += "TOTAL: S/ " + formatearMonto(t) + "\n";
        } else if (tipo.equals("FACTURA")) {
            validarDatosFactura(ruc, razonSocial);
            s += cabecera("FACTURA ELECTRONICA F001-", c2, fecha);
            c2++;
            s += "Senor(es): " + razonSocial.trim() + "\n";
            s += "RUC: " + ruc + "\n";
            if (direccion != null && !direccion.trim().isEmpty()) {
                s += "Direccion: " + direccion.trim() + "\n";
            }
            s += LINEA_SIMPLE;
            if (detalle) {
                s += detallePaquete(r);
            }
            s += desgloseImpuestos(r.getPaquete().getTipoDestino(), t);
            s += "TOTAL: S/ " + formatearMonto(t) + "\n";
        } else {
            throw new IllegalArgumentException("Tipo de comprobante desconocido: " + tipo);
        }
        s += pie(r.getCliente().getCategoria());
        return s;
    }

    private void validarDatosFactura(String ruc, String razonSocial) {
        if (ruc == null || ruc.length() != LONGITUD_RUC
                || !(ruc.startsWith(PREFIJO_RUC_PERSONA_NATURAL) || ruc.startsWith(PREFIJO_RUC_EMPRESA))) {
            throw new IllegalArgumentException("RUC invalido");
        }
        if (razonSocial == null || razonSocial.trim().isEmpty()) {
            throw new IllegalArgumentException("La razon social es obligatoria");
        }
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

    // los paquetes internacionales son exportacion de servicios y no pagan IGV
    private String desgloseImpuestos(TipoDestino tipoDestino, double total) {
        if (tipoDestino == TipoDestino.INTERNACIONAL) {
            return "OP. EXONERADA: S/ " + formatearMonto(total) + "\n"
                    + "IGV (18%): S/ " + formatearMonto(0.0) + "\n";
        }
        double baseImponible = total / FACTOR_IGV;
        double igv = total - baseImponible;
        return "OP. GRAVADA: S/ " + formatearMonto(baseImponible) + "\n"
                + "IGV (18%): S/ " + formatearMonto(igv) + "\n";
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

    private String formatearMonto(double monto) {
        return String.format(Locale.US, "%.2f", monto);
    }

    // formato antiguo de comprobante (ya no se usa, pero lo dejamos por si acaso)
    private String formatoAntiguo(Reserva r) {
        String s = "COMPROBANTE\n";
        s += r.getCliente().getNombres() + "\n";
        s += "S/ " + r.getMontoTotal() + "\n";
        return s;
    }
}
