package pe.edu.ulima.is2.viajes.mutacion;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.servicio.CalculadoraPrecio;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Suite heredada de otro equipo, MEJORADA en la Parte D.
 *
 * La versión original ejecutaba el 100 % de las líneas pero solo comprobaba cosas como
 * "no es null" o "es mayor que cero", por eso PIT mataba apenas 6 de 24 mutantes (25 %).
 * Ahora cada prueba compara el monto EXACTO y se agregaron valores límite de las reglas P1-P7.
 *
 * Precio base de los paquetes de prueba: S/ 1000.00 por persona (salvo que se indique otro).
 * "Temporada baja" = mayo; "temporada alta" = diciembre, enero, febrero o julio.
 */
class CalculadoraPrecioTest {

    private static final LocalDate MAYO = LocalDate.of(2027, 5, 10);

    private final CalculadoraPrecio calculadora = new CalculadoraPrecio();

    private PaqueteTuristico paquete(TipoDestino tipo, LocalDate salida) {
        return new PaqueteTuristico("P-01", "Destino", tipo, salida, 5, new BigDecimal("1000.00"), 30);
    }

    private BigDecimal calcular(int pasajeros, CategoriaCliente categoria) {
        return calculadora.calcular(paquete(TipoDestino.NACIONAL, MAYO), pasajeros, categoria, false);
    }

    // ------------------------------------------------- casos heredados (ahora con el monto exacto)

    @Test
    @DisplayName("Un pasajero regular en temporada baja: 1000.00")
    void unPasajeroRegular() {
        assertEquals(new BigDecimal("1000.00"), calcular(1, CategoriaCliente.REGULAR));
    }

    @Test
    @DisplayName("Temporada alta (enero), 2 pasajeros: 2000 + 15 % = 2300.00")
    void temporadaAlta() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 1, 10)),
                2, CategoriaCliente.REGULAR, false);
        assertEquals(new BigDecimal("2300.00"), total);
    }

    @Test
    @DisplayName("Grupo mediano de un cliente frecuente en julio: 5750 - (5 % + 3 %) = 5290.00")
    void grupoMediano() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 7, 10)),
                5, CategoriaCliente.FRECUENTE, false);
        assertEquals(new BigDecimal("5290.00"), total);
    }

    @Test
    @DisplayName("Grupo grande VIP con seguro internacional en diciembre: 11500 - 15 % (tope) + 600 = 10375.00")
    void grupoGrandeVip() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.INTERNACIONAL, LocalDate.of(2027, 12, 1)),
                10, CategoriaCliente.VIP, true);
        assertEquals(new BigDecimal("10375.00"), total);
    }

    @Test
    @DisplayName("Seguro nacional en febrero, 3 pasajeros: 3450 + 3 x 35 = 3555.00")
    void seguroNacional() {
        BigDecimal conSeguro = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 2, 1)),
                3, CategoriaCliente.REGULAR, true);
        assertEquals(new BigDecimal("3555.00"), conSeguro);
    }

    @Test
    @DisplayName("Más de 20 pasajeros no se permite")
    void demasiadosPasajeros() {
        assertThrows(IllegalArgumentException.class, () -> calculadora.calcular(
                paquete(TipoDestino.NACIONAL, MAYO), 25, CategoriaCliente.REGULAR, false));
    }

    // ------------------------------------------------- P1: límites de pasajeros

    @ParameterizedTest(name = "{0} pasajeros -> IllegalArgumentException")
    @ValueSource(ints = {0, -1, 21})
    @DisplayName("P1 - Fuera de rango (0, -1 y 21) lanza IllegalArgumentException")
    void pasajerosFueraDeRango(int pasajeros) {
        assertThrows(IllegalArgumentException.class, () -> calcular(pasajeros, CategoriaCliente.REGULAR));
    }

    @Test
    @DisplayName("P1 - Límite superior válido: 20 pasajeros = 20000 - 10 % = 18000.00")
    void veintePasajeros() {
        assertEquals(new BigDecimal("18000.00"), calcular(20, CategoriaCliente.REGULAR));
    }

    // ------------------------------------------------- P3: temporada alta, mes por mes

    @ParameterizedTest(name = "mes {0}: {1}")
    @CsvSource({
            "1, 1150.00", "2, 1150.00", "3, 1000.00", "4, 1000.00", "5, 1000.00", "6, 1000.00",
            "7, 1150.00", "8, 1000.00", "9, 1000.00", "10, 1000.00", "11, 1000.00", "12, 1150.00"
    })
    @DisplayName("P3 - Recargo de 15 % solo en diciembre, enero, febrero y julio")
    void temporadaPorMes(int mes, String esperado) {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, mes, 15)),
                1, CategoriaCliente.REGULAR, false);
        assertEquals(new BigDecimal(esperado), total);
    }

    // ------------------------------------------------- P4: descuento por grupo (límites 3/4 y 7/8)

    @ParameterizedTest(name = "{0} pasajeros regulares -> {1}")
    @CsvSource({
            "3, 3000.00",   // sin descuento
            "4, 3800.00",   // 5 %  (límite inferior)
            "7, 6650.00",   // 5 %  (justo antes de 8)
            "8, 7200.00"    // 10 % (límite inferior)
    })
    @DisplayName("P4 - Descuento por grupo: 5 % desde 4 y 10 % desde 8 pasajeros")
    void descuentoPorGrupo(int pasajeros, String esperado) {
        assertEquals(new BigDecimal(esperado), calcular(pasajeros, CategoriaCliente.REGULAR));
    }

    // ------------------------------------------------- P5 y P6: categoría, suma y tope

    @ParameterizedTest(name = "1 pasajero {0} -> {1}")
    @CsvSource({"REGULAR, 1000.00", "FRECUENTE, 970.00", "VIP, 930.00"})
    @DisplayName("P5 - Descuento por categoría: FRECUENTE 3 %, VIP 7 %")
    void descuentoPorCategoria(CategoriaCliente categoria, String esperado) {
        assertEquals(new BigDecimal(esperado), calcular(1, categoria));
    }

    @Test
    @DisplayName("P6 - Los descuentos se SUMAN: 4 pasajeros FRECUENTE = 5 % + 3 % = 8 % -> 3680.00")
    void descuentosSeSuman() {
        assertEquals(new BigDecimal("3680.00"), calcular(4, CategoriaCliente.FRECUENTE));
    }

    @Test
    @DisplayName("P6 - Debajo del tope: 8 pasajeros FRECUENTE = 13 % -> 6960.00 (no se recorta)")
    void descuentoDebajoDelTope() {
        assertEquals(new BigDecimal("6960.00"), calcular(8, CategoriaCliente.FRECUENTE));
    }

    @Test
    @DisplayName("P6 - Sobre el tope: 8 pasajeros VIP = 17 % se recorta a 15 % -> 6800.00")
    void descuentoConTope() {
        assertEquals(new BigDecimal("6800.00"), calcular(8, CategoriaCliente.VIP));
    }

    @Test
    @DisplayName("P6 - El descuento se aplica sobre el subtotal YA con recargo: 4 VIP en enero = 4600 - 12 % = 4048.00")
    void descuentoSobreSubtotalConRecargo() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 1, 5)),
                4, CategoriaCliente.VIP, false);
        assertEquals(new BigDecimal("4048.00"), total);
    }

    // ------------------------------------------------- P7: seguro

    @ParameterizedTest(name = "2 pasajeros, {0} con seguro -> {1}")
    @CsvSource({"NACIONAL, 2070.00", "INTERNACIONAL, 2120.00"})
    @DisplayName("P7 - Seguro: S/ 35 por pasajero nacional, S/ 60 internacional")
    void seguroPorTipoDeDestino(TipoDestino tipo, String esperado) {
        BigDecimal total = calculadora.calcular(paquete(tipo, MAYO), 2, CategoriaCliente.REGULAR, true);
        assertEquals(new BigDecimal(esperado), total);
    }

    @Test
    @DisplayName("P7 - Sin seguro, el destino internacional no agrega nada: 2000.00")
    void sinSeguroInternacional() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.INTERNACIONAL, MAYO), 2,
                CategoriaCliente.REGULAR, false);
        assertEquals(new BigDecimal("2000.00"), total);
    }

    @Test
    @DisplayName("P7 - El seguro NO recibe descuento: 4 VIP nacionales con seguro = 3520 + 140 = 3660.00")
    void seguroSinDescuento() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, MAYO), 4, CategoriaCliente.VIP, true);
        assertEquals(new BigDecimal("3660.00"), total);
    }

    // ------------------------------------------------- P8: redondeo

    @Test
    @DisplayName("P8 - Redondeo HALF_UP a 2 decimales: 10.05 x 0.97 = 9.7485 -> 9.75")
    void redondeoHalfUp() {
        PaqueteTuristico barato = new PaqueteTuristico("P-02", "Lunahuana", TipoDestino.NACIONAL, MAYO, 1,
                new BigDecimal("10.05"), 30);
        assertEquals(new BigDecimal("9.75"), calculadora.calcular(barato, 1, CategoriaCliente.FRECUENTE, false));
    }
}
