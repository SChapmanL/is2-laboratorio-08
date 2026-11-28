package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.Reserva;

/** Boleta de venta electrónica: muestra el documento del cliente solo si el monto supera el mínimo. */
class Boleta extends Comprobante {

    static final double MONTO_MINIMO_PARA_MOSTRAR_DOCUMENTO = 700;

    Boleta() {
        super("BOLETA DE VENTA ELECTRONICA B001-");
    }

    @Override
    String datosDelCliente(Reserva reserva, String ruc, String razonSocial, String direccion, double total) {
        String datos = "Cliente: " + reserva.getCliente().getNombres() + "\n";
        if (debeMostrarDocumento(total)) {
            datos += "Documento: " + reserva.getCliente().getTipoDocumento() + " "
                    + reserva.getCliente().getNumeroDocumento() + "\n";
        }
        return datos;
    }

    @Override
    String totales(Reserva reserva, double total) {
        return lineaTotal(total);
    }

    private boolean debeMostrarDocumento(double total) {
        return total > MONTO_MINIMO_PARA_MOSTRAR_DOCUMENTO;
    }
}
