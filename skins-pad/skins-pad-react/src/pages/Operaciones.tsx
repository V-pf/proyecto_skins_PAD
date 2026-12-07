import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import FormularioResena from "../components/FormularioResena";
import BotonReporte from "../components/soporte/FormularioReporte";
import EstadoOperacionBadge, {
  nombreEstadoOperacion,
} from "../components/operaciones/EstadoOperacionBadge";
import LineaDeTiempoOperacion from "../components/operaciones/LineaDeTiempoOperacion";
import useOperaciones from "../hooks/useOperaciones";
import { formatoCLP, nombreMedioPago } from "../lib/formato";
import { operacionService, type VistaOperacion } from "../services/operacion.service";

function Plazo({ vence }: { vence: string | null }) {
  const [ahora, setAhora] = useState(Date.now());
  useEffect(() => {
    if (!vence) return;
    const temporizador = setInterval(() => setAhora(Date.now()), 1000);
    return () => clearInterval(temporizador);
  }, [vence]);
  if (!vence) return null;
  const segundos = Math.max(0, Math.floor((new Date(vence).getTime() - ahora) / 1000));
  const restante = segundos
    ? `${Math.floor(segundos / 3600)} h ${Math.floor((segundos % 3600) / 60)} min`
    : "Vencido, procesando resolución";
  return (
    <p>
      Plazo <time dateTime={vence}>{new Date(vence).toLocaleString("es-CL")}</time> · {restante}
    </p>
  );
}

type AccionFila = [accion: string, etiqueta: string, requiereMotivo: boolean];

function accionesDe(
  { operacion, simulado, eventos }: VistaOperacion,
  admin: boolean,
  vendedor: boolean,
): AccionFila[] {
  const { estado, historica, accionPendiente, retenido } = operacion;
  if (historica || accionPendiente) return [];
  const mediada = eventos.some((e) => e.accion === "RECIBIR_CUSTODIA");
  if (admin) {
    if (estado === "PAGO_RETENIDO" || estado === "ACEPTADA_POR_VENDEDOR") {
      return [["recibir-custodia", "Marcar skin recibida", false]];
    }
    if (estado !== "EN_DISPUTA" && estado !== "CONGELADA") return [];
    const acciones: AccionFila[] = [];
    if (estado === "EN_DISPUTA") acciones.push(["congelar", "Congelar operación", true]);
    const resolverComprador = retenido
      ? "Resolver a favor del comprador y reembolsar"
      : "Resolver a favor del comprador";
    acciones.push(["resolver-comprador", resolverComprador, true]);
    if (retenido || simulado) {
      const liquidacionAnterior =
        !mediada && !simulado && eventos.some((e) => e.accion === "ENTREGAR");
      acciones.push([
        "resolver-vendedor",
        liquidacionAnterior ? "Resolver y liberar al vendedor" : "Resolver a favor del vendedor",
        true,
      ]);
    }
    return acciones;
  }
  if (vendedor) {
    if (estado === "PAGO_RETENIDO") {
      return [["rechazar", simulado ? "Rechazar compra" : "Rechazar y reembolsar", true]];
    }
    return estado === "RECIBIDA_EN_CUSTODIA" ? [["entregar", "Marcar como entregada", false]] : [];
  }
  if (estado === "ENTREGADA") {
    if (mediada) return [["recibir", "Confirmar recepción", false]];
    return [
      ["recibir", simulado ? "Confirmar recepción" : "Confirmar recepción y liberar fondos", false],
      ["disputar", "Abrir disputa", true],
    ];
  }
  if (estado === "ACEPTADA_POR_VENDEDOR" || estado === "RECIBIDA_EN_CUSTODIA") {
    return [["disputar", "Abrir disputa", true]];
  }
  return estado === "PAGO_PENDIENTE" ? [["cancelar", "Cancelar compra sin pago", false]] : [];
}

function Fila({ v, vista, recargar }: { v: VistaOperacion; vista: string; recargar: () => void }) {
  const o = v.operacion;
  const admin = vista === "excepciones" || vista === "historial";
  const vendedor = vista === "ventas";
  const compra = vista === "compras";
  const mediada = v.eventos.some((e) => e.accion === "RECIBIR_CUSTODIA");
  const [motivo, setMotivo] = useState("");
  const [error, setError] = useState("");
  const [ocupado, setOcupado] = useState(false);
  const acciones = accionesDe(v, admin, vendedor);

  async function actuar([accion, etiqueta, requiereMotivo]: AccionFila) {
    if (requiereMotivo && !motivo.trim()) {
      setError("Escribe un motivo antes de continuar.");
      return;
    }
    let confirmacion = "La acción quedará registrada en el historial.";
    if (o.retenido && (accion === "resolver-comprador" || accion === "rechazar")) {
      confirmacion = "La devolución se abonará al saldo de la billetera del comprador.";
    } else if (accion === "recibir-custodia") {
      confirmacion = "La skin saldrá del inventario del vendedor y quedará en custodia.";
    } else if (accion === "entregar") {
      confirmacion = "La plataforma enviará la skin al inventario del comprador.";
      if (!v.simulado) confirmacion += " El importe se abonará a tu billetera.";
    }
    if (!window.confirm(`¿${etiqueta}? ${confirmacion}`)) return;
    setOcupado(true);
    setError("");
    try {
      await operacionService.actuar(o.id, accion, motivo);
      setMotivo("");
      recargar();
    } catch (e) {
      setError(e instanceof Error ? e.message : "No se pudo completar la acción.");
    } finally {
      setOcupado(false);
    }
  }

  return (
    <article className="stat-tile mb-3 p-3" aria-label={`Operación ${o.id}`}>
      <div className="d-flex justify-content-between flex-wrap gap-2">
        <h2 className="h5">
          {o.nombre} · #{o.id}
        </h2>
        <EstadoOperacionBadge estado={o.estado} simulado={v.simulado} ocultarSimulacion={compra} />
      </div>
      <p>
        {compra && "Compra · "}
        {vendedor && "Venta · "}
        Pago #{o.pagoId} · {nombreMedioPago(v.metodo)} · Precio {formatoCLP(o.precio)}
        {(admin || vendedor) && <> · Comisión {formatoCLP(o.comision)}</>}
      </p>
      {admin && (
        <p>
          Vendedor {o.vendedorId} · Comprador {o.compradorId}
        </p>
      )}
      {o.retenido && <p>Fondos en custodia hasta confirmar la entrega.</p>}
      {!v.simulado &&
        !o.historica &&
        (o.estado === "COMPLETADA" || (mediada && o.estado === "ENTREGADA")) && (
          <p>Fondos abonados a la billetera del vendedor.</p>
        )}
      {!v.simulado && o.estado === "REEMBOLSADA" && (
        <p>Devolución abonada al saldo de la billetera.</p>
      )}
      <Plazo vence={o.vence} />
      {!admin && <BotonReporte tipo="OPERACION" objetivoId={String(o.id)} />}
      {!v.pagoAtascado && acciones.some(([accion]) => accion === "disputar") && (
        <p className="small text-body-secondary">
          Si hay un problema con la entrega, usa <strong>Abrir disputa</strong> para solicitar una
          revisión.
        </p>
      )}
      {!admin &&
        !vendedor &&
        mediada &&
        (o.estado === "ENTREGADA" || o.estado === "COMPLETADA") && (
          <p className="small text-body-secondary">
            Si detectas un problema después de la entrega, usa <strong>Reportar operación</strong>.
          </p>
        )}
      {!admin && !vendedor && o.estado === "COMPLETADA" && o.vendedorId && (
        <FormularioResena operacionId={o.id} vendedorId={o.vendedorId} />
      )}
      {o.historica && <p>Operación histórica de consulta. No genera movimientos de dinero.</p>}
      {(o.errorSincronizacion || v.pagoAtascado || o.accionPendiente) && (
        <p role="status" className="alert alert-warning">
          {o.errorSincronizacion || "Operación en recuperación automática. No repitas el pago."}
        </p>
      )}
      {(o.estado === "PAGO_RETENIDO" || o.estado === "ACEPTADA_POR_VENDEDOR") && vendedor && (
        <p>Podrás marcar la entrega cuando el personal registre la recepción de la skin.</p>
      )}
      {o.estado === "ENTREGADA" &&
        !admin &&
        !vendedor &&
        (mediada ? (
          <p>
            La skin está en <Link to="/cliente/inventario">Mi inventario</Link>. Confirma la
            recepción para poder calificar al vendedor.
          </p>
        ) : (
          <p>Confirma la recepción para completar la compra.</p>
        ))}
      {acciones.some(([, , requiereMotivo]) => requiereMotivo) && (
        <label className="d-block mb-2">
          Motivo o evidencia
          <textarea
            className="form-control"
            maxLength={1000}
            value={motivo}
            onChange={(e) => setMotivo(e.target.value)}
          />
        </label>
      )}
      {error && (
        <p className="alert alert-danger" role="alert">
          {error}
        </p>
      )}
      <div className="d-flex flex-wrap gap-2">
        {acciones.map((accion) => (
          <button
            key={accion[0]}
            className="btn btn-outline-light"
            disabled={ocupado || v.pagoAtascado}
            onClick={() => void actuar(accion)}
          >
            {accion[1]}
          </button>
        ))}
      </div>
      <details className="mt-3">
        <summary>Historial y notificaciones ({v.eventos.length})</summary>
        <LineaDeTiempoOperacion
          eventos={v.eventos}
          simulado={v.simulado}
          ocultarSimulacion={compra}
        />
      </details>
    </article>
  );
}

export default function Operaciones({
  vista = "compras",
  integrado = false,
}: {
  vista?: string;
  integrado?: boolean;
}) {
  const { state } = useLocation();
  const [historial, setHistorial] = useState(false);
  const [estado, setEstado] = useState("");
  const seleccion = vista === "excepciones" && historial ? "historial" : vista;
  const { datos, error, cargando, recargar } = useOperaciones(seleccion);
  const visibles = datos.filter((v) => !estado || v.operacion.estado === estado);
  const novedades = datos.filter(
    ({ operacion }) =>
      !operacion.historica &&
      [
        "PAGO_RETENIDO",
        "ACEPTADA_POR_VENDEDOR",
        "RECIBIDA_EN_CUSTODIA",
        "ENTREGADA",
        "EN_DISPUTA",
        "CONGELADA",
      ].includes(operacion.estado),
  ).length;

  return (
    <section className={integrado ? "" : "container py-4"}>
      <h2>
        {vista === "ventas"
          ? "Mis ventas"
          : vista === "excepciones"
            ? "Operaciones de custodia"
            : "Mis compras"}
      </h2>
      {state?.mensaje && (
        <p className="alert alert-info" role="status">
          {vista === "compras" && <strong>Compra · </strong>}
          {vista === "ventas" && <strong>Venta · </strong>}
          {state.mensaje}
        </p>
      )}
      <p role="status" aria-live="polite">
        {novedades} operaciones con novedades o acciones pendientes.
      </p>
      {vista === "excepciones" && (
        <label className="d-block mb-2">
          <input
            type="checkbox"
            checked={historial}
            onChange={(e) => setHistorial(e.target.checked)}
          />{" "}
          Incluir historial completo
        </label>
      )}
      <div className="d-flex gap-2 mb-3">
        <label>
          Estado
          <select
            className="form-select"
            value={estado}
            onChange={(e) => setEstado(e.target.value)}
          >
            <option value="">Todos</option>
            {Array.from(new Set(datos.map((v) => v.operacion.estado))).map((valor) => (
              <option key={valor} value={valor}>
                {nombreEstadoOperacion(valor)}
              </option>
            ))}
          </select>
        </label>
        <button
          className="btn btn-outline-light align-self-end"
          onClick={recargar}
          disabled={cargando}
        >
          Actualizar
        </button>
      </div>
      {cargando && <p role="status">Cargando operaciones…</p>}
      {error && (
        <p role="alert" className="alert alert-danger">
          {error} <button onClick={recargar}>Reintentar</button>
        </p>
      )}
      {!cargando && !error && !visibles.length && <p>No hay operaciones en esta vista.</p>}
      {!error &&
        visibles.map((v) => (
          <Fila key={v.operacion.id} v={v} vista={seleccion} recargar={recargar} />
        ))}
    </section>
  );
}
