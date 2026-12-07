package cl.skinspad.pago.escrow;

import cl.skinspad.pago.stats.StatsUserClient;
import cl.skinspad.pago.repository.PagoRepository;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/operaciones")
@RequiredArgsConstructor
public class OperacionController {
    private static final int TAMANO_HISTORIAL = 10;
    private final OperacionRepository operaciones;
    private final EventoRepository eventos;
    private final PagoRepository pagos;
    private final CustodiaService service;
    private final StatsUserClient users;

    public record Peticion(String motivo) {}

    public record Vista(
            Operacion operacion,
            List<EventoOperacion> eventos,
            String metodo,
            boolean pagoAtascado,
            boolean simulado) {}

    public record HistorialUsuario(
            List<ResumenOperacionUsuario> filas, long total, int pagina, int tamano) {}

    private StatsUserClient.Identity identidad(String auth) {
        if (auth == null || !auth.startsWith("Bearer "))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        StatsUserClient.Identity u;
        try {
            u = users.validate(auth.substring(7));
        } catch (feign.FeignException e) {
            throw new ResponseStatusException(
                    e.status() < 0 || e.status() >= 500
                            ? HttpStatus.SERVICE_UNAVAILABLE
                            : HttpStatus.UNAUTHORIZED);
        }
        if (u.suspendido()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return u;
    }

    private boolean admin(StatsUserClient.Identity u) {
        return "admin".equals(u.rol());
    }

    private void acceso(Operacion o, StatsUserClient.Identity u) {
        if (!admin(u) && !u.id().equals(o.getCompradorId()) && !u.id().equals(o.getVendedorId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private Vista vista(Operacion o) {
        var p = pagos.findById(o.getPagoId()).orElseThrow();
        return new Vista(
                o,
                eventos.findByOperacionIdOrderById(o.getId()),
                p.getMetodo().name(),
                p.getErrorCustodia() != null,
                Boolean.TRUE.equals(p.getSimulado()));
    }

    @GetMapping
    public List<Vista> listar(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestParam(defaultValue = "compras") String vista,
            @RequestParam(required = false) EstadoOperacion estado) {
        var u = identidad(auth);
        List<Operacion> os;
        if (admin(u)) {
            os = operaciones.findAll();
            if (!vista.equals("historial")) {
                os =
                        os.stream()
                                .filter(
                                        o ->
                                                !o.isHistorica()
                                                        && ((!MaquinaOperacion.terminal(
                                                                                o.getEstado())
                                                                        && o.getEstado()
                                                                                != EstadoOperacion
                                                                                        .PAGO_PENDIENTE)
                                                                || !o.isSincronizado()
                                                                || pagos.findById(o.getPagoId())
                                                                                .orElseThrow()
                                                                                .getErrorCustodia()
                                                                        != null))
                                .toList();
            }
        } else
            os =
                    vista.equals("ventas")
                            ? operaciones.findByVendedorIdOrderByIdDesc(u.id()).stream()
                                    .filter(o -> o.getEstado() != EstadoOperacion.PAGO_PENDIENTE)
                                    .toList()
                            : operaciones.findByCompradorIdOrderByIdDesc(u.id());
        return os.stream()
                .filter(o -> estado == null || o.getEstado() == estado)
                .sorted(Comparator.comparing(Operacion::getId).reversed())
                .map(this::vista)
                .toList();
    }

    @GetMapping("/usuario/{usuarioId}")
    public HistorialUsuario historialUsuario(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @PathVariable String usuarioId,
            @RequestParam(defaultValue = "todas") String tipo,
            @RequestParam(defaultValue = "0") int pagina) {
        if (!admin(identidad(auth))) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!Set.of("todas", "compras", "ventas").contains(tipo)) {
            throw new IllegalArgumentException("Tipo de operación inválido.");
        }
        if (pagina < 0 || pagina > Integer.MAX_VALUE / TAMANO_HISTORIAL) {
            throw new IllegalArgumentException("Página inválida.");
        }
        var historial =
                operaciones.historialUsuario(
                        usuarioId,
                        !tipo.equals("ventas"),
                        !tipo.equals("compras"),
                        PageRequest.of(pagina, TAMANO_HISTORIAL));
        return new HistorialUsuario(
                historial.getContent(),
                historial.getTotalElements(),
                historial.getNumber(),
                historial.getSize());
    }

    @GetMapping("/{id}")
    public Vista obtener(
            @PathVariable Long id,
            @RequestHeader(value = "Authorization", required = false) String auth) {
        var o =
                operaciones
                        .findById(id)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        acceso(o, identidad(auth));
        return vista(o);
    }

    @PostMapping("/{id}/{accion}")
    public Vista accion(
            @PathVariable Long id,
            @PathVariable String accion,
            @RequestHeader(value = "Authorization", required = false) String auth,
            @RequestBody(required = false) Peticion body) {
        var u = identidad(auth);
        var o =
                operaciones
                        .findById(id)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        acceso(o, u);
        var a =
                switch (accion) {
                    case "aceptar" -> MaquinaOperacion.Accion.ACEPTAR;
                    case "rechazar" -> MaquinaOperacion.Accion.RECHAZAR;
                    case "recibir-custodia" -> MaquinaOperacion.Accion.RECIBIR_CUSTODIA;
                    case "entregar" -> MaquinaOperacion.Accion.ENTREGAR;
                    case "recibir" -> MaquinaOperacion.Accion.RECIBIR;
                    case "disputar" -> MaquinaOperacion.Accion.DISPUTAR;
                    case "congelar" -> MaquinaOperacion.Accion.CONGELAR;
                    case "resolver-comprador" -> MaquinaOperacion.Accion.RESOLVER_COMPRADOR;
                    case "resolver-vendedor" -> MaquinaOperacion.Accion.RESOLVER_VENDEDOR;
                    case "cancelar" -> MaquinaOperacion.Accion.CANCELAR;
                    default -> throw new IllegalArgumentException("Acción inválida");
                };
        if (a == MaquinaOperacion.Accion.CONGELAR
                && admin(u)
                && o.getEstado() != EstadoOperacion.EN_DISPUTA) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        service.accion(id, a, u.id(), u.rol(), body == null ? null : body.motivo(), false);
        return vista(operaciones.findById(id).orElseThrow());
    }
}
