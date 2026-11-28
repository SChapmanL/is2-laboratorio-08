# Laboratorio 08 — Pruebas de software y refactoring

**Curso:** Ingeniería de Software II  
**Sistema bajo prueba:** ULIMA Tours  
**Integrantes:** Chapman López Sebastián Ricardo

> Las pruebas se ejecutaron con JDK 25 (Temurin) y Maven 3.9. `mvn test` → **122 pruebas, BUILD SUCCESS**.
> Las 2 pruebas marcadas con `@Tag("defecto")` se ejecutan con
> `mvn test -Dexcluir.grupos=ninguno -Dgroups=defecto` y **fallan a propósito** (evidencian DEF-01 y DEF-02).
>
> Los reportes HTML de JaCoCo y PIT (antes y después) se copiaron a `informe/evidencias/`; las capturas pedidas
> están en `informe/capturas/` y se incluyen como figuras en cada parte.

---

## Tabla de defectos encontrados

| ID | Clase / método | Entrada | Resultado esperado | Resultado obtenido | Prueba que lo evidencia |
|----|----------------|---------|--------------------|--------------------|-------------------------|
| DEF-01 | `ReservaService#cancelar` (línea 99) | Reserva confirmada; `PoliticaCancelacion` devuelve **0 %**; la pasarela está caída (lanza excepción) | Según RN11 no se llama a la pasarela: la reserva pasa a `CANCELADA`, se liberan los cupos y se devuelve `0.00` | Se llama igual a `pasarela.reembolsar(...)` porque la condición es `porcentaje >= 0` (debería ser `> 0`); se propaga `IllegalStateException("Pasarela no disponible")` y la reserva sigue `CONFIRMADA` | `ReservaServiceTest` **MK19** |
| DEF-02 | `RegistroClienteService#registrar` (líneas 43–48) | Existe el pasaporte `AB123456`; se registra otro cliente con pasaporte `ab123456` | Según R3 (sin distinguir mayúsculas) es duplicado: `ValidacionException` con campo `numeroDocumento` y no se guarda nada | No lanza excepción: busca el duplicado **antes** de pasar el número a mayúsculas, no lo encuentra, y al guardar `AB123456` el repositorio **reemplaza** al cliente existente (se pierden los datos de John Smith) | `RegistrarClienteTest` **CN39** |

---

## Parte A — Caja blanca: camino básico

### A1. Numeración de nodos

| Nodo | Sentencia(s) |
|------|--------------|
| 1 | `if (reserva.getEstado() != CONFIRMADA)` |
| 2 | `return 0` |
| 3 | `diasAntes = DAYS.between(...)`; `if (diasAntes < 0)` |
| 4 | `return 0` |
| 5 | `if (reserva.isSeguroCancelacion())` |
| 6 | `return 100` |
| 7 | `categoria = ...getCategoria()`; `if (diasAntes >= 30)` |
| 8 | `return 90` |
| 9 | `if (diasAntes >= 15)` |
| 10 | `if (categoria == VIP)` |
| 11 | `return 75` |
| 12 | `return 50` |
| 13 | `if (diasAntes >= 7 ...` (primera condición simple del `&&`) |
| 14 | `... && categoria != REGULAR)` (segunda condición simple del `&&`) |
| 15 | `return 25` |
| 16 | `return 0` |
| 17 | Fin del método (nodo de salida) |

### A2. Grafo de flujo

![Grafo de flujo de PoliticaCancelacion#porcentajeReembolso](grafo-flujo-parteA.png)

> Fuente editable en draw.io: `informe/grafo-flujo-parteA.drawio`.

- **Nodos predicado (P = 8):** 1, 3, 5, 7, 9, 10, 13, 14.
- **Aristas (E = 24):** 1-2, 1-3, 2-17, 3-4, 3-5, 4-17, 5-6, 5-7, 6-17, 7-8, 7-9, 8-17, 9-10, 9-13, 10-11, 10-12, 11-17, 12-17, 13-14, 13-16, 14-15, 14-16, 15-17, 16-17.
- **Nodos (N = 17).**
- **Regiones (R = 9):** 8 regiones cerradas (una por cada predicado: la que forman sus dos salidas al volver a juntarse en 17 o en 16) + 1 región exterior.

### A3. Complejidad ciclomática

| Método | Cálculo | V(G) |
|--------|---------|------|
| Aristas y nodos | V(G) = E − N + 2 = 24 − 17 + 2 | **9** |
| Nodos predicado | V(G) = P + 1 = 8 + 1 | **9** |
| Regiones | R = 8 internas + 1 externa | **9** |

Los tres métodos dan **V(G) = 9**.

### A4. Conjunto básico de caminos

| Camino | Recorrido | Arista nueva que agrega |
|--------|-----------|-------------------------|
| C1 | 1-2-17 | 1-2, 2-17 |
| C2 | 1-3-4-17 | 1-3, 3-4, 4-17 |
| C3 | 1-3-5-6-17 | 3-5, 5-6, 6-17 |
| C4 | 1-3-5-7-8-17 | 5-7, 7-8, 8-17 |
| C5 | 1-3-5-7-9-10-11-17 | 7-9, 9-10, 10-11, 11-17 |
| C6 | 1-3-5-7-9-10-12-17 | 10-12, 12-17 |
| C7 | 1-3-5-7-9-13-14-15-17 | 9-13, 13-14, 14-15, 15-17 |
| C8 | 1-3-5-7-9-13-14-16-17 | 14-16, 16-17 |
| C9 | 1-3-5-7-9-13-16-17 | 13-16 |

### A5. Casos de prueba

Fecha de cancelación = 27/11/2026 (HOY). "Días" = días entre la cancelación y la salida del paquete.

| ID | Camino | Estado | Seguro | Categoría | Días | Resultado esperado |
|----|--------|--------|--------|-----------|------|--------------------|
| CB01 | C1 | PENDIENTE | sí | VIP | 40 | 0 |
| CB02 | C2 | CONFIRMADA | sí | VIP | −1 | 0 |
| CB03 | C3 | CONFIRMADA | sí | REGULAR | 10 | 100 |
| CB04 | C4 | CONFIRMADA | no | REGULAR | 30 | 90 |
| CB05 | C5 | CONFIRMADA | no | VIP | 15 | 75 |
| CB06 | C6 | CONFIRMADA | no | FRECUENTE | 20 | 50 |
| CB07 | C7 | CONFIRMADA | no | FRECUENTE | 7 | 25 |
| CB08 | C8 | CONFIRMADA | no | REGULAR | 10 | 0 |
| CB09 | C9 | CONFIRMADA | no | VIP | 6 | 0 |

**Ningún camino es infactible**: cada uno se puede forzar con datos reales.

Además agregamos 5 casos de valores límite (CB-L01 a CB-L05: reserva CANCELADA, 0 días con seguro,
29 días, 14 días y 31 días con VIP). No son caminos nuevos, pero refuerzan las fronteras 30/15/7.

### A6. Implementación y cobertura

- Archivo: `src/test/java/pe/edu/ulima/is2/viajes/cajablanca/PoliticaCancelacionTest.java` (14 pruebas).
- JaCoCo para `PoliticaCancelacion`: **16/16 ramas (100 %)**, 18/18 líneas.

![Cobertura de JaCoCo de PoliticaCancelacion: 16/16 ramas](capturas/jacoco-politica.png)

---

## Parte B — Caja negra: partición equivalente

### B1. Condiciones de entrada

1. Tipo de documento (R1).
2. Formato del número de documento; **depende del tipo** (R2).
3. Unicidad del documento (R3).
4. Longitud de los nombres (R4).
5. Caracteres de los nombres (R4).
6. Formato del correo (R5).
7. Formato y existencia de la fecha de nacimiento (R6).
8. Edad del titular a la fecha de hoy (R6).

### B2. Clases de equivalencia

| Condición de entrada | Clases válidas | Clases inválidas |
|----------------------|----------------|------------------|
| Tipo de documento | V1: `DNI` (cualquier combinación de mayúsculas)<br>V2: `PASAPORTE` (cualquier combinación de mayúsculas, con espacios extremos) | NV1: nulo o en blanco<br>NV2: otro valor (`CE`, `RUC`…) |
| Número — espacios | V4: con espacios al inicio/fin (se ignoran) | NV3: nulo o vacío |
| Número si tipo = DNI | V3: exactamente 8 dígitos | NV4: menos de 8 dígitos<br>NV5: más de 8 dígitos<br>NV6: contiene caracteres no numéricos |
| Número si tipo = PASAPORTE | V6: 6 a 12 caracteres A–Z / 0–9<br>V7: en minúsculas (se guarda en MAYÚSCULAS) | NV7: menos de 6<br>NV8: más de 12<br>NV9: caracteres no permitidos (guion, tilde, símbolos) |
| Unicidad | V5: no existe otro cliente con el mismo tipo + número | NV10: ya existe (en pasaporte, sin importar mayúsculas) |
| Nombres — longitud (sin espacios extremos) | V8: 2 a 60 caracteres | NV11: nulo o en blanco<br>NV12: menos de 2<br>NV13: más de 60 |
| Nombres — caracteres | V9: letras (incluye tildes, ñ, ü) y espacios | NV14: dígitos, guiones u otros símbolos |
| Correo | V10: `usuario@dominio.ext`<br>V11: con mayúsculas/espacios (se guarda en minúsculas)<br>V12: dominio con varios puntos (`mail.com.pe`) | NV15: nulo o vacío<br>NV16: sin `@`<br>NV17: dominio sin punto<br>NV18: otro formato inválido (sin usuario, espacio interno) |
| Fecha — formato | V13: `AAAA-MM-DD` y existe en el calendario | NV19: nula o vacía<br>NV20: otro formato (`DD/MM/AAAA`, `AAAA-M-DD`)<br>NV21: fecha inexistente (30/02, 29/02 no bisiesto) |
| Edad (hoy = 27/11/2026) | V14: más de 18 años<br>V15: cumple 18 justo hoy | NV22: menos de 18 años (incluye fecha futura) |

### B3. Casos de prueba

Datos base válidos para los casos inválidos: `DNI | 45678912 | Ana Torres | ana@correo.pe | 1990-05-12`.

**Casos válidos**

| ID | Clases cubiertas | tipoDoc | númeroDoc | nombres | email | fechaNac | Resultado esperado |
|----|------------------|---------|-----------|---------|-------|----------|--------------------|
| CN01 | V1, V3, V5, V8, V9, V10, V13, V14 | `DNI` | `45678912` | `Ana Torres` | `ana@correo.pe` | `1990-05-12` | Cliente REGULAR guardado |
| CN02 | V2, V4, V5, V6, V7, V8, V9, V11, V12, V13, V14 | ` pasaporte ` | `  ab12cd34  ` | `  José Ñúñez Müller ` | ` JOSE.Nunez@Mail.COM.PE ` | `1985-01-02` | Guardado como `AB12CD34`, `José Ñúñez Müller`, `jose.nunez@mail.com.pe` |
| CN03 | V15 (límite) | `DNI` | `45678912` | `Ana Torres` | `ana@correo.pe` | `2008-11-27` | Se registra (18 años hoy) |
| CN04 | V6 (límites 6 y 12) | `PASAPORTE` | `AB1234` / `ABCDEF123456` | … | … | … | Se registran |
| CN05 | V8 (límites 2 y 60) | `DNI` | … | `  Al  ` / 60 letras | … | … | Se registran |
| CN06 | V5 | `DNI` y `PASAPORTE` | `12345678` ambos | … | … | … | Se registran los dos (tipo distinto) |

**Casos inválidos** (cada uno cubre una sola clase inválida; resultado: `ValidacionException` con el campo indicado y repositorio vacío)

| ID | Clase | Dato que cambia | Campo esperado |
|----|-------|-----------------|----------------|
| CN07 | NV1 | tipo = `null` | tipoDocumento |
| CN08 | NV1 | tipo = `"   "` | tipoDocumento |
| CN09 | NV2 | tipo = `CE` | tipoDocumento |
| CN10 | NV3 | número = `null` | numeroDocumento |
| CN11 | NV3 | número = `""` | numeroDocumento |
| CN12 | NV4 | DNI `1234567` (7, límite) | numeroDocumento |
| CN13 | NV5 | DNI `123456789` (9, límite) | numeroDocumento |
| CN14 | NV6 | DNI `4567891A` | numeroDocumento |
| CN15 | NV7 | pasaporte `AB123` (5, límite) | numeroDocumento |
| CN16 | NV8 | pasaporte de 13 (límite) | numeroDocumento |
| CN17 | NV9 | pasaporte `AB-12345` | numeroDocumento |
| CN18 | NV9 | pasaporte `ÁB123456` | numeroDocumento |
| CN19 | NV11 | nombres = `null` | nombres |
| CN20 | NV11 | nombres = `"    "` | nombres |
| CN21 | NV12 | nombres = `" A "` (1, límite) | nombres |
| CN36 | NV13 | nombres de 61 letras (límite) | nombres |
| CN22 | NV14 | `Ana 2` | nombres |
| CN23 | NV14 | `Ana-María` | nombres |
| CN24 | NV15 | correo = `null` | email |
| CN25 | NV16 | `anacorreo.pe` | email |
| CN26 | NV17 | `ana@correo` | email |
| CN27 | NV18 | `@correo.pe` | email |
| CN28 | NV18 | `ana t@correo.pe` | email |
| CN29 | NV19 | fecha = `null` | fechaNacimiento |
| CN30 | NV20 | `12/05/1990` | fechaNacimiento |
| CN31 | NV20 | `1990-5-12` | fechaNacimiento |
| CN32 | NV21 | `1990-02-30` | fechaNacimiento |
| CN33 | NV21 | `2001-02-29` | fechaNacimiento |
| CN34 | NV22 | `2008-11-28` (cumple 18 mañana, límite) | fechaNacimiento |
| CN35 | NV22 | `2030-01-01` (futura) | fechaNacimiento |
| CN37 | NV10 | DNI ya registrado (con espacios) | numeroDocumento |
| CN38 | NV10 | pasaporte ya registrado, mismo texto | numeroDocumento |
| CN39 | NV10 | pasaporte ya registrado, en minúsculas → **DEF-02** | numeroDocumento |

### B4. Implementación

`src/test/java/pe/edu/ulima/is2/viajes/cajanegra/RegistrarClienteTest.java`: usa
`ClienteRepositoryEnMemoria` y `Clock.fixed(2026-11-27T15:00Z, UTC)`. Los inválidos van en un
`@ParameterizedTest` con `@CsvSource` (columna vacía = `null`, `''` = cadena vacía).

---

## Parte C — Pruebas unitarias con Mocks (stubs)

### C1. Dobles de prueba

Un **doble de prueba** es un objeto que reemplaza a un colaborador real durante una prueba, para que
la prueba sea rápida, repetible y mire solo la clase que estamos probando.

| Tipo | Qué es |
|------|--------|
| **Stub** | Devuelve respuestas programadas ("si te piden X, devuelve Y"). La prueba revisa el **resultado** de la clase bajo prueba, no al stub. |
| **Mock** | Además de responder, **registra las llamadas** y la prueba verifica la interacción (`verify`: se llamó, cuántas veces, con qué argumentos). |
| **Spy** | Envuelve un objeto **real**: ejecuta sus métodos de verdad, pero se pueden reemplazar algunos y ver qué llamadas recibió. |
| **Fake** | Una implementación **que funciona de verdad** pero simplificada, que no sirve para producción (p. ej. una base de datos en memoria). |

**Fake ya existente en el proyecto:** `ClienteRepositoryEnMemoria`, `PaqueteRepositoryEnMemoria` y
`ReservaRepositoryEnMemoria`. Implementan de verdad las interfaces (guardan, buscan, asignan ids)
pero sobre un `List`/`Map` en memoria, sin una base de datos real. Por eso los usamos en la Parte B.
`NotificadorConsola` también se puede considerar un fake: "envía" el correo imprimiéndolo.

**¿Por qué no usar `PasarelaPagoSimulada`?**
1. Es **lenta**: cada operación hace `Thread.sleep` de 1.5 a 3 segundos.
2. **No es determinista**: rechaza el 10 % de cobros al azar (`random.nextInt(10) == 0`), así que la
   misma prueba podría pasar o fallar según la ejecución (prueba "flaky").
3. **No se puede controlar**: no podemos obligarla a rechazar con un motivo, a devolver un código de
   autorización conocido o a lanzar una excepción, que es justamente lo que necesitamos para RN6, RN8, RN12…
4. Nunca rechaza reembolsos, entonces RN12 sería imposible de probar.

### C2. Tabla de casos

| ID | Reglas | Stubs (Arrange) | Acción (Act) | Resultado esperado (Assert) |
|----|--------|-----------------|--------------|-----------------------------|
| MK01 | RN5, RN7 | cliente y paquete existen; calculadora → 2813.00; pasarela aprueba "AUT123"; repositorio asigna id 1 | `reservar(...)` 2 pax | id 1, CONFIRMADA, "AUT123", 2813.00, fecha hoy; cupos 10 → 8 |
| MK02 | RN1 | `buscarPorDocumento` → `Optional.empty()` | `reservar(...)` | `ReservaException` (no `PagoRechazadoException`); cupos 10 |
| MK03 | RN2 | cliente existe (`any()`, `anyString()`); paquete "XXX-99" → vacío | `reservar(..."XXX-99"...)` | `ReservaException` cuyo mensaje incluye "XXX-99" |
| MK04 | RN3 | paquete que sale **hoy** | `reservar(...)` | `ReservaException`; cupos sin cambio |
| MK05 | RN3 | paquete que salió **ayer** | `reservar(...)` | `ReservaException` |
| MK06 | RN3, RN4 | sale **mañana**, quedan 3 cupos; calculadora (`eq`, `any`) → 931.20; pasarela aprueba | `reservar(...)` 3 pax | CONFIRMADA; cupos 3 → 0 |
| MK07 | RN4 | cliente y paquete (10 cupos); **sin** stub de calculadora ni pasarela | `reservar(...)` 11 pax | `ReservaException` "cupos"; cupos 10 |
| MK08 | RN5, RN6 | cliente VIP; calculadora(VIP, con seguro) → 4150.50; pasarela rechaza "Fondos insuficientes" | `reservar(...)` 3 pax con seguro | `PagoRechazadoException` con el motivo; cupos 10 |
| MK09 | RN7 | repositorio devuelve **otro objeto** con id 42 | `reservar(...)` 4 pax con seguro | `assertSame` con el objeto del repositorio; id 42; seguro true; cupos 6 |
| MK10 | RN8 | todo aprobado; `doThrow` en `enviarConfirmacion` | `reservar(...)` | reserva id 7 CONFIRMADA; cupos 8 |
| MK11 | — (robustez) | pasarela `thenThrow(IllegalStateException)` | `reservar(...)` | se propaga la excepción; cupos 10 |
| MK12 | RN9 | `buscarPorId(99)` → vacío | `cancelar(99)` | `ReservaException` |
| MK13 | RN9 | reserva ya CANCELADA | `cancelar(5)` | `ReservaException`; cupos sin cambio |
| MK14 | RN9 | reserva PENDIENTE | `cancelar(6)` | `ReservaException`; sigue PENDIENTE |
| MK15 | RN10, RN11, RN13 | política → 50 %; pasarela aprueba reembolso de 1406.58 | `cancelar(5)` (monto 2813.15) | devuelve 1406.58 (HALF_UP); CANCELADA; cupos 8 → 10 |
| MK16 | RN10 | política (`eq`, `any(LocalDate)`) → 100 %; pasarela con `thenAnswer` | `cancelar(5)` | devuelve 2813.15 |
| MK17 | RN12 | política → 25 %; pasarela rechaza "Operación expirada" | `cancelar(5)` | `PagoRechazadoException`; sigue CONFIRMADA; cupos 8 |
| MK18 | RN13 | política → 90 %; `doThrow` en `enviarCancelacion` | `cancelar(5)` | devuelve 2531.84; CANCELADA; cupos 10 |
| MK19 | RN11 (**DEF-01**) | política → 0 %; `lenient()` pasarela `thenThrow` | `cancelar(5)` | devuelve 0.00; CANCELADA; cupos 10 → **falla** |
| MK20 | RN7 (D5) | todo aprobado; `doAnswer` en `paqueteRepository.guardar` guarda los cupos | `reservar(...)` | cupos persistidos = 8 |
| MK21 | RN13 (D5) | política → 50 %; `doAnswer` en `paqueteRepository.guardar` | `cancelar(5)` | cupos persistidos = 10 |

Se usaron todos los elementos pedidos: `when/thenReturn`, `thenAnswer` (MK01, MK06, MK16),
`thenThrow` (MK11, MK19), `doThrow().when()` (MK10, MK18), matchers `any()`, `anyInt()`,
`anyString()`, `anyBoolean()`, `eq()` y `assertThrows`. No se usa `verify`, `never`, `ArgumentCaptor` ni `InOrder`.

El `lenient()` de MK19 está justificado: es un stub que el código **correcto no debería usar** (con 0 %
no se recurre a la pasarela); sin `lenient`, cuando se corrija el defecto el caso fallaría por
`UnnecessaryStubbingException`.

### C4. Preguntas

**(a)** Un método de un mock sin respuesta programada devuelve el **valor por defecto** del tipo:
`null` para objetos, `0` para números, `false` para booleanos, `Optional.empty()` y colecciones vacías.
En MK07 (RN4) a propósito **no** programamos la calculadora ni la pasarela. Si `ReservaService`
intentara cobrar antes de revisar los cupos, `pasarelaPago.cobrar(...)` devolvería `null` y la
línea `pago.aprobado()` lanzaría `NullPointerException`. Como la prueba espera `ReservaException`,
el NPE la haría fallar: así detectamos que se intentó cobrar sin usar `verify`.

**(b)** En modo estricto, Mockito considera que un stub que no se usa es un error del caso:
el **Arrange** prepara algo que el **Act** nunca necesitó. Eso indica que (1) la prueba tiene código de
más y confunde al lector sobre qué está probando, o (2) el código bajo prueba no sigue el camino que
creíamos (por ejemplo, terminó antes con una excepción). Es una señal de que el caso está mal
diseñado o de que la prueba "pasa por la razón equivocada".

**(c)** Con solo stubs no podemos comprobar **efectos que no cambian el valor devuelto ni el estado
de los objetos**, por ejemplo:
- que se **envió** la notificación de confirmación o de cancelación (y con qué datos);
- que se llamó a `paqueteRepository.guardar(...)` / `reservaRepository.guardar(...)` en `cancelar`;
- que **no** se llamó a la pasarela (RN4, RN11) — solo lo inferimos de forma indirecta;
- el orden de las llamadas (primero cobrar y luego guardar).

Para eso usaríamos **mocks con verificación de comportamiento**: `verify(notificador).enviarConfirmacion(reserva)`,
`verify(pasarelaPago, never()).reembolsar(any(), any())`, `ArgumentCaptor` para revisar los
argumentos e `InOrder` para el orden. Otra alternativa es usar un **fake** del notificador que guarde
los mensajes en una lista.

---

## Parte D — Pruebas de mutación

### D1. Cobertura vs. mutation score (suite heredada)

| Métrica (`CalculadoraPrecio`) | Valor |
|-------------------------------|-------|
| JaCoCo — líneas | **29/29 (100 %)** |
| JaCoCo — ramas | **26/27 (96 %)** |
| PIT — mutation score | **6/24 (25 %)** |

- **La cobertura** mide qué código **se ejecutó** durante las pruebas.
- **El mutation score** mide qué porcentaje de cambios artificiales (mutantes) hicieron **fallar** a
  alguna prueba, es decir, si las pruebas **verifican** el resultado.

La suite heredada recorre todo el código, pero sus asserts son débiles (`assertNotNull`,
`total > 0`, `total > 1000`). Casi cualquier cambio en las fórmulas sigue dando un número positivo y
no nulo, así que los mutantes sobreviven. Ejecutar código no es lo mismo que probarlo.

### D2. Mutantes sobrevivientes (suite heredada)

| # | Línea | Operador | Cambio | ¿Por qué sobrevive? | Caso que lo mata |
|---|-------|----------|--------|---------------------|------------------|
| 1 | 28 | `ConditionalsBoundaryMutator` | `pasajeros > 20` → `>= 20` | Solo se prueba con 25 pasajeros; nadie prueba el límite válido de 20 | `veintePasajeros`: 20 pax debe dar 18000.00 (y no excepción) |
| 2 | 33 | `NegateConditionalsMutator` | `if (esTemporadaAlta)` → `if (!esTemporadaAlta)` | `temporadaAlta` solo verifica `total > 0` | `temporadaAlta`: 2 pax en enero = 2300.00 |
| 3 | 37 | `MathMutator` | `grupo + categoria` → `grupo - categoria` | Ningún assert compara el monto con descuento combinado | `descuentosSeSuman`: 4 FRECUENTE = 3680.00 (el mutante da 3920.00) |
| 4 | 43 | `NegateConditionalsMutator` | `if (conSeguro)` → `if (!conSeguro)` | Los casos con seguro solo verifican `signum() > 0` | `seguroPorTipoDeDestino`: 2 pax nacional con seguro = 2070.00 |
| 5 | 51 | `BooleanTrueReturnValsMutator` | `esTemporadaAlta` siempre `true` | No hay caso de temporada baja con monto exacto | `temporadaPorMes` (mayo) = 1000.00 |
| 6 | 55 | `ConditionalsBoundaryMutator` | `pasajeros >= 8` → `> 8` | No hay caso con exactamente 8 pasajeros | `descuentoPorGrupo(8)` = 7200.00 |
| 7 | 56 / 59 | `PrimitiveReturnsMutator` | `return 10` / `return 5` → `return 0` | El descuento por grupo nunca se verifica | `descuentoPorGrupo(8)` = 7200.00 y `(4)` = 3800.00 |
| 8 | 73 | `NegateConditionalsMutator` | `NACIONAL ? 35 : 60` invertido | No se compara nacional contra internacional | `seguroPorTipoDeDestino(INTERNACIONAL)` = 2120.00 |
| 9 | 38 | `ConditionalsBoundaryMutator` | `descuento > 15` → `>= 15` | **Equivalente** (ver D4) | Ninguno |

(Se usaron 6 operadores distintos.)

### D3. Suite mejorada

Se reescribió `CalculadoraPrecioTest` en el mismo archivo: los 6 casos heredados ahora comparan el
monto exacto con `assertEquals(new BigDecimal("..."), total)` y se agregaron valores límite de P1–P8
(0/−1/21 y 20 pasajeros; los 12 meses; 3/4/7/8 pasajeros; descuento combinado, debajo y encima del
tope; descuento sobre subtotal con recargo; seguro nacional/internacional sin descuento; redondeo
HALF_UP con 10.05 × 0.97 = 9.7485 → 9.75).

| | Antes | Después |
|--|-------|---------|
| Mutation score `CalculadoraPrecio` | 6/24 (**25 %**) | 23/24 (**96 %**) |

![PIT de CalculadoraPrecio antes de mejorar las pruebas: 6/24 (25 %)](capturas/pit-calc-antes.png)

![PIT de CalculadoraPrecio después de mejorar las pruebas: 23/24 (96 %)](capturas/pit-calc-despues.png)

### D4. Mutante equivalente

Queda vivo el mutante de la **línea 38**: `if (descuento > DESCUENTO_MAXIMO)` → `if (descuento >= DESCUENTO_MAXIMO)`.

Razonamiento:
- `descuentoPorGrupo` solo puede devolver {0, 5, 10} y `descuentoPorCategoria` solo {0, 3, 7}.
- Sus sumas posibles son {0, 3, 5, 7, 8, 10, 12, 13, 17}. **El 15 nunca aparece.**
- El original y el mutante solo se comportan distinto cuando `descuento == 15`, y ese valor no puede ocurrir.
- Incluso si ocurriera, el mutante haría `descuento = 15` cuando ya vale 15: el resultado sería igual.

No existe ninguna entrada que distinga al mutante del original, por eso es **equivalente** y no se
puede matar con ninguna prueba. El mutation score "real" es 23/23 = 100 %.

### D5. PIT sobre toda la aplicación

| Clase | Mutation score (con A, B y C) | Después de corregir la suite |
|-------|-------------------------------|------------------------------|
| `PoliticaCancelacion` | 17/17 (100 %) | 17/17 (100 %) |
| `RegistroClienteService` | 27/27 (100 %) | 27/27 (100 %) |
| `ReservaService` | 17/20 (85 %) | **19/20 (95 %)** |
| Toda la aplicación | 196/222 (88 %) | 198/222 (89 %) |

**Mutantes elegidos:**

1. **`ReservaService` línea 72 — `VoidMethodCallMutator`: se elimina `paqueteRepository.guardar(paquete)` en `reservar`.**
   **Debilidad:** nuestras pruebas revisaban `paquete.getCuposDisponibles()` sobre el mismo objeto en
   memoria. Como el servicio modifica ese objeto, los cupos "bajan" aunque nunca se persistan. Con una
   base de datos real el cambio se perdería.
   **Corrección:** MK20 programa `guardar` con `doAnswer` para guardar los cupos que tenía el
   paquete **en el momento de persistir**, y verifica que sean 8. Seguimos sin usar `verify`.

2. **`ReservaService` línea 109 — misma eliminación de `paqueteRepository.guardar` en `cancelar`.**
   Es la misma debilidad, en la cancelación: se liberaban los cupos pero no se comprobaba que se
   persistieran. Se corrigió con MK21 (cupos persistidos = 10).

**Mutante que coincide con un defecto:** sobrevive el de la **línea 99**, `porcentaje >= 0` → `porcentaje > 0`.
¡Ese mutante es justamente el **código correcto** según RN11! Es decir, el mutante "arregla" DEF-01.
La única prueba que distingue ambas versiones es MK19, que está marcada con `@Tag("defecto")` y PIT
la excluye, así que el mutante sobrevive. Cuando se corrija el defecto (`> 0`) y se quite el tag, el
mutante pasará a ser `>= 0` (el código actual) y MK19 lo matará.

También es interesante que `RegistroClienteService` tiene **100 %** y aun así tiene el defecto DEF-02:
PIT solo cambia el código que existe y la comparación sin mayúsculas **no está escrita**, así que
no hay mutante que la represente. Un mutation score alto no garantiza que el código cumpla la especificación.

---

## Parte E — Code smells y refactoring

### E1. Code smells (código original)

| # | Code smell | Ubicación | Evidencia | Consecuencia | Refactoring propuesto |
|---|------------|-----------|-----------|--------------|-----------------------|
| 1 | Long Method | `GeneradorComprobante#generar`, líneas 20–125 | 106 líneas, V(G) = 28; arma cabecera, detalle, impuestos y pie en un solo método | Difícil de entender y de probar; cualquier cambio toca todo el método | Extract Method |
| 2 | Duplicated Code | `GeneradorComprobante#generar`, 30–33 vs 71–74; 46–60 vs 86–100; fecha en 36–37, 48–52, 77–78, 88–92 | La cabecera, el detalle del paquete y el formateo de fecha están copiados en BOLETA y FACTURA | Un cambio de formato hay que hacerlo en varios lugares y es fácil olvidar uno | Extract Method / Consolidate Duplicate Conditional Fragments |
| 3 | Long Parameter List | `GeneradorComprobante#generar(...)`, línea 20 | 7 parámetros; `ruc`, `razonSocial` y `direccion` solo sirven para facturas y en boletas se pasan `null` | Llamadas confusas, fácil equivocarse de orden | Introduce Parameter Object (`DatosFacturacion`) |
| 4 | Magic Numbers | `GeneradorComprobante` 40, 64, 106; `ReporteVentas` 59–64 | `700`, `1.18`, `11`, `"10"`, `"20"`, `50000`, `20000`, `0.05`, `0.03`, `0.01` sin nombre | No se sabe qué significan; si cambia el IGV hay que buscar el número | Replace Magic Number with Symbolic Constant |
| 5 | Switch Statements (código de tipo en `String`) | `GeneradorComprobante#generar`, 28 y 62 | `if (tipo.equals("BOLETA")) ... else if (tipo.equals("FACTURA"))` | Agregar un tipo nuevo (nota de crédito) obliga a tocar el `if` gigante | Replace Conditional with Polymorphism / Strategy (o un `enum`) |
| 6 | Dead Code | `GeneradorComprobante#formatoAntiguo`, 127–133 | Método privado que nadie llama ("lo dejamos por si acaso") | Ruido; confunde al lector | Remove Dead Code |
| 7 | Mysterious Name | `c`, `c2`, `s`, `t`, `r`, `b`, `i` (Generador); `rep`, `tn`, `cn`, `pn`, `ti`, `x`, `m`, `com` (Reporte) | Variables de una o dos letras | Hay que leer todo el código para saber qué guarda cada una | Rename Variable / Rename Field |
| 8 | Primitive Obsession | `GeneradorComprobante` 24, 106–107; `ReporteVentas` 22, 29 | El dinero se maneja como `double` en vez de `BigDecimal`; el tipo de comprobante es `String` | Errores de redondeo; valores inválidos ("TICKET") solo se detectan en ejecución | Replace Primitive with Object |
| 9 | Duplicated Code | `ReporteVentas#generar`, 26–27, 43–44, 71–72 | La misma condición `CONFIRMADA && mes && año` se repite 3 veces; los bucles nacional e internacional son casi iguales | Si cambia qué cuenta como "venta del mes" hay que cambiarlo en 3 sitios | Extract Method |
| 10 | Long Method | `ReporteVentas#generar`, 17–91 | 75 líneas, V(G) = 22: filtra, totaliza, calcula comisión y destino top | Difícil de probar por partes (p. ej., solo la comisión) | Extract Method |
| 11 | Message Chains | `GeneradorComprobante` 47–53 y 87–93 | `r.getPaquete().getFechaSalida().getDayOfMonth()` repetido | Mucho acoplamiento a la estructura interna de `Reserva` | Extract Variable / Hide Delegate |
| 12 | Comments (como desodorante) | `GeneradorComprobante` 19, 23, 29, 46 | `// Genera el comprobante`, `// obtener el total`, `// cabecera` | Los comentarios explican lo que un buen nombre de método debería decir | Extract Method con nombre descriptivo |

(10 tipos distintos del catálogo de Fowler.)

### E2 / E4. Métricas antes y después

| Método | Métrica | Antes (código original) | Después (7 refactorings) |
|--------|---------|-------------------------|--------------------------|
| `GeneradorComprobante#generar` | Líneas de código | 106 | 22 |
| | V(G) | 28 | 4 |
| | Parámetros | 7 | 7 |
| `ReporteVentas#generar` | Líneas de código | 75 | 14 |
| | V(G) | 22 | 2 |
| | Parámetros | 3 | 3 |

V(G) calculado contando decisiones (`if`, `else if`, `for`, `?:`, `&&`, `||`) + 1, y comprobado con
el contador `COMPLEXITY` de JaCoCo. La complejidad no desapareció del todo: se repartió en métodos y
clases pequeñas, cada una con un nombre que dice lo que hace. El método más complejo del paquete ahora
es `lineaDestinoMasVendido` (V(G) = 6); antes eran los dos `generar` con 28 y 22.

El número de parámetros no cambió porque **no** aplicamos **Introduce Parameter Object**: cambiaría la
firma pública `generar(...)` que usa `App`, que está fuera del paquete `reportes` (el enunciado solo
permite modificar ese paquete).

### E3. Refactorings aplicados (7 técnicas, un commit cada una)

`mvn test` en verde (122 pruebas) antes de cada commit. Historial: `git log --oneline`.

| # | Commit | Técnica | Qué se hizo | Smell que ataca (E1) |
|---|--------|---------|-------------|----------------------|
| 1 | `6734e57` | **Extract Method** | `GeneradorComprobante`: `cabecera`, `detallePaquete`, `desgloseImpuestos`, `pie`, `validarDatosFactura`, `formatearFecha`, `formatearMonto`. `ReporteVentas`: `esVentaDelMes`, `lineaResumen`, `calcularComision`, `lineaDestinoMasVendido`. | 1, 2, 9, 10, 11, 12 |
| 2 | `ca472df` | **Replace Magic Number with Symbolic Constant** | `LINEA_DOBLE`, `LINEA_SIMPLE`, `RUC_AGENCIA`, `MONTO_MINIMO_PARA_MOSTRAR_DOCUMENTO`, `FACTOR_IGV`, `LONGITUD_RUC`, `PREFIJO_RUC_*`, `UMBRAL_COMISION_*`, `TASA_COMISION_*`. | 4 |
| 3 | `281cbfa` | **Remove Dead Code** | Se eliminó `formatoAntiguo`, que ningún código llamaba. | 6 |
| 4 | `c7a98b3` | **Rename Variable / Rename Field** | `c` → `correlativoBoleta`, `c2` → `correlativoFactura`, `s` → `comprobante`, `t` → `total`, `r` → `reserva`, `tn/cn/pn` → `totalNacional/reservasNacionales/pasajerosNacionales`, `x` → `reserva`, `rep` → `reporte`, `top/max` → `destinoTop/maxPasajeros`… | 7 |
| 5 | `d96d3d6` | **Decompose Conditional** | La condición del RUC pasó a `esRucValido(ruc)`; `total > 700` a `debeMostrarDocumento(total)`; las validaciones de texto vacío a `estaVacio(texto)`. | 1 |
| 6 | `5023746` | **Replace Conditional with Polymorphism** | El `if (tipo.equals("BOLETA")) … else if ("FACTURA")` se reemplazó por la clase abstracta `Comprobante` con las subclases `Boleta` y `Factura`. Cada una lleva su correlativo, sus validaciones, los datos del cliente y los totales. `GeneradorComprobante` elige la subclase con un `Map`. | 5 |
| 7 | `fa98701` | **Extract Class** | Nueva clase `ResumenVentas` (cantidad de reservas, pasajeros y total) con `agregar`, `sumar` y `linea`. Reemplaza los dos bucles casi iguales (nacional / internacional) y las 6 variables sueltas. | 9, 10 |

Smells de E1 que **no** se atacaron: Long Parameter List (3) y Primitive Obsession del dinero en
`double` (8). Ver E6.

### E5. PIT sobre el paquete `reportes`

| | Antes (código original) | Después (7 refactorings) |
|--|-------------------------|--------------------------|
| Mutantes generados | 83 | 82 |
| Muertos | 74 | 80 |
| Mutation score | **89 %** | **98 %** |
| Sobrevivientes | 8 | 2 |
| Sin cobertura | 1 (`formatoAntiguo`) | 0 |

![PIT del paquete reportes antes del refactoring: 74/83 (89 %)](capturas/pit-rep-antes.png)

![PIT del paquete reportes después de los 7 refactorings: 80/82 (98 %)](capturas/pit-rep-despues.png)

**¿Cambió el mutation score?** Sí, pero **no porque las pruebas mejoraran** (no se tocaron), sino
porque cambió el código:
- Antes había **8** mutantes vivos del mismo tipo (`ConditionalsBoundaryMutator` en
  `getDayOfMonth() < 10` y `getMonthValue() < 10`), repetidos en las **4 copias** del formato de fecha.
  Al extraer `formatearFecha` (Extract Method) quedan solo **2** (`GeneradorComprobante`, líneas 88–89).
- El mutante **sin cobertura** de `formatoAntiguo` desapareció con **Remove Dead Code**.
- Las clases nuevas (`Boleta`, `Factura`, `Comprobante`, `ResumenVentas`) tienen 100 % de mutantes muertos.

**¿Qué revelan los sobrevivientes?** El mutante cambia `< 10` por `<= 10`: con el día 10 o el mes 10
imprimiría `010`. Ninguna prueba de caracterización usa una fecha con día 10 o mes 10, entonces no lo
notan. Las pruebas de caracterización solo "fotografían" algunos ejemplos y no cubren todos los valores
límite. Además, el mutation score "sube" con solo deduplicar código: es una métrica relativa a la
cantidad de mutantes, y un mismo hueco en las pruebas se contaba 4 veces.

### E6. Reflexión

- **¿Por qué es riesgoso refactorizar sin pruebas?** Refactorizar es cambiar la estructura **sin
  cambiar el comportamiento**. Sin pruebas no hay forma de saber si el comportamiento cambió: un
  espacio de más en la cabecera, un redondeo distinto o un `>` que se volvió `>=` pasarían
  desapercibidos hasta que lo note un cliente o SUNAT. En este laboratorio, en el refactoring de
  **Rename** se nos coló un error (un `\n` mal escrito que rompía las cadenas). El build lo detectó
  antes del commit.
- **¿Por qué pruebas de caracterización y no basadas en la especificación?** Porque `reportes` **no
  tiene una especificación escrita**: lo único que sabemos es lo que el código hace hoy. Además, en un
  refactoring el objetivo es **conservar el comportamiento actual**, aunque tenga detalles raros (como
  el desglose de IGV con `double`). Una prueba de caracterización fija exactamente eso, incluso los
  posibles errores, que se corregirían después en un cambio aparte.
- **¿Qué refactoring no nos atreveríamos a hacer solo con estas pruebas?**
  - **Replace Primitive with Object (`double` → `BigDecimal`)** en montos e IGV: `2767 / 1.18` con
    `double` y con `BigDecimal` + `HALF_UP` pueden diferir en el último centavo en montos que las 7
    pruebas no prueban. Habría que agregar muchos casos de redondeo primero.
  - **Reemplazar el formato manual de fechas** por `DateTimeFormatter`/`%02d`: las pruebas no usan días
    ni meses con valor 10 (justo lo que mostró PIT), así que no detectarían un error en esa frontera.
  - **Introduce Parameter Object** en `generar(...)`: cambia la API que usa `App`, y `App` no tiene
    pruebas. Para el **Replace Conditional with Polymorphism** sí nos atrevimos porque la firma pública
    no cambió y las pruebas cubren boleta, factura, tipo desconocido y correlativos independientes.

---

## Anexo — Cómo ejecutar

```bash
mvn test                                           # 122 pruebas, BUILD SUCCESS
mvn test -Dexcluir.grupos=ninguno -Dgroups=defecto # MK19 y CN39: fallan (DEF-01, DEF-02)
mvn test-compile org.pitest:pitest-maven:mutationCoverage
```

**Nota del entorno (Windows):** la ruta del usuario tiene una tilde (`Sebastián`) y el proceso
"minion" de PIT no encuentra las clases (cobertura 0 %). Lo solucionamos mapeando el proyecto a una
unidad virtual y usando la ruta corta del repositorio Maven:

```powershell
subst L: "C:\...\laboratorio_8\L08"
cd L:\
mvn "-Dmaven.repo.local=C:\Users\SEBAST~1\.m2\repository" test-compile org.pitest:pitest-maven:mutationCoverage
```
