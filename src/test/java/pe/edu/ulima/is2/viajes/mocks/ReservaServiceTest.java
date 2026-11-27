package pe.edu.ulima.is2.viajes.mocks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.ulima.is2.viajes.integracion.Notificador;
import pe.edu.ulima.is2.viajes.integracion.PasarelaPago;
import pe.edu.ulima.is2.viajes.integracion.ResultadoPago;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.repositorio.ClienteRepository;
import pe.edu.ulima.is2.viajes.repositorio.PaqueteRepository;
import pe.edu.ulima.is2.viajes.repositorio.ReservaRepository;
import pe.edu.ulima.is2.viajes.servicio.CalculadoraPrecio;
import pe.edu.ulima.is2.viajes.servicio.PagoRechazadoException;
import pe.edu.ulima.is2.viajes.servicio.PoliticaCancelacion;
import pe.edu.ulima.is2.viajes.servicio.ReservaException;
import pe.edu.ulima.is2.viajes.servicio.ReservaService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de ReservaService aislando TODAS sus dependencias con stubs de Mockito (Parte C).
 * El caso MK01 es un ejemplo resuelto: úselo como modelo para el resto.
 *
 * Solo se programan respuestas (when/thenReturn, thenAnswer, thenThrow, doThrow) y se verifica el
 * RESULTADO observable: valor devuelto, excepción lanzada y estado de los objetos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);
    private static final String TARJETA = "4111111111111111";

    @Mock private ClienteRepository clienteRepository;
    @Mock private PaqueteRepository paqueteRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private CalculadoraPrecio calculadoraPrecio;
    @Mock private PoliticaCancelacion politicaCancelacion;
    @Mock private PasarelaPago pasarelaPago;
    @Mock private Notificador notificador;

    private ReservaService service;
    private Cliente cliente;
    private PaqueteTuristico paquete;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(HOY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new ReservaService(clienteRepository, paqueteRepository, reservaRepository, calculadoraPrecio,
                politicaCancelacion, pasarelaPago, notificador, reloj);
        cliente = new Cliente(TipoDocumento.DNI, "45678912", "Ana Torres", "ana@correo.pe",
                LocalDate.of(1990, 5, 12), CategoriaCliente.FRECUENTE);
        paquete = new PaqueteTuristico("CUS-01", "Cusco", TipoDestino.NACIONAL, HOY.plusDays(40), 4,
                new BigDecimal("1450.00"), 10);
    }

    @Test
    @DisplayName("MK01 - Reserva exitosa: cobra el monto calculado, confirma la reserva y notifica")
    void reservaExitosa() {
        // Arrange: se programa (stubbing) la respuesta de cada dependencia
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 2, CategoriaCliente.FRECUENTE, false))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar("4111111111111111", new BigDecimal("2813.00")))
                .thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> {
            Reserva guardada = inv.getArgument(0);   // el stub simula que la BD asigna el id
            guardada.setId(1L);
            return guardada;
        });

        // Act
        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, "4111111111111111");

        // Assert: resultado y estado observable
        assertEquals(1L, reserva.getId());                       // pasó por reservaRepository.guardar
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals("AUT123", reserva.getCodigoAutorizacion());  // viene del stub de la pasarela
        assertEquals(new BigDecimal("2813.00"), reserva.getMontoTotal());
        assertEquals(HOY, reserva.getFechaReserva());             // viene del reloj fijo
        assertEquals(8, paquete.getCuposDisponibles());           // 10 - 2 pasajeros
    }

    // ================================================================== reservar

    @Test
    @DisplayName("MK02 - RN1: cliente no registrado -> ReservaException")
    void clienteNoRegistrado() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "99999999")).thenReturn(Optional.empty());

        ReservaException ex = assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "99999999", "CUS-01", 2, false, TARJETA));

        assertFalse(ex instanceof PagoRechazadoException);
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK03 - RN2: paquete inexistente -> ReservaException")
    void paqueteInexistente() {
        when(clienteRepository.buscarPorDocumento(any(TipoDocumento.class), anyString()))
                .thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("XXX-99")).thenReturn(Optional.empty());

        ReservaException ex = assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "XXX-99", 2, false, TARJETA));

        assertTrue(ex.getMessage().contains("XXX-99"));
    }

    @Test
    @DisplayName("MK04 - RN3 (límite): el paquete sale HOY -> ya no admite reservas")
    void paqueteSaleHoy() {
        PaqueteTuristico saleHoy = new PaqueteTuristico("PAR-01", "Paracas", TipoDestino.NACIONAL, HOY, 2,
                new BigDecimal("320.00"), 10);
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("PAR-01")).thenReturn(Optional.of(saleHoy));

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "PAR-01", 2, false, TARJETA));
        assertEquals(10, saleHoy.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK05 - RN3 (límite): el paquete salió AYER -> ReservaException")
    void paqueteYaSalio() {
        PaqueteTuristico salioAyer = new PaqueteTuristico("PAR-02", "Paracas", TipoDestino.NACIONAL,
                HOY.minusDays(1), 2, new BigDecimal("320.00"), 10);
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("PAR-02")).thenReturn(Optional.of(salioAyer));

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "PAR-02", 1, false, TARJETA));
    }

    @Test
    @DisplayName("MK06 - RN3/RN4 (límites): sale MAÑANA y se piden exactamente los cupos que quedan -> se reserva")
    void saleMananaConCuposJustos() {
        PaqueteTuristico saleManana = new PaqueteTuristico("PAR-03", "Paracas", TipoDestino.NACIONAL,
                HOY.plusDays(1), 2, new BigDecimal("320.00"), 3);
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("PAR-03")).thenReturn(Optional.of(saleManana));
        when(calculadoraPrecio.calcular(eq(saleManana), eq(3), any(CategoriaCliente.class), eq(false)))
                .thenReturn(new BigDecimal("931.20"));
        when(pasarelaPago.cobrar(TARJETA, new BigDecimal("931.20"))).thenReturn(ResultadoPago.aprobado("AUT777"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> inv.getArgument(0));

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "PAR-03", 3, false, TARJETA);

        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(0, saleManana.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK07 - RN4: no hay cupos para todos los pasajeros -> ReservaException y no se cobra")
    void sinCuposSuficientes() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        // No se programa la calculadora ni la pasarela: si el código intentara cobrar, la pasarela
        // (sin respuesta programada) devolvería null y la prueba terminaría en NullPointerException.

        ReservaException ex = assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 11, false, TARJETA));

        assertTrue(ex.getMessage().contains("cupos"));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK08 - RN5, RN6: la pasarela rechaza el cobro -> PagoRechazadoException con el motivo; cupos intactos")
    void pagoRechazado() {
        cliente.setCategoria(CategoriaCliente.VIP);
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        // RN5: el monto que se intenta cobrar es el que da la calculadora para VIP y con seguro
        when(calculadoraPrecio.calcular(paquete, 3, CategoriaCliente.VIP, true)).thenReturn(new BigDecimal("4150.50"));
        when(pasarelaPago.cobrar(anyString(), eq(new BigDecimal("4150.50"))))
                .thenReturn(ResultadoPago.rechazado("Fondos insuficientes"));

        PagoRechazadoException ex = assertThrows(PagoRechazadoException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 3, true, TARJETA));

        assertTrue(ex.getMessage().contains("Fondos insuficientes"));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK09 - RN7: devuelve la reserva tal como la devuelve el repositorio, con el seguro elegido")
    void devuelveLaReservaDelRepositorio() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 4, CategoriaCliente.FRECUENTE, true))
                .thenReturn(new BigDecimal("5650.00"));
        when(pasarelaPago.cobrar(TARJETA, new BigDecimal("5650.00"))).thenReturn(ResultadoPago.aprobado("AUT900"));
        // El "repositorio" devuelve OTRO objeto (como haría un ORM): el servicio debe devolver ese
        Reserva copiaPersistida = new Reserva(cliente, paquete, 4, true, new BigDecimal("5650.00"), HOY);
        copiaPersistida.confirmar("AUT900");
        copiaPersistida.setId(42L);
        when(reservaRepository.guardar(any(Reserva.class))).thenReturn(copiaPersistida);

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 4, true, TARJETA);

        assertSame(copiaPersistida, reserva);
        assertEquals(42L, reserva.getId());
        assertTrue(reserva.isSeguroCancelacion());
        assertEquals(4, reserva.getPasajeros());
        assertEquals(6, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK10 - RN8: si falla la notificación, la reserva igual se devuelve confirmada")
    void fallaNotificacionAlReservar() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(any(), anyInt(), any(), anyBoolean())).thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(TARJETA, new BigDecimal("2813.00"))).thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> {
            Reserva r = inv.getArgument(0);
            r.setId(7L);
            return r;
        });
        doThrow(new RuntimeException("Servidor de correo caído")).when(notificador).enviarConfirmacion(any());

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, TARJETA);

        assertEquals(7L, reserva.getId());
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(8, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK11 - La pasarela lanza una excepción (servicio caído): se propaga y no se descuentan cupos")
    void pasarelaNoDisponibleAlCobrar() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 2, CategoriaCliente.FRECUENTE, false))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(anyString(), any(BigDecimal.class)))
                .thenThrow(new IllegalStateException("Timeout con el banco"));

        assertThrows(IllegalStateException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, TARJETA));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    // ================================================================== cancelar

    /** Reserva confirmada con id 5, 2 pasajeros, monto 2813.15 y código AUT123; el paquete queda con 8 cupos. */
    private Reserva reservaConfirmada() {
        paquete.reservarCupos(2);
        Reserva reserva = new Reserva(cliente, paquete, 2, false, new BigDecimal("2813.15"), HOY.minusDays(10));
        reserva.confirmar("AUT123");
        reserva.setId(5L);
        return reserva;
    }

    @Test
    @DisplayName("MK12 - RN9: la reserva no existe -> ReservaException")
    void cancelarReservaInexistente() {
        when(reservaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(ReservaException.class, () -> service.cancelar(99L));
    }

    @Test
    @DisplayName("MK13 - RN9: la reserva existe pero no está CONFIRMADA (ya cancelada) -> ReservaException")
    void cancelarReservaYaCancelada() {
        Reserva reserva = reservaConfirmada();
        reserva.cancelar();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));

        assertThrows(ReservaException.class, () -> service.cancelar(5L));
        assertEquals(8, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK14 - RN9: reserva PENDIENTE -> ReservaException")
    void cancelarReservaPendiente() {
        Reserva pendiente = new Reserva(cliente, paquete, 2, false, new BigDecimal("2813.00"), HOY);
        when(reservaRepository.buscarPorId(6L)).thenReturn(Optional.of(pendiente));

        assertThrows(ReservaException.class, () -> service.cancelar(6L));
        assertEquals(EstadoReserva.PENDIENTE, pendiente.getEstado());
    }

    @Test
    @DisplayName("MK15 - RN10, RN11, RN13: 50% de 2813.15 = 1406.58 (HALF_UP); se reembolsa, cancela y libera cupos")
    void cancelacionExitosa() {
        Reserva reserva = reservaConfirmada();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(50);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("1406.58")))
                .thenReturn(ResultadoPago.aprobado("R-AUT123"));

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("1406.58"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK16 - RN10: 100% devuelve el monto completo con 2 decimales")
    void cancelacionConReembolsoTotal() {
        Reserva reserva = reservaConfirmada();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(eq(reserva), any(LocalDate.class))).thenReturn(100);
        when(pasarelaPago.reembolsar(eq("AUT123"), any(BigDecimal.class)))
                .thenAnswer(inv -> ResultadoPago.aprobado("R-" + inv.getArgument(0)));

        assertEquals(new BigDecimal("2813.15"), service.cancelar(5L));
    }

    @Test
    @DisplayName("MK17 - RN12: la pasarela rechaza el reembolso -> PagoRechazadoException; sigue CONFIRMADA y sin liberar cupos")
    void reembolsoRechazado() {
        Reserva reserva = reservaConfirmada();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(25);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("703.29")))
                .thenReturn(ResultadoPago.rechazado("Operación expirada"));

        PagoRechazadoException ex = assertThrows(PagoRechazadoException.class, () -> service.cancelar(5L));

        assertTrue(ex.getMessage().contains("Operación expirada"));
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(8, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK18 - RN13: falla la notificación de cancelación pero igual se cancela y se devuelve el reembolso")
    void fallaNotificacionAlCancelar() {
        Reserva reserva = reservaConfirmada();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(90);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("2531.84")))
                .thenReturn(ResultadoPago.aprobado("R-AUT123"));
        doThrow(new RuntimeException("SMTP no responde")).when(notificador)
                .enviarCancelacion(any(Reserva.class), any(BigDecimal.class));

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("2531.84"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());
    }

    // ================================================================== agregados en D5

    /**
     * D5: PIT mostró que si se BORRA la llamada paqueteRepository.guardar(paquete) ninguna prueba falla,
     * porque el paquete es el mismo objeto en memoria. Programamos guardar() con doAnswer para que
     * "tome una foto" de los cupos en el momento de persistir y comprobamos ese estado.
     */
    @Test
    @DisplayName("MK20 - RN7 (D5): al reservar, el paquete se persiste con los cupos ya descontados")
    void reservarPersisteLosCupos() {
        int[] cuposPersistidos = {-1};
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 2, CategoriaCliente.FRECUENTE, false))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(TARJETA, new BigDecimal("2813.00"))).thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> inv.getArgument(0));
        doAnswer(inv -> {
            cuposPersistidos[0] = inv.<PaqueteTuristico>getArgument(0).getCuposDisponibles();
            return null;
        }).when(paqueteRepository).guardar(any(PaqueteTuristico.class));

        service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, TARJETA);

        assertEquals(8, cuposPersistidos[0]);
    }

    @Test
    @DisplayName("MK21 - RN13 (D5): al cancelar, el paquete se persiste con los cupos liberados")
    void cancelarPersisteLosCupos() {
        int[] cuposPersistidos = {-1};
        Reserva reserva = reservaConfirmada();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(50);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("1406.58")))
                .thenReturn(ResultadoPago.aprobado("R-AUT123"));
        doAnswer(inv -> {
            cuposPersistidos[0] = inv.<PaqueteTuristico>getArgument(0).getCuposDisponibles();
            return null;
        }).when(paqueteRepository).guardar(any(PaqueteTuristico.class));

        service.cancelar(5L);

        assertEquals(10, cuposPersistidos[0]);
    }

    /**
     * DEF-01: RN11 dice que con reembolso 0 NO se recurre a la pasarela. El código usa
     * "porcentaje >= 0" en lugar de "> 0", así que siempre llama a la pasarela.
     * El stub de reembolsar es lenient a propósito: el código correcto NO debería llegar a usarlo.
     */
    @Test
    @Tag("defecto")
    @DisplayName("MK19 - DEF-01 - RN11: reembolso 0% con la pasarela caída -> la cancelación debe proceder")
    void cancelacionSinReembolsoNoUsaLaPasarela() {
        Reserva reserva = reservaConfirmada();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(0);
        lenient().when(pasarelaPago.reembolsar(anyString(), any(BigDecimal.class)))
                .thenThrow(new IllegalStateException("Pasarela no disponible"));

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("0.00"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());
    }
}
