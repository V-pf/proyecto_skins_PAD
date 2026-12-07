package cl.skinspad.pago.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SaldoRequest(BigDecimal monto, String referencia, LocalDateTime fecha) {
    public SaldoRequest(BigDecimal monto, String referencia) {
        this(monto, referencia, null);
    }
}
