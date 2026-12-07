package cl.skinspad.pago.domain;

// Estados que puede tener el cobro durante su revisión, aprobación o devolución.
public enum EstadoPago {
    PENDIENTE,
    APROBADO,
    RECHAZADO,
    REEMBOLSADO
}
