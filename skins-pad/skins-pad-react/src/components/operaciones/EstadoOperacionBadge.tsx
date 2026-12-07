export type EstadoOperacion =
  | "PAGO_PENDIENTE"
  | "PAGO_RETENIDO"
  | "ACEPTADA_POR_VENDEDOR"
  | "RECIBIDA_EN_CUSTODIA"
  | "ENTREGADA"
  | "EN_DISPUTA"
  | "CONGELADA"
  | "COMPLETADA"
  | "REEMBOLSADA"
  | "CANCELADA";

export const nombres: Record<EstadoOperacion, string> = {
  PAGO_PENDIENTE: "Pago pendiente",
  PAGO_RETENIDO: "Pago en custodia · esperando la skin",
  ACEPTADA_POR_VENDEDOR: "Venta aceptada · esperando la skin",
  RECIBIDA_EN_CUSTODIA: "Skin recibida por el personal",
  ENTREGADA: "Entregada · pendiente de confirmación del comprador",
  EN_DISPUTA: "En disputa",
  CONGELADA: "Congelada por administración",
  COMPLETADA: "Completada",
  REEMBOLSADA: "Reembolsada al saldo",
  CANCELADA: "Cancelada",
};
export function nombreEstadoOperacion(
  estado: EstadoOperacion,
  simulado = false,
  ocultarSimulacion = false,
) {
  if (simulado && estado === "PAGO_RETENIDO") {
    return ocultarSimulacion
      ? "Compra registrada · esperando la skin"
      : "Pago simulado · esperando la skin";
  }
  if (simulado && estado === "REEMBOLSADA") {
    return ocultarSimulacion ? nombres.CANCELADA : "Cancelada en la simulación";
  }
  return nombres[estado];
}

export default function EstadoOperacionBadge({
  estado,
  simulado,
  ocultarSimulacion,
}: {
  estado: EstadoOperacion;
  simulado?: boolean;
  ocultarSimulacion?: boolean;
}) {
  const clase =
    estado === "COMPLETADA"
      ? "text-bg-success"
      : ["EN_DISPUTA", "CONGELADA"].includes(estado)
        ? "text-bg-warning"
        : "text-bg-secondary";
  return (
    <span className={`badge ${clase}`}>
      {nombreEstadoOperacion(estado, simulado, ocultarSimulacion)}
    </span>
  );
}
