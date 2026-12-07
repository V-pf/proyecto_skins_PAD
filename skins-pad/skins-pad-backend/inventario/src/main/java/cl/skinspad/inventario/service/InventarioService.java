package cl.skinspad.inventario.service;

import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.inventario.client.ServiciosInternos;
import cl.skinspad.inventario.domain.ItemInventario;
import cl.skinspad.inventario.repository.ItemInventarioRepository;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InventarioService {
    private final ItemInventarioRepository items;
    private final ServiciosInternos servicios;

    public record ItemVista(ItemInventario item, String estadoPublicacion, boolean publicable) {}

    public record Inventario(List<ItemVista> items) {}

    public enum MovimientoCustodia {
        RECIBIR,
        ENTREGAR,
        DEVOLVER
    }

    @Transactional(readOnly = true)
    public Map<String, Long> referenciasHistoricas() {
        Map<String, Long> referencias = new HashMap<>();
        for (var item : items.findByAssetIdStartingWith(DatosHistoricos.PREFIJO_ITEM)) {
            referencias.put(item.getAssetId(), item.getId());
        }
        return referencias;
    }

    @Transactional(readOnly = true)
    public Inventario consultar(String usuarioId) {
        var visibles =
                items.findByUsuarioIdOrderById(usuarioId).stream()
                        .filter(item -> item.getReferenciaCustodia() == null)
                        .toList();
        var estados = new HashMap<Long, ServiciosInternos.Publicacion>();
        if (!visibles.isEmpty())
            servicios.estados(usuarioId).forEach(p -> estados.put(p.itemId(), p));
        var listado = new java.util.ArrayList<ItemVista>();
        for (var item : visibles) {
            var publicacion = estados.get(item.getId());
            Long ultimaVenta = item.getUltimaVentaProductoId();
            if (ultimaVenta != null
                    && publicacion != null
                    && publicacion.productoId() <= ultimaVenta) {
                publicacion = null;
            }
            if (publicacion == null && item.getProductoOrigenId() != null && ultimaVenta == null)
                continue;
            if (publicacion != null && "VENDIDO".equals(publicacion.estado())) continue;
            item.setProductoId(publicacion == null ? null : publicacion.productoId());
            listado.add(
                    new ItemVista(
                            item,
                            publicacion == null ? null : publicacion.estado(),
                            disponible(item) && (publicacion == null || publicacion.libre())));
        }
        return new Inventario(listado);
    }

    public ItemInventario itemDe(String usuarioId, Long id) {
        return items.findById(id)
                .filter(i -> usuarioId.equals(i.getUsuarioId()))
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "El ítem no pertenece a tu inventario."));
    }

    public ItemInventario verificarDisponible(String usuarioId, Long id) {
        var item = itemDe(usuarioId, id);
        if (!disponible(item)) {
            throw new IllegalStateException("El ítem no está disponible para vender.");
        }
        return item;
    }

    private boolean disponible(ItemInventario item) {
        return item.isPresente()
                && item.isIntercambiable()
                && item.getReferenciaCustodia() == null
                && (item.getTipo() != null || item.getProductoOrigenId() != null);
    }

    @Transactional
    public void moverCustodia(
            String vendedorId,
            Long itemId,
            MovimientoCustodia accion,
            String referencia,
            Long productoId,
            String compradorId) {
        var item =
                items.bloquear(itemId)
                        .orElseThrow(
                                () ->
                                        new jakarta.persistence.EntityNotFoundException(
                                                "Ítem de inventario inexistente."));
        if (accion == MovimientoCustodia.ENTREGAR) {
            if (compradorId == null || compradorId.isBlank() || vendedorId.equals(compradorId)) {
                throw new IllegalArgumentException("Comprador inválido para la entrega.");
            }
            if (compradorId.equals(item.getUsuarioId())
                    && productoId.equals(item.getUltimaVentaProductoId())) return;
        }
        if (!vendedorId.equals(item.getUsuarioId()))
            throw new IllegalStateException("El vendedor ya no posee la skin.");
        String actual = item.getReferenciaCustodia();
        switch (accion) {
            case RECIBIR -> {
                if (referencia.equals(actual)) return;
                if (!disponible(item))
                    throw new IllegalStateException(
                            "La skin no está disponible para ingresar a custodia.");
                item.setReferenciaCustodia(referencia);
            }
            case ENTREGAR -> {
                if (!referencia.equals(actual))
                    throw new IllegalStateException("La skin no está en custodia de esta compra.");
                item.setUsuarioId(compradorId);
                item.setUltimaVentaProductoId(productoId);
                item.setReferenciaCustodia(null);
            }
            case DEVOLVER -> {
                if (actual == null) return;
                if (!referencia.equals(actual))
                    throw new IllegalStateException("La skin pertenece a otra custodia.");
                item.setReferenciaCustodia(null);
            }
        }
    }

    @Transactional
    public ItemInventario guardarTraslado(
            String usuarioId,
            Long productoId,
            Long inventarioId,
            String nombre,
            String tipo,
            String grado,
            String desgaste,
            boolean stattrak,
            BigDecimal floatValor,
            String imagen) {
        String assetId = ItemInventario.assetDeCatalogo(productoId);
        if (inventarioId != null) {
            var existente =
                    items.findById(inventarioId)
                            .filter(item -> usuarioId.equals(item.getUsuarioId()))
                            .filter(
                                    item ->
                                            item.getProductoOrigenId() == null
                                                    || productoId.equals(
                                                            item.getProductoOrigenId()));
            if (existente.isPresent()) {
                var item = existente.get();
                if (item.esPrecarga()) {
                    item.setAssetId(assetId + "-" + item.getId());
                }
                return item;
            }
        }

        var item =
                items.findByUsuarioIdAndAssetId(usuarioId, assetId)
                        .or(
                                () ->
                                        items.findFirstByUsuarioIdAndAssetIdStartingWithOrderById(
                                                usuarioId, assetId + "-"))
                        .orElseGet(
                                () -> {
                                    var nuevo = new ItemInventario();
                                    nuevo.setAssetId(assetId);
                                    return nuevo;
                                });
        item.setUsuarioId(usuarioId);
        item.setNombre(nombre);
        item.setTipo(tipo);
        item.setGrado(grado);
        item.setDesgaste(desgaste);
        item.setStattrak(stattrak);
        item.setFloatValor(floatValor);
        item.setImagen(imagen);
        item.setPresente(true);
        item.setIntercambiable(true);
        return items.save(item);
    }
}
