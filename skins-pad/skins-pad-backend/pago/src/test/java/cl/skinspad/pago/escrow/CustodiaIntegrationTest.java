package cl.skinspad.pago.escrow;

import cl.skinspad.pago.client.*;
import cl.skinspad.pago.domain.*;
import cl.skinspad.pago.dto.CheckoutRequest;
import cl.skinspad.pago.repository.PagoRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
import java.util.concurrent.*;
import java.math.BigDecimal;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static cl.skinspad.pago.escrow.MaquinaOperacion.Accion.*;
import static cl.skinspad.pago.escrow.EstadoOperacion.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:escrow;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "escrow.job-initial-ms=3600000",
            "server.address=127.0.0.1",
            "escrow.tarjeta-simulada=true"
        })
class CustodiaIntegrationTest {
    @Autowired CustodiaMigracion migracion;
    @Autowired cl.skinspad.pago.config.CustodiaSeed seed;
    @Autowired cl.skinspad.pago.config.MigracionDetallePago detallePago;
    @Autowired JdbcTemplate jdbc;
    @Autowired CustodiaCheckout checkout;
    @Autowired CustodiaService service;
    @Autowired OperacionRepository ops;
    @Autowired PagoRepository pagos;
    @Autowired AsientoRepository ledger;
    @Autowired EventoRepository eventos;
    @Autowired CustodiaJob job;
    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired cl.skinspad.pago.stats.StatsService stats;
    @MockitoBean cl.skinspad.pago.stats.StatsUserClient sessions;
    @MockitoBean cl.skinspad.pago.stats.StatsCatalogClient statsCatalog;
    @MockitoBean UsuarioClient users;
    @MockitoBean CatalogoPagoClient catalog;
    final Map<String, Long> abonos = new ConcurrentHashMap<>();
    final Map<String, Long> debitos = new ConcurrentHashMap<>();

    @BeforeEach
    void limpiar() {
        eventos.deleteAll();
        ledger.deleteAll();
        ops.deleteAll();
        pagos.deleteAll();
        abonos.clear();
        debitos.clear();
        jdbc.execute("DROP TABLE IF EXISTS pago_producto_ids, pago_precios");
        when(users.buscar(anyString()))
                .thenAnswer(
                        x ->
                                new UsuarioRemoto(
                                        x.getArgument(0), BigDecimal.valueOf(100000), false));
        when(catalog.reservar(any()))
                .thenAnswer(
                        x -> {
                            CatalogoPagoClient.Reserva r = x.getArgument(0);
                            return r.ids().stream()
                                    .map(
                                            id ->
                                                    new CatalogoPagoClient.Skin(
                                                            id,
                                                            "seller",
                                                            BigDecimal.valueOf(1000),
                                                            "Skin " + id))
                                    .toList();
                        });
        doAnswer(
                        x -> {
                            abonos.putIfAbsent(
                                    x.getArgument(2),
                                    ((BigDecimal) x.getArgument(1)).longValueExact());
                            return null;
                        })
                .when(users)
                .abonar(anyString(), any(), anyString());
        doAnswer(
                        x -> {
                            debitos.putIfAbsent(
                                    x.getArgument(2),
                                    ((BigDecimal) x.getArgument(1)).longValueExact());
                            return null;
                        })
                .when(users)
                .debitar(anyString(), any(), anyString());
    }

    Operacion nueva() {
        var p =
                checkout.iniciar(
                        "buyer",
                        new CheckoutRequest(
                                UUID.randomUUID().toString(), List.of(1L), MetodoPago.SALDO));
        return ops.findByPagoIdOrderById(p.getId()).get(0);
    }

    void action(Operacion o, MaquinaOperacion.Accion a, String actor) {
        service.accion(
                o.getId(),
                a,
                actor,
                actor.equals("admin") ? "admin" : "cliente",
                "Motivo de prueba",
                false);
    }

    void recibirEnCustodia(Operacion o) {
        action(o, RECIBIR_CUSTODIA, "admin");
    }

    void entregar(Operacion o) {
        recibirEnCustodia(o);
        action(o, ENTREGAR, "seller");
    }

    void vencer(Operacion o) {
        var x = ops.findById(o.getId()).orElseThrow();
        x.setVence(Instant.now().minusSeconds(1));
        ops.saveAndFlush(x);
        job.ejecutar();
    }

    EstadoOperacion estado(Operacion o) {
        return ops.findById(o.getId()).orElseThrow().getEstado();
    }

    void guardarActividad(
            String comprador,
            String vendedor,
            int skins,
            EstadoOperacion estado,
            boolean simulado) {
        var pago = new Pago();
        pago.setPedidoId("ACTIVIDAD-" + UUID.randomUUID());
        pago.setUsuarioId(comprador);
        pago.setFecha(java.time.LocalDateTime.now());
        pago.setMetodo(MetodoPago.SALDO);
        pago.setEstado(EstadoPago.APROBADO);
        pago.setMontoTotal(BigDecimal.valueOf(1000L * skins));
        pago.setSimulado(simulado);
        for (long id = 1; id <= skins; id++) {
            var o = new Operacion();
            o.setProductoId(id);
            o.setCompradorId(comprador);
            o.setVendedorId(vendedor);
            o.setNombre("Skin " + id);
            o.setPrecio(BigDecimal.valueOf(1000));
            o.setEstado(estado);
            if (estado == COMPLETADA) o.setCompletada(Instant.now());
            pago.agregarOperacion(o);
        }
        pagos.saveAndFlush(pago);
    }

    @Test
    void historialDeUsuarioFiltraYPaginaSoloParaAdministracion() throws Exception {
        guardarActividad("buyer", "seller", 10, COMPLETADA, false);
        guardarActividad("otra-cuenta", "buyer", 1, REEMBOLSADA, false);
        guardarActividad("otra-cuenta", "seller", 1, COMPLETADA, false);
        when(sessions.validate("admin"))
                .thenReturn(
                        new cl.skinspad.pago.stats.StatsUserClient.Identity(
                                "admin", "admin", false));
        when(sessions.validate("buyer"))
                .thenReturn(
                        new cl.skinspad.pago.stats.StatsUserClient.Identity(
                                "buyer", "cliente", false));
        String ruta = "/api/operaciones/usuario/buyer";

        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).header("Authorization", "Bearer buyer"))
                .andExpect(status().isForbidden());
        mvc.perform(get(ruta).header("Authorization", "Bearer admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(11))
                .andExpect(jsonPath("$.filas.length()").value(10))
                .andExpect(jsonPath("$.filas[0].vendedorId").value("buyer"));
        mvc.perform(get(ruta).param("pagina", "1").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.filas.length()").value(1));
        mvc.perform(get(ruta).param("tipo", "compras").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(10))
                .andExpect(jsonPath("$.filas[0].compradorId").value("buyer"));
        mvc.perform(get(ruta).param("tipo", "ventas").header("Authorization", "Bearer admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.filas[0].estado").value("REEMBOLSADA"))
                .andExpect(jsonPath("$.filas[0].compradorId").value("otra-cuenta"));
        mvc.perform(get(ruta).param("tipo", "otro").header("Authorization", "Bearer admin"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void verificaConDiezComprasOVentasCompletadasSinDuplicarUnPago() {
        guardarActividad("buyer", "otra-cuenta", 2, COMPLETADA, false);
        for (int i = 0; i < 4; i++) {
            guardarActividad("buyer", "otra-cuenta", 1, COMPLETADA, false);
            guardarActividad("otra-cuenta", "buyer", 1, COMPLETADA, false);
        }
        guardarActividad("otra-cuenta", "buyer", 1, REEMBOLSADA, false);
        guardarActividad("buyer", "otra-cuenta", 1, COMPLETADA, true);
        guardarActividad("buyer", "buyer", 1, COMPLETADA, false);
        assertTrue(ops.cuentasConActividadCompletada(10).isEmpty());

        var decima = nueva();
        entregar(decima);
        assertEquals(ENTREGADA, estado(decima));
        assertTrue(ops.cuentasConActividadCompletada(10).isEmpty());
        action(decima, RECIBIR, "buyer");
        action(decima, RECIBIR, "buyer");
        assertEquals(List.of("buyer"), ops.cuentasConActividadCompletada(10));
        verify(users).actualizarVerificacionPorActividad(List.of("buyer"));
    }

    Pago historico(EstadoPago estado, boolean liquidado) {
        var p = new Pago();
        p.setPedidoId("COMPRA-historica-" + UUID.randomUUID());
        p.setUsuarioId("buyer");
        p.setMetodo(MetodoPago.SALDO);
        p.setEstado(estado);
        p.setLiquidado(liquidado);
        p.setFecha(java.time.LocalDateTime.of(2026, 10, 1, 12, 0));
        p.setMontoTotal(BigDecimal.valueOf(3150));
        p = pagos.saveAndFlush(p);
        crearTablasAnteriores();
        guardarDetalleAnterior(p.getId(), 1L, BigDecimal.valueOf(1000));
        guardarDetalleAnterior(p.getId(), 2L, BigDecimal.valueOf(2000));
        when(catalog.buscar(1L))
                .thenReturn(
                        new CatalogoPagoClient.Skin(
                                1L, "seller", BigDecimal.valueOf(9999), "AK-47"));
        when(catalog.buscar(2L))
                .thenReturn(
                        new CatalogoPagoClient.Skin(2L, "seller", BigDecimal.valueOf(9999), "AWP"));
        return p;
    }

    void crearTablasAnteriores() {
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS pago_producto_ids (pago_id BIGINT NOT NULL, producto_ids BIGINT)");
        jdbc.execute(
                "CREATE TABLE IF NOT EXISTS pago_precios (pago_id BIGINT NOT NULL, producto_id BIGINT NOT NULL, precio_venta DECIMAL(15,2), PRIMARY KEY (pago_id, producto_id))");
    }

    void guardarDetalleAnterior(Long pagoId, Long productoId, BigDecimal precio) {
        jdbc.update("INSERT INTO pago_producto_ids VALUES (?, ?)", pagoId, productoId);
        jdbc.update("INSERT INTO pago_precios VALUES (?, ?, ?)", pagoId, productoId, precio);
    }

    void consolidarTablas() {
        detallePago.run(new DefaultApplicationArguments());
    }

    void importarHistoricos() {
        consolidarTablas();
        seed.run();
    }

    int tablasAnteriores() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='PUBLIC' AND table_name IN ('PAGO_PRODUCTO_IDS', 'PAGO_PRECIOS')",
                Integer.class);
    }

    @Test
    void seedBaseVaciaNoCreaComprasNiDinero() {
        seed.run();
        assertEquals(0, ops.count());
        assertEquals(0, ledger.count());
        verify(catalog, never()).buscar(anyLong());
        verify(users, never()).abonar(anyString(), any(), anyString());
    }

    @Test
    void actualizaElEnumAnteriorYPermiteRecibirUnaCompraYaPagada() {
        var o = nueva();
        var estadosAnteriores =
                Arrays.stream(EstadoOperacion.values())
                        .filter(e -> e != RECIBIDA_EN_CUSTODIA)
                        .map(e -> "'" + e.name() + "'")
                        .collect(java.util.stream.Collectors.joining(", "));
        jdbc.execute(
                "ALTER TABLE operaciones ALTER COLUMN estado ENUM("
                        + estadosAnteriores
                        + ") NOT NULL");
        consolidarTablas();
        consolidarTablas();
        recibirEnCustodia(o);
        assertEquals(RECIBIDA_EN_CUSTODIA, estado(o));
    }

    @Test
    void seedImportaHistoricoUnaVezSinReabonar() {
        var p = historico(EstadoPago.APROBADO, true);
        importarHistoricos();
        importarHistoricos();
        var lineas = ops.findByPagoIdOrderById(p.getId());
        assertEquals(0, tablasAnteriores());
        assertEquals(2, lineas.size());
        assertTrue(
                lineas.stream()
                        .allMatch(
                                o ->
                                        o.isHistorica()
                                                && o.getEstado() == COMPLETADA
                                                && !o.isRetenido()));
        assertEquals(
                3150, lineas.stream().mapToLong(o -> o.precioEnPesos() + o.getComision()).sum());
        assertEquals(150, lineas.stream().mapToLong(Operacion::getComision).sum());
        assertEquals(2, eventos.count());
        assertEquals(0, ledger.count());
        assertTrue(abonos.isEmpty());
        assertTrue(debitos.isEmpty());
        assertEquals(
                p.getFecha().atZone(java.time.ZoneId.of("America/Santiago")).toInstant(),
                lineas.get(0).getCreada());
    }

    @Test
    void seedPreparaPendienteSinCobrarNiCambiarReferencia() {
        var p = historico(EstadoPago.PENDIENTE, false);
        importarHistoricos();
        var guardado = pagos.findById(p.getId()).orElseThrow();
        assertTrue(guardado.getCustodia());
        assertEquals("RESERVAR", guardado.getEtapaCustodia());
        assertEquals(p.getPedidoId(), guardado.getPedidoId());
        assertTrue(
                ops.findByPagoIdOrderById(p.getId()).stream()
                        .allMatch(
                                o ->
                                        o.getEstado() == PAGO_PENDIENTE
                                                && !o.isHistorica()
                                                && o.getVence() != null));
        assertTrue(debitos.isEmpty());
        seed.run();
        assertEquals(2, ops.count());
    }

    @Test
    void seedConservaElDetalleSiCatalogoEstaCaido() {
        var p = historico(EstadoPago.APROBADO, true);
        var caida =
                new feign.FeignException.ServiceUnavailable(
                        "Catálogo temporalmente apagado",
                        feign.Request.create(
                                feign.Request.HttpMethod.GET,
                                "http://catalogo/api/productos/2",
                                Map.of(),
                                (byte[]) null,
                                java.nio.charset.StandardCharsets.UTF_8,
                                null),
                        null,
                        Map.of());
        when(catalog.buscar(2L)).thenThrow(caida);
        importarHistoricos();
        var guardado = pagos.findById(p.getId()).orElseThrow();
        assertEquals(0, tablasAnteriores());
        assertEquals(List.of(1L, 2L), guardado.getProductoIds());
        assertEquals(new BigDecimal("2000.00"), guardado.getPrecios().get(2L));
        assertTrue(
                guardado.getOperaciones().stream().allMatch(o -> CONGELADA.equals(o.getEstado())));
        assertEquals(0, eventos.count());
        doReturn(new CatalogoPagoClient.Skin(2L, "seller", BigDecimal.TEN, "AWP"))
                .when(catalog)
                .buscar(2L);
        seed.run();
        assertEquals(2, eventos.count());
        assertEquals(
                guardado.getOperaciones().stream().map(Operacion::getId).toList(),
                ops.findByPagoIdOrderById(p.getId()).stream().map(Operacion::getId).toList());
    }

    @Test
    void seedConservaPreciosDecimalesYAceptaPrecioDesconocido() {
        jdbc.execute("ALTER TABLE operaciones ALTER COLUMN precio BIGINT NOT NULL");
        jdbc.execute("ALTER TABLE operaciones ADD COLUMN url_intercambio VARCHAR(255)");
        var p = historico(EstadoPago.PENDIENTE, false);
        jdbc.update("DELETE FROM pago_precios WHERE pago_id=? AND producto_id=1", p.getId());
        jdbc.update(
                "UPDATE pago_precios SET precio_venta=1999.25 WHERE pago_id=? AND producto_id=2",
                p.getId());
        importarHistoricos();
        var guardado = pagos.findById(p.getId()).orElseThrow();
        assertEquals(List.of(1L, 2L), guardado.getProductoIds());
        assertEquals(Map.of(2L, new BigDecimal("1999.25")), guardado.getPrecios());
        assertTrue(
                guardado.getOperaciones().stream()
                        .allMatch(o -> o.getEstado() == CONGELADA && o.isHistorica()));
        assertNull(guardado.getCustodia());
        assertEquals(0, ledger.count());
        assertEquals(
                0,
                jdbc.queryForObject(
                        """
      SELECT COUNT(*) FROM information_schema.columns
      WHERE table_schema = 'PUBLIC' AND table_name = 'OPERACIONES' AND column_name = 'URL_INTERCAMBIO'
      """,
                        Integer.class));
    }

    @Test
    void seedRespetaImportacionManualPrevia() {
        var p = historico(EstadoPago.APROBADO, true);
        consolidarTablas();
        migracion.importar(p.getId());
        var o = ops.findByPagoIdOrderById(p.getId()).get(0);
        o.setCausa("REVISION_MANUAL");
        ops.saveAndFlush(o);
        migracion.importar(p.getId());
        assertEquals("REVISION_MANUAL", ops.findById(o.getId()).orElseThrow().getCausa());
        assertEquals(2, ops.count());
    }

    @Test
    void consolidacionRespetaUnaOperacionEnCustodiaYConservaSuHistorial() throws Exception {
        var o = nueva();
        long eventosAntes = eventos.count();
        long asientosAntes = ledger.count();
        crearTablasAnteriores();
        guardarDetalleAnterior(o.getPagoId(), o.getProductoId(), o.getPrecio());
        importarHistoricos();
        assertEquals(0, tablasAnteriores());
        assertEquals(o.getId(), ops.findByPagoIdOrderById(o.getPagoId()).get(0).getId());
        assertEquals(eventosAntes, eventos.count());
        assertEquals(asientosAntes, ledger.count());
        when(sessions.validate("buyer"))
                .thenReturn(
                        new cl.skinspad.pago.stats.StatsUserClient.Identity(
                                "buyer", "cliente", false));
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/api/pagos/" + o.getPagoId())
                                .header("Authorization", "Bearer buyer"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isOk())
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                                        "$.productoIds[0]")
                                .value(1))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                                        "$.precios.1")
                                .value(1000.0))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath(
                                        "$.operaciones")
                                .doesNotExist());
    }

    @Test
    void endpointsNoConfianEnHeadersYRechazanIdAjeno() throws Exception {
        var o = nueva();
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/api/operaciones/" + o.getId())
                                .header("X-Skins-Usuario", "buyer"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isUnauthorized());
        when(sessions.validate("otro"))
                .thenReturn(
                        new cl.skinspad.pago.stats.StatsUserClient.Identity(
                                "otro", "cliente", false));
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/api/operaciones/" + o.getId())
                                .header("Authorization", "Bearer otro"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isForbidden());
        when(sessions.validate("buyer"))
                .thenReturn(
                        new cl.skinspad.pago.stats.StatsUserClient.Identity(
                                "buyer", "cliente", false));
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/api/operaciones/" + o.getId() + "/aceptar")
                                .header("Authorization", "Bearer buyer"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isForbidden());
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                        "/api/operaciones/" + o.getId() + "/recibir-custodia")
                                .header("Authorization", "Bearer buyer"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isForbidden());
        mvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                        "/api/pagos/" + o.getPagoId())
                                .header("X-Skins-Usuario", "buyer"))
                .andExpect(
                        org.springframework.test.web.servlet.result.MockMvcResultMatchers.status()
                                .isUnauthorized());
    }

    @Test
    void estadisticasNoReconocenCustodiaComoIngreso() {
        when(sessions.validate("admin"))
                .thenReturn(
                        new cl.skinspad.pago.stats.StatsUserClient.Identity(
                                "admin", "admin", false));
        when(statsCatalog.products()).thenReturn(List.of());
        when(statsCatalog.categories()).thenReturn(List.of());
        when(sessions.users()).thenReturn(List.of());
        var o = nueva();
        var antes = stats.get("Bearer admin", null, null, false, null, null);
        assertEquals(0, antes.current().gross());
        assertEquals(
                1050,
                antes.custody().stream()
                        .filter(g -> g.key().equals("EN_CUSTODIA"))
                        .findFirst()
                        .orElseThrow()
                        .amount());
        entregar(o);
        action(o, RECIBIR, "buyer");
        var despues = stats.get("Bearer admin", null, null, false, null, null);
        assertEquals(1050, despues.current().gross());
        assertEquals(50, despues.current().commission());
        assertEquals(1, despues.current().units());
        assertEquals(
                despues.current().units(),
                despues.categories().stream().mapToLong(g -> g.count()).sum());
    }

    @Test
    void pendienteExternoAnteriorVenceSinAbono() {
        var p = historico(EstadoPago.PENDIENTE, false);
        p.setMetodo(MetodoPago.MERCADO_PAGO);
        jdbc.update(
                "UPDATE pago_precios SET precio_venta=1000 WHERE pago_id=? AND producto_id=2",
                p.getId());
        p.setMontoTotal(BigDecimal.valueOf(2100));
        pagos.saveAndFlush(p);
        importarHistoricos();
        service.pago(p.getId());
        var operaciones = ops.findByPagoIdOrderById(p.getId());
        assertEquals(2, operaciones.size());
        assertTrue(operaciones.stream().allMatch(o -> o.getEstado() == PAGO_PENDIENTE));
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> action(operaciones.get(0), CANCELAR, "admin"));
        operaciones.forEach(this::vencer);
        assertTrue(operaciones.stream().allMatch(o -> estado(o) == CANCELADA));
        assertTrue(abonos.isEmpty());
        assertTrue(debitos.isEmpty());
    }

    @Test
    void acreditaAlVendedorJustoCuandoMarcaLaEntrega() {
        var o = nueva();
        assertEquals(PAGO_RETENIDO, estado(o));
        assertEquals(1050, debitos.values().stream().mapToLong(Long::longValue).sum());
        assertThrows(IllegalStateException.class, () -> action(o, ENTREGAR, "seller"));
        assertThrows(IllegalStateException.class, () -> action(o, RECIBIR, "buyer"));
        recibirEnCustodia(o);
        assertEquals(RECIBIDA_EN_CUSTODIA, estado(o));
        assertTrue(abonos.isEmpty());
        assertThrows(IllegalStateException.class, () -> action(o, RECIBIR, "buyer"));
        action(o, ENTREGAR, "seller");
        assertEquals(ENTREGADA, estado(o));
        assertFalse(ops.findById(o.getId()).orElseThrow().isRetenido());
        assertEquals(Map.of("ESCROW-LIBERAR-" + o.getId(), 1000L), abonos);
        verify(users).abonar("seller", BigDecimal.valueOf(1000), "ESCROW-LIBERAR-" + o.getId());
        action(o, RECIBIR, "buyer");
        assertEquals(COMPLETADA, estado(o));
        assertEquals(3, ledger.count());
        assertEquals(1, abonos.size());
    }

    @Test
    void vendedorRechaza() {
        var o = nueva();
        action(o, RECHAZAR, "seller");
        assertEquals(REEMBOLSADA, estado(o));
        assertEquals(1050, abonos.values().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void vendedorNoResponde() {
        var o = nueva();
        vencer(o);
        assertEquals(REEMBOLSADA, estado(o));
    }

    @Test
    void vendedorNoEntrega() {
        var o = nueva();
        action(o, ACEPTAR, "seller");
        vencer(o);
        assertEquals(REEMBOLSADA, estado(o));
    }

    @Test
    void laEntregaMediadaEsperaLaConfirmacionSinLiberarDosVeces() {
        var o = nueva();
        entregar(o);
        assertNull(ops.findById(o.getId()).orElseThrow().getVence());
        job.ejecutar();
        assertEquals(ENTREGADA, estado(o));
        assertThrows(IllegalStateException.class, () -> action(o, DISPUTAR, "buyer"));
        assertEquals(1, abonos.size());
    }

    @Test
    void unaEntregaRegistradaAntesDelCambioConservaSuLiquidacion() {
        var o = nueva();
        o.setEstado(ENTREGADA);
        ops.saveAndFlush(o);
        assertTrue(abonos.isEmpty());
        action(o, RECIBIR, "buyer");
        assertEquals(COMPLETADA, estado(o));
        assertEquals(1, abonos.size());
    }

    @Test
    void disputaCompradorAntesDelAbonoDevuelveLaSkinYElSaldo() {
        var o = nueva();
        recibirEnCustodia(o);
        action(o, DISPUTAR, "buyer");
        action(o, RESOLVER_COMPRADOR, "admin");
        assertEquals(REEMBOLSADA, estado(o));
        verify(catalog).reservar(argThat(r -> "DEVOLVER_CUSTODIA".equals(r.accion())));
        assertEquals(Map.of("ESCROW-REEMBOLSO-" + o.getId(), 1050L), abonos);
    }

    @Test
    void resolverDisputaAFavorDelVendedorReanudaLaEntrega() {
        var o = nueva();
        recibirEnCustodia(o);
        action(o, DISPUTAR, "buyer");
        action(o, RESOLVER_VENDEDOR, "admin");
        assertEquals(RECIBIDA_EN_CUSTODIA, estado(o));
        assertTrue(abonos.isEmpty());
        action(o, ENTREGAR, "seller");
        assertEquals(ENTREGADA, estado(o));
    }

    @Test
    void congelarBloqueaJobYExigeMotivo() {
        var o = nueva();
        recibirEnCustodia(o);
        assertThrows(
                IllegalArgumentException.class,
                () -> service.accion(o.getId(), CONGELAR, "admin", "admin", "", false));
        action(o, CONGELAR, "admin");
        vencer(o);
        assertEquals(CONGELADA, estado(o));
        assertTrue(abonos.isEmpty());
    }

    @Test
    void propiedadYRol() {
        var o = nueva();
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> action(o, ACEPTAR, "otro"));
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> action(o, ACEPTAR, "admin"));
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> action(o, RECIBIR_CUSTODIA, "seller"));
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> action(o, CONGELAR, "seller"));
        entregar(o);
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> action(o, RECIBIR, "seller"));
    }

    void paralelo(Runnable task) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        try {
            var gate = new CountDownLatch(1);
            var a =
                    pool.submit(
                            () -> {
                                try {
                                    gate.await();
                                    task.run();
                                } catch (InterruptedException e) {
                                    throw new RuntimeException(e);
                                }
                            });
            var b =
                    pool.submit(
                            () -> {
                                try {
                                    gate.await();
                                    task.run();
                                } catch (InterruptedException e) {
                                    throw new RuntimeException(e);
                                }
                            });
            gate.countDown();
            a.get(15, TimeUnit.SECONDS);
            b.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void dobleLiberacion() throws Exception {
        var o = nueva();
        recibirEnCustodia(o);
        paralelo(() -> action(o, ENTREGAR, "seller"));
        assertEquals(1, abonos.size());
        assertEquals(3, ledger.count());
    }

    @Test
    void dobleReembolso() throws Exception {
        var o = nueva();
        paralelo(() -> action(o, RECHAZAR, "seller"));
        assertEquals(1, abonos.size());
        assertEquals(2, ledger.count());
    }

    @Test
    void recuperaAbonoConfirmadoConRespuestaPerdida() {
        var o = nueva();
        recibirEnCustodia(o);
        var once = new java.util.concurrent.atomic.AtomicBoolean();
        doAnswer(
                        x -> {
                            abonos.putIfAbsent(
                                    x.getArgument(2),
                                    ((BigDecimal) x.getArgument(1)).longValueExact());
                            if (!once.getAndSet(true))
                                throw new IllegalStateException("respuesta perdida");
                            return null;
                        })
                .when(users)
                .abonar(anyString(), any(), anyString());
        action(o, ENTREGAR, "seller");
        assertEquals(RECIBIDA_EN_CUSTODIA, estado(o));
        assertNotNull(ops.findById(o.getId()).orElseThrow().getAccionPendiente());
        assertThrows(IllegalStateException.class, () -> action(o, DISPUTAR, "buyer"));
        job.ejecutar();
        assertEquals(ENTREGADA, estado(o));
        assertEquals(1, abonos.size());
        assertEquals(3, ledger.count());
    }

    @Test
    void comisionSeDistribuyeSinPerderPesos() {
        var p =
                checkout.iniciar(
                        "buyer", new CheckoutRequest("multi", List.of(1L, 2L), MetodoPago.SALDO));
        var lista = ops.findByPagoIdOrderById(p.getId());
        assertEquals(
                p.getMontoTotal().longValueExact(),
                lista.stream().mapToLong(o -> o.precioEnPesos() + o.getComision()).sum());
        assertEquals(1, debitos.size());
    }

    @Test
    void pagoSimuladoYaRegistradoPuedeCerrarseSinMovimientosDeSaldo() {
        var anterior = historico(EstadoPago.PENDIENTE, false);
        anterior.setMetodo(MetodoPago.TRANSFERENCIA);
        anterior.setSimulado(true);
        jdbc.update(
                "UPDATE pago_precios SET precio_venta=1000 WHERE pago_id=? AND producto_id=2",
                anterior.getId());
        anterior.setMontoTotal(BigDecimal.valueOf(2100));
        pagos.saveAndFlush(anterior);
        importarHistoricos();
        var p =
                checkout.iniciar(
                        "buyer",
                        new CheckoutRequest(
                                anterior.getPedidoId().substring("COMPRA-".length()),
                                List.of(1L, 2L),
                                MetodoPago.TRANSFERENCIA));
        assertTrue(p.getSimulado());
        assertEquals(EstadoPago.APROBADO, p.getEstado());
        var lista = ops.findByPagoIdOrderById(p.getId());
        assertEquals(2, lista.size());
        assertTrue(lista.stream().allMatch(o -> o.getEstado() == PAGO_RETENIDO && !o.isRetenido()));
        var entregada = lista.get(0);
        entregar(entregada);
        action(entregada, RECIBIR, "buyer");
        assertEquals(COMPLETADA, estado(entregada));
        var rechazada = lista.get(1);
        action(rechazada, RECHAZAR, "seller");
        assertEquals(REEMBOLSADA, estado(rechazada));
        assertEquals(0, ledger.count());
        assertTrue(abonos.isEmpty());
        assertTrue(debitos.isEmpty());
        assertTrue(ops.findVentasLiquidadasDeVendedor("seller").isEmpty());
        assertTrue(
                ops.findByEstadoAndCompletadaGreaterThanEqual(
                                COMPLETADA, Instant.now().minusSeconds(600))
                        .isEmpty());
    }

    @Test
    void rechazaMetodosQueNoEstanHabilitados() {
        for (var metodo : List.of(MetodoPago.TRANSFERENCIA, MetodoPago.MERCADO_PAGO)) {
            var compra = new CheckoutRequest("mezclada-" + metodo, List.of(1L, 100L), metodo);
            assertThrows(IllegalArgumentException.class, () -> checkout.iniciar("buyer", compra));
        }
        verifyNoInteractions(catalog, users);
        assertEquals(0, pagos.count());
    }

    @Test
    void tarjetaSimuladaCompletaCustodiaConSaldoInsuficiente() {
        when(users.buscar("buyer")).thenReturn(new UsuarioRemoto("buyer", BigDecimal.ZERO, false));
        var solicitud = new CheckoutRequest("tarjeta-simulada", List.of(1L), MetodoPago.TARJETA);
        var pago = checkout.iniciar("buyer", solicitud);
        assertEquals(pago.getId(), checkout.iniciar("buyer", solicitud).getId());
        assertEquals(1, pagos.count());
        assertEquals(EstadoPago.APROBADO, pago.getEstado());
        assertTrue(pago.getSimulado());
        assertEquals(1050, pago.getMontoTotal().longValueExact());

        var operacion = ops.findByPagoIdOrderById(pago.getId()).get(0);
        assertEquals(PAGO_RETENIDO, operacion.getEstado());
        assertFalse(operacion.isRetenido());
        entregar(operacion);
        action(operacion, RECIBIR, "buyer");
        assertEquals(COMPLETADA, estado(operacion));
        assertEquals(0, ledger.count());
        assertTrue(debitos.isEmpty());
        assertTrue(abonos.isEmpty());
        assertTrue(ops.findVentasLiquidadasDeVendedor("seller").isEmpty());
    }

    @Test
    void informaMediosDisponiblesSoloAClientes() throws Exception {
        var cliente =
                new cl.skinspad.pago.stats.StatsUserClient.Identity("buyer", "cliente", false);
        var admin = new cl.skinspad.pago.stats.StatsUserClient.Identity("admin", "admin", false);
        when(sessions.validate("buyer")).thenReturn(cliente);
        when(sessions.validate("admin")).thenReturn(admin);
        mvc.perform(get("/api/pagos/metodos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/pagos/metodos").header("Authorization", "Bearer admin"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pagos/metodos").header("Authorization", "Bearer buyer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("SALDO"))
                .andExpect(jsonPath("$[1]").value("TARJETA"));
    }

    @Test
    void recargaConTarjetaUsaLaCuentaAutenticadaYLaMismaReferenciaAlReintentar() throws Exception {
        var cliente =
                new cl.skinspad.pago.stats.StatsUserClient.Identity("buyer", "cliente", false);
        var admin = new cl.skinspad.pago.stats.StatsUserClient.Identity("admin", "admin", false);
        when(sessions.validate("buyer")).thenReturn(cliente);
        when(sessions.validate("admin")).thenReturn(admin);
        String ruta = "/api/pagos/recargas";
        UUID id = UUID.randomUUID();
        String solicitud = "{\"monto\":1000,\"solicitudId\":\"" + id + "\"}";
        mvc.perform(post(ruta).contentType("application/json").content(solicitud))
                .andExpect(status().isUnauthorized());
        mvc.perform(
                        post(ruta)
                                .header("Authorization", "Bearer admin")
                                .contentType("application/json")
                                .content(solicitud))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post(ruta)
                                .header("Authorization", "Bearer buyer")
                                .contentType("application/json")
                                .content(solicitud.replace("1000", "1.50")))
                .andExpect(status().isBadRequest());
        for (int intento = 0; intento < 2; intento++) {
            mvc.perform(
                            post(ruta)
                                    .header("Authorization", "Bearer buyer")
                                    .header("X-Skins-Usuario", "seller")
                                    .contentType("application/json")
                                    .content(solicitud))
                    .andExpect(status().isNoContent());
        }
        verify(users, times(2)).abonar("buyer", BigDecimal.valueOf(1000), "RECARGA-TARJETA-" + id);
        assertEquals(Map.of("RECARGA-TARJETA-" + id, 1000L), abonos);
        assertEquals(0, pagos.count());

        org.springframework.test.util.ReflectionTestUtils.setField(
                checkout, "tarjetaSimulada", false);
        try {
            mvc.perform(
                            post(ruta)
                                    .header("Authorization", "Bearer buyer")
                                    .contentType("application/json")
                                    .content(solicitud))
                    .andExpect(status().isBadRequest());
        } finally {
            org.springframework.test.util.ReflectionTestUtils.setField(
                    checkout, "tarjetaSimulada", true);
        }
    }

    @Test
    void unaCotizacionDeOtraPublicacionNoCreaUnPago() {
        doReturn(
                        List.of(
                                new CatalogoPagoClient.Skin(
                                        2L, "seller", BigDecimal.valueOf(1000), "Skin 2")))
                .when(catalog)
                .reservar(any());
        assertThrows(
                IllegalStateException.class,
                () ->
                        checkout.iniciar(
                                "buyer",
                                new CheckoutRequest(
                                        "cotizacion-ajena", List.of(1L), MetodoPago.SALDO)));
        assertEquals(0, pagos.count());
        assertEquals(0, ops.count());
        assertTrue(debitos.isEmpty());
    }
}
