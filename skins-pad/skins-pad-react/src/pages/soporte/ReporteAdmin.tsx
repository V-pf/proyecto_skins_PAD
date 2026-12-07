import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import useSoporte from "../../hooks/useSoporte";
import {
  soporte,
  etiquetasAccion,
  type ContextoReporte,
  type AccionReporte,
  type EstadoCaso,
} from "../../services/soporte.service";
import EstadoBadge from "../../components/soporte/EstadoBadge";
import { CargaCaso, HistorialCaso } from "../../components/soporte/ElementosSoporte";
import { AdjuntosCaso } from "../../components/soporte/Evidencias";
import { formatoCLP } from "../../lib/formato";
export default function ReporteAdmin() {
  const { id } = useParams(),
    { usuario } = useAuth(),
    carga = useSoporte<ContextoReporte>("/admin/reportes/" + id),
    c = carga.datos,
    r = c?.reporte;
  const [accion, setAccion] = useState<AccionReporte>("SIN_ACCION"),
    [estado, setEstado] = useState<EstadoCaso>("RESUELTO"),
    [motivo, setMotivo] = useState(""),
    [resumen, setResumen] = useState(""),
    [confirmado, setConfirmado] = useState(false),
    [asignado, setAsignado] = useState(""),
    [error, setError] = useState(""),
    [ocupado, setOcupado] = useState(false),
    [aviso, setAviso] = useState("");
  async function ejecutar(fn: () => Promise<unknown>) {
    if (ocupado) return;
    setOcupado(true);
    setError("");
    setAviso("");
    try {
      await fn();
      setConfirmado(false);
      setAviso("Solicitud registrada. Comprueba abajo si la acción ya fue confirmada.");
      carga.recargar();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setOcupado(false);
    }
  }
  return (
    <main className="container py-4 soporte-contenido">
      <Link to="/admin/soporte">Volver a la bandeja</Link>
      <h1 className="h3 mt-3">Reporte #{id}</h1>
      <CargaCaso {...carga} />
      {error && (
        <p role="alert" className="alert alert-danger">
          {error}
        </p>
      )}
      {aviso && <p role="status">{aviso}</p>}
      {r && c && (
        <>
          <p>
            <EstadoBadge estado={r.estado} /> {r.prioridad && <EstadoBadge estado={r.prioridad} />}{" "}
            · {r.tipoObjetivo} #{r.objetivoId}
          </p>
          <h2 className="h5">{r.motivo.split("_").join(" ")}</h2>
          <p className="soporte-texto">{r.descripcion}</p>
          <AdjuntosCaso adjuntos={r.adjuntos} />
          {r.evidencia.map((url, i) => (
            <p key={i}>
              <a href={url} target="_blank" rel="noopener noreferrer">
                Abrir enlace de evidencia {i + 1}
              </a>{" "}
              (sitio externo)
            </p>
          ))}
          <section className="border rounded p-3 mt-3">
            <h2 className="h5">Objeto denunciado</h2>
            <dl className="row">
              {Object.entries(c.objetivo).map(([k, v]) => (
                <div className="col-md-6" key={k}>
                  <dt>{k}</dt>
                  <dd className="soporte-texto">{String(v ?? "—")}</dd>
                </div>
              ))}
            </dl>
            {r.tipoObjetivo === "OPERACION" && (
              <Link to="/admin/pagos">Abrir Gestión de Pagos</Link>
            )}
            {c.precio && (
              <p>
                Precio: {formatoCLP(c.precio.precio)} · mediana:{" "}
                {c.precio.mediana === null ? "Sin datos suficientes" : formatoCLP(c.precio.mediana)}{" "}
                · {c.precio.comparables} comparables · {c.precio.estado}. {c.precio.explicacion}
              </p>
            )}
          </section>
          <section className="mt-3">
            <h2 className="h5">Contexto de moderación</h2>
            <p>
              El reportante tiene {c.rechazosReportante} denuncias rechazadas. Este dato no genera
              sanciones automáticas.
            </p>
            <details>
              <summary>Otros reportes del objetivo ({c.otrosObjetivo.length}, máximo 50)</summary>
              <ul>
                {c.otrosObjetivo.map((x) => (
                  <li key={x.id}>
                    <Link to={"/admin/soporte/reportes/" + x.id}>
                      #{x.id} · {x.estado} · {x.motivo}
                    </Link>
                  </li>
                ))}
              </ul>
            </details>
            <details>
              <summary>
                Historial de la cuenta denunciada ({c.historialDenunciado.length}, máximo 50)
              </summary>
              <ul>
                {c.historialDenunciado.map((x) => (
                  <li key={x.id}>
                    <Link to={"/admin/soporte/reportes/" + x.id}>
                      #{x.id} · {x.estado} · {x.accionTomada ?? "Sin resolución"}
                    </Link>
                  </li>
                ))}
              </ul>
            </details>
          </section>
          {r.errorAccion && <p className="alert alert-warning mt-3">{r.errorAccion}</p>}
          {r.accionPendiente ? (
            <div className="alert alert-warning mt-3">
              La acción está pendiente de confirmación. El reporte permanece abierto.
              <button
                className="btn btn-outline-dark ms-2"
                disabled={ocupado}
                onClick={() => void ejecutar(() => soporte.reintentar(r.id))}
              >
                Reintentar conciliación
              </button>
            </div>
          ) : c.acciones.length > 0 ? (
            <fieldset className="border rounded p-3 mt-4" disabled={ocupado}>
              <legend className="h5">Investigar y resolver</legend>
              <label className="d-block mb-3">
                Motivo interno obligatorio
                <textarea
                  className="form-control"
                  maxLength={400}
                  value={motivo}
                  onChange={(e) => setMotivo(e.target.value)}
                />
              </label>
              <label className="d-block mb-3">
                Resultado para el reportante (sin datos sensibles)
                <textarea
                  className="form-control"
                  maxLength={1000}
                  value={resumen}
                  onChange={(e) => setResumen(e.target.value)}
                />
              </label>
              <div className="d-flex flex-wrap gap-2 mb-3">
                {c.acciones.map((a) => (
                  <button
                    key={a}
                    type="button"
                    aria-pressed={accion === a}
                    className={"btn " + (accion === a ? "btn-warning" : "btn-outline-warning")}
                    onClick={() => {
                      setAccion(a);
                      if (estado === "RECHAZADO") setEstado("RESUELTO");
                    }}
                  >
                    {etiquetasAccion[a]}
                  </button>
                ))}
              </div>
              <label className="d-block mb-3">
                Estado después de la acción
                <select
                  className="form-select"
                  value={estado}
                  onChange={(e) => {
                    setEstado(e.target.value as EstadoCaso);
                    if (e.target.value === "RECHAZADO") setAccion("SIN_ACCION");
                  }}
                >
                  <option value="EN_REVISION">Continuar en revisión</option>
                  <option value="RESUELTO">Resolver</option>
                  <option value="RECHAZADO">Rechazar denuncia sin sanción</option>
                </select>
              </label>
              <label className="d-block mb-3">
                <input
                  type="checkbox"
                  checked={confirmado}
                  onChange={(e) => setConfirmado(e.target.checked)}
                />{" "}
                Confirmo {etiquetasAccion[accion]} sobre este reporte y su objetivo.
              </label>
              <button
                disabled={
                  !motivo.trim() || !resumen.trim() || !confirmado || !c.acciones.includes(accion)
                }
                className="btn btn-warning"
                onClick={() => {
                  if (
                    window.confirm(
                      etiquetasAccion[accion] +
                        " · " +
                        r.tipoObjetivo +
                        " #" +
                        r.objetivoId +
                        " · ¿Confirmar?",
                    )
                  )
                    void ejecutar(() => soporte.resolver(r, estado, accion, motivo, resumen));
                }}
              >
                Aplicar resolución
              </button>
              <hr />
              <p>Asignado: {r.asignado ?? "Sin asignar"}</p>
              <label className="d-block">
                ID de administrador (vacío para quitar asignación)
                <input
                  className="form-control"
                  maxLength={80}
                  value={asignado}
                  onChange={(e) => setAsignado(e.target.value)}
                />
              </label>
              <button
                className="btn btn-outline-light mt-2"
                disabled={!motivo.trim()}
                onClick={() =>
                  void ejecutar(() =>
                    soporte.asignar("reportes", r.id, r.version, asignado || null, motivo),
                  )
                }
              >
                Guardar asignación
              </button>
              <button className="btn btn-link" onClick={() => setAsignado(usuario?.id ?? "")}>
                Asignarme
              </button>
            </fieldset>
          ) : (
            <p className="mt-3">Este reporte está finalizado. Resultado: {r.resolucion}</p>
          )}
          <HistorialCaso eventos={c.eventos} />
        </>
      )}
    </main>
  );
}
