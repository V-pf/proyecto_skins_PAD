package cl.skinspad.catalogo.dto;

import jakarta.validation.constraints.*;
import java.util.List;

// Indica qué operación debe hacer el catálogo con las skins de una compra.
public record ReservaRequest(
        @NotBlank String referencia,
        @NotEmpty List<@NotNull Long> ids,
        @NotBlank String accion,
        @Size(max = 80) String compradorId) {
    public ReservaRequest(String referencia, List<Long> ids, String accion) {
        this(referencia, ids, accion, null);
    }
}
