package cl.skinspad.pago.escrow;

import java.math.BigDecimal;
import java.time.Instant;

public record ResumenOperacionUsuario(
        Long id,
        Long pagoId,
        String nombre,
        String compradorId,
        String vendedorId,
        BigDecimal precio,
        EstadoOperacion estado,
        Instant creada,
        Boolean simulado) {}
