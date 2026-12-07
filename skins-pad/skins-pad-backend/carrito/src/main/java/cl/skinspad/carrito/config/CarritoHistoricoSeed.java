package cl.skinspad.carrito.config;

import cl.skinspad.carrito.domain.Carrito;
import cl.skinspad.carrito.domain.ItemCarrito;
import cl.skinspad.carrito.repository.CarritoRepository;
import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.ConsultaHistorica;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.datosprueba.PrecargaConDependencias;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@CargarDatosHistoricos
class CarritoHistoricoSeed extends PrecargaConDependencias {
    private static final Map<DatosHistoricos.Cuenta, List<String>> CARRITOS =
            Map.of(
                    DatosHistoricos.CAMILA, List.of("CAT-AK", "CAT-AWP"),
                    DatosHistoricos.SOFIA, List.of("CAT-M4"));

    private final String catalogoUrl;
    private final CarritoRepository carritos;
    private final TransactionTemplate transaccion;

    CarritoHistoricoSeed(
            @Value("${CATALOGO_URL:http://localhost:8081}") String catalogoUrl,
            CarritoRepository carritos,
            TransactionTemplate transaccion) {
        this.catalogoUrl = catalogoUrl;
        this.carritos = carritos;
        this.transaccion = transaccion;
    }

    @Override
    protected boolean cargarDatos() {
        var pendientes =
                CARRITOS.entrySet().stream()
                        .filter(
                                e ->
                                        carritos.findTopByUsuarioIdOrderByFechaCreacionDesc(
                                                        e.getKey().id())
                                                .isEmpty())
                        .toList();
        if (pendientes.isEmpty()) return true;

        var publicaciones = ConsultaHistorica.publicaciones(catalogoUrl);
        if (pendientes.stream()
                .flatMap(e -> e.getValue().stream())
                .anyMatch(c -> !publicaciones.containsKey(c))) {
            return false;
        }
        transaccion.executeWithoutResult(
                estado -> {
                    for (var entrada : pendientes) {
                        if (carritos.findTopByUsuarioIdOrderByFechaCreacionDesc(
                                        entrada.getKey().id())
                                .isPresent()) continue;
                        var productos =
                                entrada.getValue().stream()
                                        .map(publicaciones::get)
                                        .filter(p -> "ACTIVO".equals(p.estado()))
                                        .toList();
                        if (!productos.isEmpty())
                            carritos.save(carrito(entrada.getKey().id(), productos));
                    }
                });
        return true;
    }

    private Carrito carrito(String cuenta, List<ConsultaHistorica.Publicacion> productos) {
        var carrito = new Carrito();
        carrito.setUsuarioId(cuenta);
        carrito.setFechaCreacion(
                productos.stream()
                        .map(ConsultaHistorica.Publicacion::fechaCreacion)
                        .max(Comparator.naturalOrder())
                        .orElseThrow()
                        .plusHours(1));
        for (var producto : productos) {
            var item = new ItemCarrito();
            item.setProductoId(producto.id());
            item.setNombreItem(producto.nombre());
            item.setPrecio(producto.precio());
            item.setCarrito(carrito);
            carrito.getItems().add(item);
        }
        return carrito;
    }
}
