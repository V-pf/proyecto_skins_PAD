package cl.skinspad.pago.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record RecargaTarjetaRequest(
        @NotNull @DecimalMin("1") @DecimalMax("50000000") @Digits(integer = 8, fraction = 0)
                BigDecimal monto,
        @NotNull UUID solicitudId) {}
