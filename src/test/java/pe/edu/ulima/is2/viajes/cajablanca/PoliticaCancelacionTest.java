package pe.edu.ulima.is2.viajes.cajablanca;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.servicio.PoliticaCancelacion;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Parte A - Caja blanca (camino básico) de PoliticaCancelacion#porcentajeReembolso.
 *
 * Nodos del grafo de flujo (ver informe/INFORME.md):
 *  1: estado != CONFIRMADA         2: return 0
 *  3: diasAntes < 0                4: return 0
 *  5: seguroCancelacion            6: return 100
 *  7: diasAntes >= 30              8: return 90
 *  9: diasAntes >= 15             10: categoria == VIP
 * 11: return 75                   12: return 50
 * 13: diasAntes >= 7              14: categoria != REGULAR
 * 15: return 25                   16: return 0
 * 17: fin
 *
 * V(G) = 9  ->  9 caminos independientes (CB01..CB09).
 */
class PoliticaCancelacionTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);

    private final PoliticaCancelacion politica = new PoliticaCancelacion();

    /** Crea una reserva CONFIRMADA cuyo paquete sale "dias" días después de HOY. */
    private Reserva reservaConfirmada(int dias, boolean seguro, CategoriaCliente categoria) {
        Reserva reserva = reservaPendiente(dias, seguro, categoria);
        reserva.confirmar("AUT-001");
        return reserva;
    }

    private Reserva reservaPendiente(int dias, boolean seguro, CategoriaCliente categoria) {
        Cliente cliente = new Cliente(TipoDocumento.DNI, "45678912", "Ana Torres", "ana@correo.pe",
                LocalDate.of(1990, 5, 12), categoria);
        PaqueteTuristico paquete = new PaqueteTuristico("CUS-01", "Cusco", TipoDestino.NACIONAL,
                HOY.plusDays(dias), 4, new BigDecimal("1450.00"), 10);
        return new Reserva(cliente, paquete, 2, seguro, new BigDecimal("2900.00"), HOY.minusDays(60));
    }

    @Test
    @DisplayName("CB01 - Camino 1-2-17: reserva no confirmada (PENDIENTE) -> 0%")
    void cb01ReservaNoConfirmada() {
        Reserva reserva = reservaPendiente(40, true, CategoriaCliente.VIP);
        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB02 - Camino 1-3-4-17: se cancela 1 día después de la salida -> 0%")
    void cb02CancelacionDespuesDeLaSalida() {
        Reserva reserva = reservaConfirmada(-1, true, CategoriaCliente.VIP);
        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB03 - Camino 1-3-5-6-17: con seguro de cancelación, 10 días antes -> 100%")
    void cb03ConSeguro() {
        Reserva reserva = reservaConfirmada(10, true, CategoriaCliente.REGULAR);
        assertEquals(100, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB04 - Camino 1-3-5-7-8-17: sin seguro, 30 días antes, REGULAR -> 90%")
    void cb04AnticipacionAlta() {
        Reserva reserva = reservaConfirmada(30, false, CategoriaCliente.REGULAR);
        assertEquals(90, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB05 - Camino 1-3-5-7-9-10-11-17: 15 días antes, VIP -> 75%")
    void cb05AnticipacionMediaVip() {
        Reserva reserva = reservaConfirmada(15, false, CategoriaCliente.VIP);
        assertEquals(75, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB06 - Camino 1-3-5-7-9-10-12-17: 20 días antes, FRECUENTE -> 50%")
    void cb06AnticipacionMediaNoVip() {
        Reserva reserva = reservaConfirmada(20, false, CategoriaCliente.FRECUENTE);
        assertEquals(50, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB07 - Camino 1-3-5-7-9-13-14-15-17: 7 días antes, FRECUENTE -> 25%")
    void cb07AnticipacionMinimaNoRegular() {
        Reserva reserva = reservaConfirmada(7, false, CategoriaCliente.FRECUENTE);
        assertEquals(25, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB08 - Camino 1-3-5-7-9-13-14-16-17: 10 días antes, REGULAR -> 0%")
    void cb08AnticipacionMinimaRegular() {
        Reserva reserva = reservaConfirmada(10, false, CategoriaCliente.REGULAR);
        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB09 - Camino 1-3-5-7-9-13-16-17: 6 días antes, VIP -> 0%")
    void cb09MenosDeSieteDias() {
        Reserva reserva = reservaConfirmada(6, false, CategoriaCliente.VIP);
        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    /**
     * Casos extra de valores límite. No son caminos nuevos (repiten caminos ya cubiertos), pero
     * los agregamos después de ver en PIT (Parte D5) que sobrevivían mutantes de "frontera".
     */
    @Nested
    @DisplayName("Valores límite adicionales")
    class Limites {

        @Test
        @DisplayName("CB-L01 - Reserva CANCELADA (otro estado distinto de CONFIRMADA) -> 0%")
        void reservaCancelada() {
            Reserva reserva = reservaConfirmada(40, false, CategoriaCliente.VIP);
            reserva.cancelar();
            assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
        }

        @Test
        @DisplayName("CB-L02 - Cancelar el mismo día de la salida (0 días) con seguro -> 100%")
        void mismoDiaDeSalidaConSeguro() {
            Reserva reserva = reservaConfirmada(0, true, CategoriaCliente.REGULAR);
            assertEquals(100, politica.porcentajeReembolso(reserva, HOY));
        }

        @Test
        @DisplayName("CB-L03 - 29 días antes, VIP -> 75% (justo debajo de 30)")
        void veintinueveDias() {
            Reserva reserva = reservaConfirmada(29, false, CategoriaCliente.VIP);
            assertEquals(75, politica.porcentajeReembolso(reserva, HOY));
        }

        @Test
        @DisplayName("CB-L04 - 14 días antes, VIP -> 25% (justo debajo de 15)")
        void catorceDias() {
            Reserva reserva = reservaConfirmada(14, false, CategoriaCliente.VIP);
            assertEquals(25, politica.porcentajeReembolso(reserva, HOY));
        }

        @Test
        @DisplayName("CB-L05 - 31 días antes, VIP sin seguro -> 90% (no recibe el 100%)")
        void treintaYUnDiasVip() {
            Reserva reserva = reservaConfirmada(31, false, CategoriaCliente.VIP);
            assertEquals(90, politica.porcentajeReembolso(reserva, HOY));
        }
    }
}
