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

    public String generar(List<Reserva> lista, int mes, int anio) {
        String rep = "REPORTE DE VENTAS " + (mes < 10 ? "0" : "") + mes + "/" + anio + "\n";
        rep += "----------------------------------------\n";

        // ventas nacionales
        double tn = 0;
        int cn = 0;
        int pn = 0;
        for (Reserva x : lista) {
            if (esVentaDelMes(x, mes, anio) && x.getPaquete().getTipoDestino() == TipoDestino.NACIONAL) {
                tn = tn + x.getMontoTotal().doubleValue();
                cn++;
                pn = pn + x.getPasajeros();
            }
        }
        rep += lineaResumen("Nacional:      ", cn, pn, tn);

        // ventas internacionales
        double ti = 0;
        int ci = 0;
        int pi = 0;
        for (Reserva x : lista) {
            if (esVentaDelMes(x, mes, anio) && x.getPaquete().getTipoDestino() == TipoDestino.INTERNACIONAL) {
                ti = ti + x.getMontoTotal().doubleValue();
                ci++;
                pi = pi + x.getPasajeros();
            }
        }
        rep += lineaResumen("Internacional: ", ci, pi, ti);
        rep += lineaResumen("TOTAL:         ", cn + ci, pn + pi, tn + ti);

        rep += "Comision vendedores: S/ " + formatearMonto(calcularComision(tn + ti)) + "\n";
        rep += lineaDestinoMasVendido(lista, mes, anio);
        return rep;
    }

    private boolean esVentaDelMes(Reserva reserva, int mes, int anio) {
        return reserva.getEstado() == EstadoReserva.CONFIRMADA
                && reserva.getFechaReserva().getMonthValue() == mes
                && reserva.getFechaReserva().getYear() == anio;
    }

    private String lineaResumen(String etiqueta, int reservas, int pasajeros, double total) {
        return etiqueta + reservas + " reservas, " + pasajeros + " pasajeros, S/ " + formatearMonto(total) + "\n";
    }

    // comision para los vendedores segun el total vendido
    private double calcularComision(double totalVendido) {
        if (totalVendido > 50000) {
            return totalVendido * 0.05;
        } else if (totalVendido > 20000) {
            return totalVendido * 0.03;
        }
        return totalVendido * 0.01;
    }

    // destino mas vendido (por pasajeros); en empate gana el primero en orden alfabetico
    private String lineaDestinoMasVendido(List<Reserva> lista, int mes, int anio) {
        Map<String, Integer> pasajerosPorDestino = new TreeMap<>();
        for (Reserva x : lista) {
            if (esVentaDelMes(x, mes, anio)) {
                pasajerosPorDestino.merge(x.getPaquete().getDestino(), x.getPasajeros(), Integer::sum);
            }
        }
        String top = "-";
        int max = 0;
        for (Map.Entry<String, Integer> destino : pasajerosPorDestino.entrySet()) {
            if (destino.getValue() > max) {
                max = destino.getValue();
                top = destino.getKey();
            }
        }
        return "Destino mas vendido: " + top + (max > 0 ? " (" + max + " pasajeros)" : "") + "\n";
    }

    private String formatearMonto(double monto) {
        return String.format(Locale.US, "%.2f", monto);
    }
}
