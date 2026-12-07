package cl.skinspad.pago.escrow;

import java.util.List;

import static cl.skinspad.pago.escrow.EstadoOperacion.*;

public final class MaquinaOperacion {
    private MaquinaOperacion() {}

    public enum Accion {
        VERIFICAR,
        ACEPTAR,
        RECHAZAR,
        RECIBIR_CUSTODIA,
        ENTREGAR,
        RECIBIR,
        DISPUTAR,
        CONGELAR,
        RESOLVER_COMPRADOR,
        RESOLVER_VENDEDOR,
        EXPIRAR,
        AUTO_LIBERAR,
        CANCELAR
    }

    enum Entrega {
        PENDIENTE,
        EN_CUSTODIA,
        AL_COMPRADOR,
        ANTERIOR
    }

    static Entrega entrega(EstadoOperacion estado, List<EventoOperacion> eventos) {
        boolean enCustodia =
                estado == RECIBIDA_EN_CUSTODIA
                        || eventos.stream()
                                .anyMatch(
                                        e -> Accion.RECIBIR_CUSTODIA.name().equals(e.getAccion()));
        boolean entregada =
                estado == ENTREGADA
                        || eventos.stream()
                                .anyMatch(e -> Accion.ENTREGAR.name().equals(e.getAccion()));
        if (entregada) return enCustodia ? Entrega.AL_COMPRADOR : Entrega.ANTERIOR;
        return enCustodia ? Entrega.EN_CUSTODIA : Entrega.PENDIENTE;
    }

    public static EstadoOperacion siguiente(EstadoOperacion estado, Accion accion) {
        return siguiente(estado, accion, true, entrega(estado, List.of()));
    }

    static EstadoOperacion siguiente(
            EstadoOperacion estado, Accion accion, boolean fondos, Entrega entrega) {
        boolean enRevision = estado == EN_DISPUTA || estado == CONGELADA;
        var siguiente =
                switch (accion) {
                    case VERIFICAR -> estado == PAGO_PENDIENTE ? PAGO_RETENIDO : null;
                    case ACEPTAR -> estado == PAGO_RETENIDO ? ACEPTADA_POR_VENDEDOR : null;
                    case RECIBIR_CUSTODIA ->
                            estado == PAGO_RETENIDO || estado == ACEPTADA_POR_VENDEDOR
                                    ? RECIBIDA_EN_CUSTODIA
                                    : null;
                    case ENTREGAR -> estado == RECIBIDA_EN_CUSTODIA ? ENTREGADA : null;
                    case RECIBIR -> estado == ENTREGADA ? COMPLETADA : null;
                    case AUTO_LIBERAR ->
                            estado == ENTREGADA && entrega == Entrega.ANTERIOR ? COMPLETADA : null;
                    case RECHAZAR -> estado == PAGO_RETENIDO ? REEMBOLSADA : null;
                    case EXPIRAR ->
                            switch (estado) {
                                case PAGO_PENDIENTE -> CANCELADA;
                                case PAGO_RETENIDO, ACEPTADA_POR_VENDEDOR -> REEMBOLSADA;
                                default -> null;
                            };
                    case CANCELAR -> estado == PAGO_PENDIENTE ? CANCELADA : null;
                    case DISPUTAR ->
                            estado == ACEPTADA_POR_VENDEDOR
                                            || estado == RECIBIDA_EN_CUSTODIA
                                            || (estado == ENTREGADA && entrega == Entrega.ANTERIOR)
                                    ? EN_DISPUTA
                                    : null;
                    case CONGELAR ->
                            !terminal(estado)
                                            && estado != CONGELADA
                                            && entrega != Entrega.AL_COMPRADOR
                                    ? CONGELADA
                                    : null;
                    case RESOLVER_COMPRADOR ->
                            enRevision && entrega != Entrega.AL_COMPRADOR ? REEMBOLSADA : null;
                    case RESOLVER_VENDEDOR ->
                            enRevision && fondos
                                    ? switch (entrega) {
                                        case PENDIENTE -> PAGO_RETENIDO;
                                        case EN_CUSTODIA -> RECIBIDA_EN_CUSTODIA;
                                        case ANTERIOR -> COMPLETADA;
                                        case AL_COMPRADOR -> null;
                                    }
                                    : null;
                };
        if (siguiente == null)
            throw new IllegalStateException("Transición no permitida: " + estado + " → " + accion);
        if (!fondos
                && (accion == Accion.RECIBIR_CUSTODIA
                        || accion == Accion.ENTREGAR
                        || (siguiente == COMPLETADA && entrega != Entrega.AL_COMPRADOR))) {
            throw new IllegalStateException("No hay fondos retenidos.");
        }
        return siguiente == REEMBOLSADA && !fondos ? CANCELADA : siguiente;
    }

    public static boolean terminal(EstadoOperacion estado) {
        return estado == COMPLETADA || estado == REEMBOLSADA || estado == CANCELADA;
    }
}
