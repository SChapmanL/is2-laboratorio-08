package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.Reserva;

import java.util.Locale;

/**
 * Parte variable de un comprobante (boleta o factura). Cada tipo lleva su propio correlativo
 * y decide qué datos del cliente y qué totales muestra.
 */
abstract class Comprobante {

    private final String titulo;
    private int correlativo = 1;

    protected Comprobante(String titulo) {
        this.titulo = titulo;
    }

    String titulo() {
        return titulo;
    }

    int siguienteCorrelativo() {
        return correlativo++;
    }

    /** Valida los datos propios del tipo de comprobante. Por defecto no hay nada que validar. */
    void validar(String ruc, String razonSocial) {
    }

    abstract String datosDelCliente(Reserva reserva, String ruc, String razonSocial, String direccion,
                                    double total);

    abstract String totales(Reserva reserva, double total);

    static String formatearMonto(double monto) {
        return String.format(Locale.US, "%.2f", monto);
    }

    static String lineaTotal(double total) {
        return "TOTAL: S/ " + formatearMonto(total) + "\n";
    }
}
