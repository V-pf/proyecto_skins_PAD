package cl.skinspad.pago.config;

import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.ConsultaHistorica;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.datosprueba.PrecargaConDependencias;
import cl.skinspad.pago.client.UsuarioClient;
import cl.skinspad.pago.domain.EstadoPago;
import cl.skinspad.pago.domain.MetodoPago;
import cl.skinspad.pago.domain.Pago;
import cl.skinspad.pago.escrow.AsientoCustodia;
import cl.skinspad.pago.escrow.AsientoRepository;
import cl.skinspad.pago.escrow.EstadoOperacion;
import cl.skinspad.pago.escrow.EventoOperacion;
import cl.skinspad.pago.escrow.EventoRepository;
import cl.skinspad.pago.escrow.MaquinaOperacion;
import cl.skinspad.pago.escrow.Operacion;
import cl.skinspad.pago.escrow.VerificacionActividad;
import cl.skinspad.pago.repository.PagoRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@CargarDatosHistoricos
class PagoHistoricoSeed extends PrecargaConDependencias {
    private final String catalogoUrl;
    private final PagoRepository pagos;
    private final EventoRepository eventos;
    private final AsientoRepository asientos;
    private final UsuarioClient usuarios;
    private final VerificacionActividad verificacion;
    private final TransactionTemplate transaccion;
    private final long horasAceptacion;

    PagoHistoricoSeed(
            @Value("${CATALOGO_URL:http://localhost:8081}") String catalogoUrl,
            PagoRepository pagos,
            EventoRepository eventos,
            AsientoRepository asientos,
            UsuarioClient usuarios,
            VerificacionActividad verificacion,
            TransactionTemplate transaccion,
            @Value("${escrow.aceptacion-horas:24}") long horasAceptacion) {
        this.catalogoUrl = catalogoUrl;
        this.pagos = pagos;
        this.eventos = eventos;
        this.asientos = asientos;
        this.usuarios = usuarios;
        this.verificacion = verificacion;
        this.transaccion = transaccion;
        this.horasAceptacion = horasAceptacion;
    }

    @Override
    protected boolean cargarDatos() {
        var existentes =
                pagos
                        .findByPedidoIdStartingWithOrderByPedidoIdAsc(DatosHistoricos.PREFIJO_PAGO)
                        .stream()
                        .map(Pago::getPedidoId)
                        .collect(Collectors.toSet());
        var pendientes =
                DatosHistoricos.COMPRAS.stream()
                        .filter(c -> !existentes.contains(c.referencia()))
                        .toList();
        if (pendientes.isEmpty()) return true;

        var publicaciones = ConsultaHistorica.publicaciones(catalogoUrl);
        if (pendientes.stream().anyMatch(compra -> !publicaciones.containsKey(compra.codigo())))
            return false;
        for (var compra : pendientes) {
            transaccion.executeWithoutResult(
                    estado -> {
                        if (pagos.findByPedidoId(compra.referencia()).isEmpty()) {
                            registrar(compra, publicaciones.get(compra.codigo()));
                        }
                    });
        }
        verificacion.sincronizar();
        return true;
    }

    private void registrar(
            DatosHistoricos.Compra compra, ConsultaHistorica.Publicacion publicacion) {
        var fecha = publicacion.fechaCreacion().plusHours(2).withNano(0);
        Instant inicio = fecha.atZone(DatosHistoricos.ZONA).toInstant();
        var estado = EstadoOperacion.valueOf(compra.estado().name());
        long comision = (long) compra.precio() * 500 / 10000;
        var monto = BigDecimal.valueOf(compra.precio() + comision);
        var metodo = metodo(compra);
        boolean cobrada =
                estado != EstadoOperacion.PAGO_PENDIENTE && estado != EstadoOperacion.CANCELADA;

        var pago = new Pago();
        pago.setUsuarioId(compra.comprador().id());
        pago.setPedidoId(compra.referencia());
        pago.setMontoTotal(monto);
        pago.setMetodo(metodo);
        pago.setFecha(fecha);
        pago.setCuotas(1);
        pago.setCustodia(true);
        pago.setSimulado(false);
        pago.setEtapaCustodia("LISTO");
        pago.setLiquidado(MaquinaOperacion.terminal(estado));
        pago.setEstado(
                switch (estado) {
                    case PAGO_PENDIENTE -> EstadoPago.PENDIENTE;
                    case CANCELADA -> EstadoPago.RECHAZADO;
                    case REEMBOLSADA -> EstadoPago.REEMBOLSADO;
                    default -> EstadoPago.APROBADO;
                });
        if (cobrada && metodo != MetodoPago.SALDO)
            pago.setReferenciaExterna("PRUEBA-" + compra.codigo());

        var operacion = new Operacion();
        operacion.setProductoId(publicacion.id());
        operacion.setCompradorId(compra.comprador().id());
        operacion.setVendedorId(compra.vendedor().id());
        operacion.setNombre(compra.skin().nombre());
        operacion.setPrecio(BigDecimal.valueOf(compra.precio()));
        operacion.setComision(comision);
        operacion.setEstado(estado);
        operacion.setRetenido(compra.retenida());
        operacion.setCreada(inicio);
        operacion.setActualizada(inicio);
        if (estado == EstadoOperacion.PAGO_RETENIDO) {
            operacion.setVence(Instant.now().plus(Duration.ofHours(horasAceptacion)));
        }
        pago.agregarOperacion(operacion);
        pagos.saveAndFlush(pago);

        // Las referencias estables permiten reintentar si cae la comunicación después de mover el
        // saldo.
        if (cobrada && metodo == MetodoPago.SALDO) {
            usuarios.debitar(
                    compra.comprador().id(), monto, compra.referencia(), fecha.plusMinutes(10));
        }
        registrarHistorial(compra, operacion, cobrada, inicio, fecha, monto);
    }

    private MetodoPago metodo(DatosHistoricos.Compra compra) {
        return switch (compra.estado()) {
            case PAGO_PENDIENTE -> MetodoPago.TARJETA;
            case COMPLETADA ->
                    switch (Integer.parseInt(compra.codigo().substring(1)) % 5) {
                        case 0, 1 -> MetodoPago.TARJETA;
                        case 2 -> MetodoPago.MERCADO_PAGO;
                        default -> MetodoPago.SALDO;
                    };
            default -> MetodoPago.SALDO;
        };
    }

    private void registrarHistorial(
            DatosHistoricos.Compra compra,
            Operacion operacion,
            boolean cobrada,
            Instant inicio,
            LocalDateTime fecha,
            BigDecimal monto) {
        String comprador = compra.comprador().id();
        String vendedor = compra.vendedor().id();
        evento(
                operacion,
                comprador,
                "CREAR",
                EstadoOperacion.PAGO_PENDIENTE,
                "Compra con custodia",
                inicio);
        if (cobrada) {
            Instant retencion = inicio.plusSeconds(600);
            evento(
                    operacion,
                    "SISTEMA",
                    "VERIFICAR",
                    EstadoOperacion.PAGO_RETENIDO,
                    "Fondos recibidos en custodia",
                    retencion);
            asientos.save(
                    new AsientoCustodia(
                            operacion, "RETENCION", monto.longValueExact(), comprador, retencion));
        }
        if (compra.enCustodia() || compra.vendida()) {
            evento(
                    operacion,
                    DatosHistoricos.PERSONAL,
                    "RECIBIR_CUSTODIA",
                    EstadoOperacion.RECIBIDA_EN_CUSTODIA,
                    "El personal recibió la skin",
                    inicio.plusSeconds(2400));
        }
        if (compra.vendida()) {
            Instant entrega = inicio.plusSeconds(3900);
            usuarios.abonar(
                    vendedor,
                    operacion.getPrecio(),
                    "ABONO-HIST-" + compra.codigo(),
                    fecha.plusMinutes(65));
            asientos.save(
                    new AsientoCustodia(
                            operacion, "LIBERACION", compra.precio(), vendedor, entrega));
            asientos.save(
                    new AsientoCustodia(
                            operacion, "COMISION", operacion.getComision(), vendedor, entrega));
            evento(
                    operacion,
                    vendedor,
                    "ENTREGAR",
                    EstadoOperacion.ENTREGADA,
                    "Skin entregada al comprador",
                    entrega);
        }
        switch (compra.estado()) {
            case COMPLETADA -> {
                Instant confirmacion = inicio.plusSeconds(5700);
                operacion.setCompletada(confirmacion);
                evento(
                        operacion,
                        comprador,
                        "RECIBIR",
                        EstadoOperacion.COMPLETADA,
                        "Recepción confirmada",
                        confirmacion);
            }
            case EN_DISPUTA ->
                    evento(
                            operacion,
                            comprador,
                            "DISPUTAR",
                            EstadoOperacion.EN_DISPUTA,
                            "El comprador solicitó revisar el intercambio",
                            inicio.plusSeconds(3600));
            case REEMBOLSADA -> {
                Instant devolucion = inicio.plusSeconds(3600);
                usuarios.abonar(
                        comprador, monto, "REEMBOLSO-HIST-" + compra.codigo(), fecha.plusHours(1));
                asientos.save(
                        new AsientoCustodia(
                                operacion,
                                "REEMBOLSO",
                                monto.longValueExact(),
                                vendedor,
                                devolucion));
                operacion.setCausa("RECHAZADA_POR_VENDEDOR");
                evento(
                        operacion,
                        vendedor,
                        "RECHAZAR",
                        EstadoOperacion.REEMBOLSADA,
                        "Se devolvieron los fondos",
                        devolucion);
            }
            case CANCELADA -> {
                operacion.setCausa("CANCELAR");
                evento(
                        operacion,
                        comprador,
                        "CANCELAR",
                        EstadoOperacion.CANCELADA,
                        "Cancelada antes de pagar",
                        inicio.plusSeconds(900));
            }
            default -> {}
        }
    }

    private void evento(
            Operacion operacion,
            String actor,
            String accion,
            EstadoOperacion estado,
            String motivo,
            Instant fecha) {
        eventos.save(new EventoOperacion(operacion, actor, accion, estado, motivo, fecha));
        operacion.setActualizada(fecha);
    }
}
