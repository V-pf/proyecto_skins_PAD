import { nombreEstadoOperacion, type EstadoOperacion } from "./EstadoOperacionBadge";
export interface Evento {
  id: number;
  actor: string;
  accion: string;
  estado: EstadoOperacion;
  motivo: string | null;
  fecha: string;
}
const acciones: Record<string, string> = {
  CREAR: "Compra registrada",
  VERIFICAR: "Pago verificado",
  VERIFICACION_ADMIN: "Verificación administrativa",
  ACEPTAR: "Vendedor acepta",
  RECHAZAR: "Vendedor rechaza",
  RECIBIR_CUSTODIA: "El personal recibe la skin en custodia",
  ENTREGAR: "Entrega marcada por el vendedor",
  RECIBIR: "El comprador confirma la recepción",
  AUTO_LIBERAR: "Liberación por plazo",
  EXPIRAR: "Plazo vencido",
  DISPUTAR: "Disputa abierta",
  CONGELAR: "Operación congelada",
  RESOLVER_COMPRADOR: "Reembolso resuelto",
  RESOLVER_VENDEDOR: "Resolución a favor del vendedor",
  CANCELAR: "Cancelación",
  IMPORTAR: "Historial importado",
};
const accionesSimuladas: Record<string, string> = {
  VERIFICAR: "Pago simulado registrado",
  AUTO_LIBERAR: "Compra de demostración completada por plazo",
  RESOLVER_COMPRADOR: "Resolución a favor del comprador",
  RESOLVER_VENDEDOR: "Resolución a favor del vendedor",
};

const accionesCompra: Record<string, string> = {
  ...accionesSimuladas,
  VERIFICAR: "Compra validada",
  AUTO_LIBERAR: "Compra completada por plazo",
};

const referenciaSimulacion =
  /\b(?:simulad[oa]s?|simulaci[oó]n|demostraci[oó]n|fictici[oa]s?|pago de prueba|compra de prueba|operaci[oó]n de prueba)\b/i;

function motivoVisible(evento: Evento, ocultar: boolean) {
  const automatico =
    evento.actor === "SISTEMA" || evento.actor === "MIGRACION" || evento.accion === "VERIFICAR";
  if (!ocultar || !automatico || !evento.motivo || !referenciaSimulacion.test(evento.motivo))
    return evento.motivo;
  return evento.accion === "VERIFICAR" ? "Pendiente de recepción por el personal." : null;
}

export default function LineaDeTiempoOperacion({
  eventos,
  simulado,
  ocultarSimulacion = false,
}: {
  eventos: Evento[];
  simulado?: boolean;
  ocultarSimulacion?: boolean;
}) {
  const ocultar = simulado === true && ocultarSimulacion;
  const etiquetas = ocultar ? accionesCompra : simulado ? accionesSimuladas : acciones;
  return (
    <ol aria-label="Historial de la operación" className="mt-3">
      {eventos.map((e) => {
        const motivo = motivoVisible(e, ocultar);
        return (
          <li key={e.id} className="mb-2">
            <strong>{etiquetas[e.accion] ?? acciones[e.accion] ?? e.accion}</strong>
            {" · "}
            {nombreEstadoOperacion(e.estado, simulado, ocultarSimulacion)}
            <br />
            <small>
              <time dateTime={e.fecha}>
                {new Date(e.fecha).toLocaleString("es-CL", { timeZone: "America/Santiago" })}
              </time>
              {" · "}
              {e.actor}
            </small>
            {motivo && <p className="mb-0">{motivo}</p>}
          </li>
        );
      })}
    </ol>
  );
}
