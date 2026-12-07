package cl.skinspad.usuario.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import java.math.BigDecimal;
import java.time.LocalDateTime;

// El monto y la referencia que permiten registrar un cambio de saldo una sola vez.
public record MovimientoSaldoRequest(
        @NotNull @DecimalMin("0.01") BigDecimal monto,
        String referencia,
        @PastOrPresent LocalDateTime fecha) {
    public MovimientoSaldoRequest(BigDecimal monto, String referencia) {
        this(monto, referencia, null);
    }
}
