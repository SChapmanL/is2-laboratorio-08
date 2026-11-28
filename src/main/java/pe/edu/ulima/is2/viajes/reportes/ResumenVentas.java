package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.Reserva;

import java.util.Locale;

/** Acumula la cantidad de reservas, pasajeros y monto vendido de un grupo de reservas. */
final class ResumenVentas {

    private int cantidadReservas;
    private int pasajeros;
    private double total;

    void agregar(Reserva reserva) {
        total = total + reserva.getMontoTotal().doubleValue();
        cantidadReservas++;
        pasajeros = pasajeros + reserva.getPasajeros();
    }

    ResumenVentas sumar(ResumenVentas otro) {
        ResumenVentas suma = new ResumenVentas();
        suma.cantidadReservas = cantidadReservas + otro.cantidadReservas;
        suma.pasajeros = pasajeros + otro.pasajeros;
        suma.total = total + otro.total;
        return suma;
    }

    double total() {
        return total;
    }

    String linea(String etiqueta) {
        return etiqueta + cantidadReservas + " reservas, " + pasajeros + " pasajeros, S/ "
                + String.format(Locale.US, "%.2f", total) + "\n";
    }
}
