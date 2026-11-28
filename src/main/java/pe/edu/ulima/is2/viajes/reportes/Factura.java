package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;

/** Factura electrónica: exige RUC y razón social y desglosa el IGV. */
class Factura extends Comprobante {

    static final double FACTOR_IGV = 1.18;
    static final int LONGITUD_RUC = 11;
    static final String PREFIJO_RUC_PERSONA_NATURAL = "10";
    static final String PREFIJO_RUC_EMPRESA = "20";

    Factura() {
        super("FACTURA ELECTRONICA F001-");
    }

    @Override
    void validar(String ruc, String razonSocial) {
        if (!esRucValido(ruc)) {
            throw new IllegalArgumentException("RUC invalido");
        }
        if (estaVacio(razonSocial)) {
            throw new IllegalArgumentException("La razon social es obligatoria");
        }
    }

    @Override
    String datosDelCliente(Reserva reserva, String ruc, String razonSocial, String direccion, double total) {
        String datos = "Senor(es): " + razonSocial.trim() + "\n";
        datos += "RUC: " + ruc + "\n";
        if (!estaVacio(direccion)) {
            datos += "Direccion: " + direccion.trim() + "\n";
        }
        return datos;
    }

    @Override
    String totales(Reserva reserva, double total) {
        return desgloseImpuestos(reserva.getPaquete().getTipoDestino(), total) + lineaTotal(total);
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

    private boolean esRucValido(String ruc) {
        return ruc != null && ruc.length() == LONGITUD_RUC
                && (ruc.startsWith(PREFIJO_RUC_PERSONA_NATURAL) || ruc.startsWith(PREFIJO_RUC_EMPRESA));
    }

    private static boolean estaVacio(String texto) {
        return texto == null || texto.trim().isEmpty();
    }
}
