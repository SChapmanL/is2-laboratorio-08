package pe.edu.ulima.is2.viajes.cajanegra;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.repositorio.ClienteRepositoryEnMemoria;
import pe.edu.ulima.is2.viajes.servicio.RegistroClienteService;
import pe.edu.ulima.is2.viajes.servicio.ValidacionException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Parte B - Caja negra (partición equivalente + valores límite) de RegistroClienteService#registrar.
 * La tabla de clases de equivalencia (V1.., NV1..) está en informe/INFORME.md.
 *
 * Se usa un reloj fijo en 27/11/2026, así las pruebas de edad no dependen del día en que se ejecutan.
 */
class RegistrarClienteTest {

    private static final Instant AHORA = Instant.parse("2026-11-27T15:00:00Z");

    // Datos válidos "base" que usan los casos inválidos para variar un solo campo a la vez
    private static final String TIPO_OK = "DNI";
    private static final String DNI_OK = "45678912";
    private static final String NOMBRES_OK = "Ana Torres";
    private static final String EMAIL_OK = "ana@correo.pe";
    private static final String FECHA_OK = "1990-05-12";

    private ClienteRepositoryEnMemoria repositorio;
    private RegistroClienteService servicio;

    @BeforeEach
    void setUp() {
        repositorio = new ClienteRepositoryEnMemoria();
        servicio = new RegistroClienteService(repositorio, Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    // ------------------------------------------------------------------ casos válidos

    @Test
    @DisplayName("CN01 - V1, V3, V5, V8, V9, V10, V13, V14: DNI válido con datos típicos")
    void cn01RegistroDni() {
        Cliente cliente = servicio.registrar("DNI", "45678912", "Ana Torres", "ana@correo.pe", "1990-05-12");

        assertEquals(TipoDocumento.DNI, cliente.getTipoDocumento());
        assertEquals("45678912", cliente.getNumeroDocumento());
        assertEquals("Ana Torres", cliente.getNombres());
        assertEquals("ana@correo.pe", cliente.getEmail());
        assertEquals(LocalDate.of(1990, 5, 12), cliente.getFechaNacimiento());
        assertEquals(CategoriaCliente.REGULAR, cliente.getCategoria());
        assertTrue(repositorio.buscarPorDocumento(TipoDocumento.DNI, "45678912").isPresent());
    }

    @Test
    @DisplayName("CN02 - V2, V4, V5, V6, V7, V8, V9, V11, V12, V13, V14: pasaporte en minúsculas, espacios, tildes y mayúsculas en el correo")
    void cn02RegistroPasaporteNormalizaDatos() {
        Cliente cliente = servicio.registrar(" pasaporte ", "  ab12cd34  ", "  José Ñúñez Müller ",
                " JOSE.Nunez@Mail.COM.PE ", "1985-01-02");

        assertEquals(TipoDocumento.PASAPORTE, cliente.getTipoDocumento());
        assertEquals("AB12CD34", cliente.getNumeroDocumento());           // se guarda en mayúsculas
        assertEquals("José Ñúñez Müller", cliente.getNombres());          // sin espacios extremos
        assertEquals("jose.nunez@mail.com.pe", cliente.getEmail());       // en minúsculas
        assertEquals(CategoriaCliente.REGULAR, cliente.getCategoria());
        assertEquals(1, repositorio.listar().size());
    }

    @Test
    @DisplayName("CN03 - V15 (límite): cumple 18 años exactamente hoy -> sí se registra")
    void cn03CumpleDieciochoHoy() {
        Cliente cliente = servicio.registrar(TIPO_OK, DNI_OK, NOMBRES_OK, EMAIL_OK, "2008-11-27");
        assertEquals(LocalDate.of(2008, 11, 27), cliente.getFechaNacimiento());
    }

    @Test
    @DisplayName("CN04 - V6 (límites): pasaporte de 6 y de 12 caracteres")
    void cn04PasaporteLimites() {
        assertEquals("AB1234", servicio.registrar("PASAPORTE", "AB1234", NOMBRES_OK, EMAIL_OK, FECHA_OK)
                .getNumeroDocumento());
        assertEquals("ABCDEF123456", servicio.registrar("PASAPORTE", "ABCDEF123456", NOMBRES_OK, EMAIL_OK, FECHA_OK)
                .getNumeroDocumento());
    }

    @Test
    @DisplayName("CN05 - V8 (límites): nombres de 2 y de 60 caracteres (sin contar espacios extremos)")
    void cn05NombresLimites() {
        String sesenta = "a".repeat(60);
        assertEquals("Al", servicio.registrar(TIPO_OK, "11111111", "  Al  ", EMAIL_OK, FECHA_OK).getNombres());
        assertEquals(sesenta, servicio.registrar(TIPO_OK, "22222222", " " + sesenta + " ", EMAIL_OK, FECHA_OK)
                .getNombres());
    }

    @Test
    @DisplayName("CN06 - V5: mismo número pero distinto tipo de documento no es duplicado")
    void cn06MismoNumeroDistintoTipo() {
        servicio.registrar("DNI", "12345678", NOMBRES_OK, EMAIL_OK, FECHA_OK);
        Cliente pasaporte = servicio.registrar("PASAPORTE", "12345678", NOMBRES_OK, EMAIL_OK, FECHA_OK);
        assertEquals(TipoDocumento.PASAPORTE, pasaporte.getTipoDocumento());
        assertEquals(2, repositorio.listar().size());
    }

    // ------------------------------------------------------------------ casos inválidos

    /**
     * Cada fila cubre UNA sola clase inválida; el resto de datos son válidos.
     * En @CsvSource un campo vacío sin comillas ( , ) se recibe como null y '' como cadena vacía.
     */
    @ParameterizedTest(name = "{0} - {1}")
    @CsvSource(delimiter = '|', textBlock = """
            CN07 | NV1: tipo nulo                     |           | 45678912      | Ana Torres  | ana@correo.pe   | 1990-05-12 | tipoDocumento
            CN08 | NV1: tipo en blanco                | '   '     | 45678912      | Ana Torres  | ana@correo.pe   | 1990-05-12 | tipoDocumento
            CN09 | NV2: tipo no soportado (CE)        | CE        | 45678912      | Ana Torres  | ana@correo.pe   | 1990-05-12 | tipoDocumento
            CN10 | NV3: número nulo                   | DNI       |               | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN11 | NV3: número vacío                  | DNI       | ''            | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN12 | NV4: DNI de 7 dígitos (límite)     | DNI       | 1234567       | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN13 | NV5: DNI de 9 dígitos (límite)     | DNI       | 123456789     | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN14 | NV6: DNI con letra                 | DNI       | 4567891A      | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN15 | NV7: pasaporte de 5 (límite)       | PASAPORTE | AB123         | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN16 | NV8: pasaporte de 13 (límite)      | PASAPORTE | ABCDEF1234567 | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN17 | NV9: pasaporte con guion           | PASAPORTE | AB-12345      | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN18 | NV9: pasaporte con tilde           | PASAPORTE | ÁB123456      | Ana Torres  | ana@correo.pe   | 1990-05-12 | numeroDocumento
            CN19 | NV11: nombres nulos                | DNI       | 45678912      |             | ana@correo.pe   | 1990-05-12 | nombres
            CN20 | NV11: nombres en blanco            | DNI       | 45678912      | '    '      | ana@correo.pe   | 1990-05-12 | nombres
            CN21 | NV12: nombres de 1 carácter        | DNI       | 45678912      | ' A '       | ana@correo.pe   | 1990-05-12 | nombres
            CN22 | NV14: nombres con dígitos          | DNI       | 45678912      | Ana 2       | ana@correo.pe   | 1990-05-12 | nombres
            CN23 | NV14: nombres con guion            | DNI       | 45678912      | Ana-María   | ana@correo.pe   | 1990-05-12 | nombres
            CN24 | NV15: correo nulo                  | DNI       | 45678912      | Ana Torres  |                 | 1990-05-12 | email
            CN25 | NV16: correo sin arroba            | DNI       | 45678912      | Ana Torres  | anacorreo.pe    | 1990-05-12 | email
            CN26 | NV17: dominio sin punto            | DNI       | 45678912      | Ana Torres  | ana@correo      | 1990-05-12 | email
            CN27 | NV18: correo sin usuario           | DNI       | 45678912      | Ana Torres  | @correo.pe      | 1990-05-12 | email
            CN28 | NV18: correo con espacio interno   | DNI       | 45678912      | Ana Torres  | ana t@correo.pe | 1990-05-12 | email
            CN29 | NV19: fecha nula                   | DNI       | 45678912      | Ana Torres  | ana@correo.pe   |            | fechaNacimiento
            CN30 | NV20: formato DD/MM/AAAA           | DNI       | 45678912      | Ana Torres  | ana@correo.pe   | 12/05/1990 | fechaNacimiento
            CN31 | NV20: mes sin cero (AAAA-M-DD)     | DNI       | 45678912      | Ana Torres  | ana@correo.pe   | 1990-5-12  | fechaNacimiento
            CN32 | NV21: fecha inexistente 30/02      | DNI       | 45678912      | Ana Torres  | ana@correo.pe   | 1990-02-30 | fechaNacimiento
            CN33 | NV21: 29/02 en año no bisiesto     | DNI       | 45678912      | Ana Torres  | ana@correo.pe   | 2001-02-29 | fechaNacimiento
            CN34 | NV22: cumple 18 mañana (límite)    | DNI       | 45678912      | Ana Torres  | ana@correo.pe   | 2008-11-28 | fechaNacimiento
            CN35 | NV22: fecha futura                 | DNI       | 45678912      | Ana Torres  | ana@correo.pe   | 2030-01-01 | fechaNacimiento
            """)
    void casosInvalidos(String id, String clase, String tipo, String numero, String nombres, String email,
                        String fecha, String campoEsperado) {
        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> servicio.registrar(tipo, numero, nombres, email, fecha));

        assertEquals(campoEsperado, ex.getCampo());
        assertTrue(repositorio.listar().isEmpty(), "No debe guardarse nada");
    }

    @Test
    @DisplayName("CN36 - NV13 (límite): nombres de 61 caracteres")
    void cn36NombresDe61() {
        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> servicio.registrar(TIPO_OK, DNI_OK, "a".repeat(61), EMAIL_OK, FECHA_OK));
        assertEquals("nombres", ex.getCampo());
        assertTrue(repositorio.listar().isEmpty());
    }

    @Test
    @DisplayName("CN37 - NV10: DNI ya registrado")
    void cn37DniDuplicado() {
        servicio.registrar(TIPO_OK, DNI_OK, NOMBRES_OK, EMAIL_OK, FECHA_OK);

        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> servicio.registrar(TIPO_OK, " " + DNI_OK + " ", "Otra Persona", "otra@correo.pe", FECHA_OK));
        assertEquals("numeroDocumento", ex.getCampo());
        assertEquals(1, repositorio.listar().size());
        assertEquals(NOMBRES_OK, repositorio.listar().get(0).getNombres());
    }

    @Test
    @DisplayName("CN38 - NV10: pasaporte ya registrado, escrito igual")
    void cn38PasaporteDuplicadoMismoTexto() {
        servicio.registrar("PASAPORTE", "AB123456", "John Smith", "john@mail.com", FECHA_OK);

        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> servicio.registrar("PASAPORTE", "AB123456", "Otra Persona", "otra@correo.pe", FECHA_OK));
        assertEquals("numeroDocumento", ex.getCampo());
    }

    /**
     * DEF-02: R3 dice que en pasaportes la comparación NO distingue mayúsculas/minúsculas.
     * El servicio busca el duplicado ANTES de pasar el número a mayúsculas, así que "ab123456" no
     * encuentra a "AB123456"; además el repositorio reemplaza al cliente existente (se pierden sus datos).
     */
    @Test
    @Tag("defecto")
    @DisplayName("CN39 - DEF-02 - NV10: pasaporte duplicado escrito en minúsculas debe rechazarse")
    void cn39PasaporteDuplicadoEnMinusculas() {
        servicio.registrar("PASAPORTE", "AB123456", "John Smith", "john@mail.com", FECHA_OK);

        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> servicio.registrar("PASAPORTE", "ab123456", "Otra Persona", "otra@correo.pe", FECHA_OK));
        assertEquals("numeroDocumento", ex.getCampo());
        assertEquals("John Smith", repositorio.listar().get(0).getNombres());
    }
}
