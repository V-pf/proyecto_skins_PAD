package cl.skinspad.inventario.controller;

import cl.skinspad.inventario.client.InventarioAuth;
import cl.skinspad.inventario.domain.ItemInventario;
import cl.skinspad.inventario.service.InventarioService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class InventarioController {
    private final InventarioAuth auth;
    private final InventarioService inventario;

    public record Traslado(
            Long inventarioId,
            @NotBlank @Size(max = 160) String nombre,
            String tipo,
            String grado,
            String desgaste,
            boolean stattrak,
            BigDecimal floatValor,
            String imagen) {}

    public record Custodia(
            @NotNull InventarioService.MovimientoCustodia accion,
            @NotBlank @Size(max = 255) String referencia,
            @NotNull @Positive Long productoId,
            @Size(max = 80) String compradorId) {}

    @GetMapping("/interno/inventario/historicos")
    public Map<String, Long> referenciasHistoricas() {
        return inventario.referenciasHistoricas();
    }

    @PutMapping("/interno/inventario/{vendedorId}/items/{itemId}/custodia")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void moverCustodia(
            @PathVariable String vendedorId,
            @PathVariable Long itemId,
            @Valid @RequestBody Custodia datos) {
        inventario.moverCustodia(
                vendedorId,
                itemId,
                datos.accion(),
                datos.referencia(),
                datos.productoId(),
                datos.compradorId());
    }

    @PutMapping("/interno/inventario/{usuarioId}/traslados/{productoId}")
    public ItemInventario trasladar(
            @PathVariable String usuarioId,
            @PathVariable Long productoId,
            @Valid @RequestBody Traslado datos) {
        return inventario.guardarTraslado(
                usuarioId,
                productoId,
                datos.inventarioId(),
                datos.nombre(),
                datos.tipo(),
                datos.grado(),
                datos.desgaste(),
                datos.stattrak(),
                datos.floatValor(),
                datos.imagen());
    }

    @GetMapping("/api/inventario")
    public InventarioService.Inventario listar(
            @RequestHeader(value = "Authorization", required = false) String token) {
        return inventario.consultar(auth.validar(token).id());
    }

    @GetMapping("/interno/inventario/{usuarioId}/items/{itemId}/disponible")
    public ItemInventario disponible(@PathVariable String usuarioId, @PathVariable Long itemId) {
        return inventario.verificarDisponible(usuarioId, itemId);
    }
}
