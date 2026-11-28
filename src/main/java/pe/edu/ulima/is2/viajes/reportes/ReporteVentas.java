package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reporte mensual de ventas de la agencia.
 */
public class ReporteVentas {

    static final String LINEA_SIMPLE = "----------------------------------------\n";
    static final double UMBRAL_COMISION_ALTA = 50000;
    static final double UMBRAL_COMISION_MEDIA = 20000;
    static final double TASA_COMISION_ALTA = 0.05;
    static final double TASA_COMISION_MEDIA = 0.03;
    static final double TASA_COMISION_BASE = 0.01;

    public String generar(List<Reserva> reservas, int mes, int anio) {
        String reporte = "REPORTE DE VENTAS " + (mes < 10 ? "0" : "") + mes + "/" + anio + "\n";
        reporte += LINEA_SIMPLE;

        double totalNacional = 0;
        int reservasNacionales = 0;
        int pasajerosNacionales = 0;
        for (Reserva reserva : reservas) {
            if (esVentaDelMes(reserva, mes, anio) && reserva.getPaquete().getTipoDestino() == TipoDestino.NACIONAL) {
                totalNacional = totalNacional + reserva.getMontoTotal().doubleValue();
                reservasNacionales++;
                pasajerosNacionales = pasajerosNacionales + reserva.getPasajeros();
            }
        }
        reporte += lineaResumen("Nacional:      ", reservasNacionales, pasajerosNacionales, totalNacional);

        double totalInternacional = 0;
        int reservasInternacionales = 0;
        int pasajerosInternacionales = 0;
        for (Reserva reserva : reservas) {
            if (esVentaDelMes(reserva, mes, anio)
                    && reserva.getPaquete().getTipoDestino() == TipoDestino.INTERNACIONAL) {
                totalInternacional = totalInternacional + reserva.getMontoTotal().doubleValue();
                reservasInternacionales++;
                pasajerosInternacionales = pasajerosInternacionales + reserva.getPasajeros();
            }
        }
        reporte += lineaResumen("Internacional: ", reservasInternacionales, pasajerosInternacionales,
                totalInternacional);
        reporte += lineaResumen("TOTAL:         ", reservasNacionales + reservasInternacionales,
                pasajerosNacionales + pasajerosInternacionales, totalNacional + totalInternacional);

        reporte += "Comision vendedores: S/ "
                + formatearMonto(calcularComision(totalNacional + totalInternacional)) + "\n";
        reporte += lineaDestinoMasVendido(reservas, mes, anio);
        return reporte;
    }

    private boolean esVentaDelMes(Reserva reserva, int mes, int anio) {
        return reserva.getEstado() == EstadoReserva.CONFIRMADA
                && reserva.getFechaReserva().getMonthValue() == mes
                && reserva.getFechaReserva().getYear() == anio;
    }

    private String lineaResumen(String etiqueta, int cantidadReservas, int pasajeros, double total) {
        return etiqueta + cantidadReservas + " reservas, " + pasajeros + " pasajeros, S/ " + formatearMonto(total)
                + "\n";
    }

    // comision para los vendedores segun el total vendido
    private double calcularComision(double totalVendido) {
        if (totalVendido > UMBRAL_COMISION_ALTA) {
            return totalVendido * TASA_COMISION_ALTA;
        } else if (totalVendido > UMBRAL_COMISION_MEDIA) {
            return totalVendido * TASA_COMISION_MEDIA;
        }
        return totalVendido * TASA_COMISION_BASE;
    }

    // destino mas vendido (por pasajeros); en empate gana el primero en orden alfabetico
    private String lineaDestinoMasVendido(List<Reserva> reservas, int mes, int anio) {
        Map<String, Integer> pasajerosPorDestino = new TreeMap<>();
        for (Reserva reserva : reservas) {
            if (esVentaDelMes(reserva, mes, anio)) {
                pasajerosPorDestino.merge(reserva.getPaquete().getDestino(), reserva.getPasajeros(), Integer::sum);
            }
        }
        String destinoTop = "-";
        int maxPasajeros = 0;
        for (Map.Entry<String, Integer> destino : pasajerosPorDestino.entrySet()) {
            if (destino.getValue() > maxPasajeros) {
                maxPasajeros = destino.getValue();
                destinoTop = destino.getKey();
            }
        }
        return "Destino mas vendido: " + destinoTop
                + (maxPasajeros > 0 ? " (" + maxPasajeros + " pasajeros)" : "") + "\n";
    }

    private String formatearMonto(double monto) {
        return String.format(Locale.US, "%.2f", monto);
    }
}
