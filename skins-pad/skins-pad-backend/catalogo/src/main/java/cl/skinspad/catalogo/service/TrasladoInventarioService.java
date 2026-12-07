package cl.skinspad.catalogo.service;

import cl.skinspad.catalogo.domain.EstadoProducto;
import cl.skinspad.catalogo.client.InventarioClient;
import cl.skinspad.catalogo.repository.ProductoRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TrasladoInventarioService {
    private final ProductoRepository productos;
    private final InventarioClient inventario;

    @Transactional(readOnly = true)
    public List<Long> pendientes() {
        return productos.buscarPendientesDeTraslado();
    }

    @Transactional
    public void trasladar(Long id) {
        var producto = productos.bloquear(id).orElse(null);
        if (producto == null
                || producto.getInventarioId() != null
                || producto.getVendedorId() == null
                || producto.getVendedorId().isBlank()) {
            return;
        }

        Long itemId =
                inventario.guardarTraslado(
                        producto.getVendedorId(), InventarioClient.Traslado.desde(producto));
        producto.setInventarioId(itemId);
        if (producto.getEstado() == EstadoProducto.VENDIDO) {
            producto.setInventarioOcupadoId(itemId);
        } else if (producto.getEstado() != EstadoProducto.ELIMINADO) {
            producto.setEstado(EstadoProducto.ELIMINADO);
            if (producto.getMotivoRechazo() == null) {
                producto.setMotivoRechazo("Trasladada al inventario del vendedor.");
            }
        }
    }
}
