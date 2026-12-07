package cl.skinspad.pago.escrow;

public enum EstadoOperacion {
    PAGO_PENDIENTE,
    PAGO_RETENIDO,
    ACEPTADA_POR_VENDEDOR,
    RECIBIDA_EN_CUSTODIA,
    ENTREGADA,
    EN_DISPUTA,
    CONGELADA,
    COMPLETADA,
    REEMBOLSADA,
    CANCELADA
}
