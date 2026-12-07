package cl.skinspad.catalogo.config;

import cl.skinspad.catalogo.domain.Categoria;
import cl.skinspad.catalogo.domain.EstadoProducto;
import cl.skinspad.catalogo.domain.Producto;
import cl.skinspad.catalogo.repository.CategoriaRepository;
import cl.skinspad.catalogo.repository.ProductoRepository;
import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.ConsultaHistorica;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.datosprueba.PrecargaConDependencias;
import java.math.BigDecimal;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

@Component
@CargarDatosHistoricos
class CatalogoHistoricoSeed extends PrecargaConDependencias {
    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final TransactionTemplate transaccion;
    private final RestClient inventario;
    private final InternalApiKey clave;

    CatalogoHistoricoSeed(
            ProductoRepository productos,
            CategoriaRepository categorias,
            TransactionTemplate transaccion,
            @Value("${INVENTARIO_SERVICE_URL:http://127.0.0.1:8092}") String url,
            InternalApiKey clave) {
        this.productos = productos;
        this.categorias = categorias;
        this.transaccion = transaccion;
        this.inventario = ConsultaHistorica.cliente(url);
        this.clave = clave;
    }

    @Override
    protected boolean cargarDatos() {
        var existentes =
                productos
                        .findByDescripcionStartingWith(DatosHistoricos.PREFIJO_PUBLICACION)
                        .stream()
                        .map(Producto::getDescripcion)
                        .collect(Collectors.toSet());
        var pendientes =
                DatosHistoricos.PUBLICACIONES.stream()
                        .filter(publicacion -> !existentes.contains(publicacion.descripcion()))
                        .toList();
        if (pendientes.isEmpty()) return true;

        Map<String, Long> referencias =
                inventario
                        .get()
                        .uri("/interno/inventario/historicos")
                        .header("X-Skins-Internal", clave.value())
                        .retrieve()
                        .body(new ParameterizedTypeReference<>() {});
        if (referencias == null
                || pendientes.stream().anyMatch(p -> !referencias.containsKey(p.assetId())))
            return false;

        transaccion.executeWithoutResult(
                estado -> {
                    for (var publicacion : pendientes) {
                        Long item = referencias.get(publicacion.assetId());
                        if (!productos.existsByInventarioId(item))
                            productos.save(publicacion(publicacion, item));
                    }
                });
        return true;
    }

    private Producto publicacion(DatosHistoricos.Publicacion datos, Long item) {
        var skin = datos.skin();
        var producto = new Producto();
        producto.setVendedorId(datos.vendedor().id());
        producto.setVendedor(datos.vendedor().usuario());
        producto.setInventarioId(item);
        producto.setCategoria(
                categorias
                        .findByNombreIgnoreCase(skin.categoria())
                        .orElseGet(
                                () ->
                                        categorias.save(
                                                new Categoria(
                                                        null,
                                                        skin.categoria(),
                                                        "Categoría de skins: " + skin.tipo(),
                                                        true))));
        producto.setNombre(skin.nombre());
        producto.setDescripcion(datos.descripcion());
        producto.setTipo(skin.tipo());
        producto.setGrado(skin.grado());
        producto.setDesgaste(skin.desgaste());
        producto.setStattrak(skin.stattrak());
        producto.setFloatValor(skin.flotante());
        producto.setPrecio(BigDecimal.valueOf(datos.precio()));
        producto.setFechaCreacion(datos.fechaCreacion());
        producto.setReservaPago(datos.reserva());
        producto.setEstado(EstadoProducto.valueOf(datos.estado()));
        if (producto.getEstado() == EstadoProducto.VENDIDO) producto.registrarVentaTransferida();
        if (producto.getEstado() == EstadoProducto.RECHAZADO) {
            producto.setRevisionApta(false);
            producto.setMotivoRechazo("La información de la publicación requiere corrección.");
        }
        if (producto.getEstado() == EstadoProducto.ELIMINADO) {
            producto.setMotivoRechazo("El vendedor retiró la publicación.");
        }
        return producto;
    }
}
