import { Link, useSearchParams } from "react-router-dom";
import useSoporte from "../../hooks/useSoporte";
import type { PaginaCasos } from "../../services/soporte.service";
import EstadoBadge from "./EstadoBadge";
import { CargaCaso, fechaCaso } from "./ElementosSoporte";
export default function BandejaAdmin() {
  const [params, setParams] = useSearchParams();
  const q = new URLSearchParams();
  for (const k of ["clase", "estado", "prioridad", "tipo", "desde", "hasta", "pagina"])
    if (params.get(k)) q.set(k, params.get(k)!);
  q.set("tamano", "20");
  const carga = useSoporte<PaginaCasos>("/admin/soporte/bandeja?" + q);
  const pagina = Math.max(0, Number(params.get("pagina") || 0));
  function filtro(k: string, v: string) {
    const n = new URLSearchParams(params);
    if (v) n.set(k, v);
    else n.delete(k);
    if (k !== "pagina") n.delete("pagina");
    setParams(n);
  }
  const selects: [string, string, string[]][] = [
    ["clase", "Clase", ["TICKET", "REPORTE"]],
    [
      "estado",
      "Estado",
      ["PENDIENTES", "ABIERTO", "EN_REVISION", "RESUELTO", "RECHAZADO", "CERRADO"],
    ],
    ["prioridad", "Prioridad", ["URGENTE", "ALTA", "NORMAL"]],
    ["tipo", "Objetivo", ["PUBLICACION", "OPERACION", "USUARIO"]],
  ];
  return (
    <section>
      <h2 className="h4">Bandeja de atención</h2>
      <p>Orden: prioridad más alta primero y, dentro de ella, casos más antiguos.</p>
      <div className="row g-2 mb-3">
        {selects.map(([k, label, values]) => (
          <label className="col-6 col-lg-3" key={k}>
            {label}
            <select
              className="form-select"
              value={params.get(k) || ""}
              onChange={(e) => filtro(k, e.target.value)}
            >
              <option value="">Todos</option>
              {values.map((v) => (
                <option key={v}>{v}</option>
              ))}
            </select>
          </label>
        ))}
        <label className="col-md-4">
          Desde
          <input
            type="date"
            className="form-control"
            value={params.get("desde") || ""}
            onChange={(e) => filtro("desde", e.target.value)}
          />
        </label>
        <label className="col-md-4">
          Hasta
          <input
            type="date"
            className="form-control"
            value={params.get("hasta") || ""}
            onChange={(e) => filtro("hasta", e.target.value)}
          />
        </label>
        <div className="col-md-4 align-self-end">
          <button className="btn btn-outline-light" onClick={carga.recargar}>
            Actualizar
          </button>
        </div>
      </div>
      <CargaCaso {...carga} />
      {carga.datos && (
        <>
          <p>{carga.datos.total} casos coinciden con los filtros.</p>
          {!carga.datos.filas.length ? (
            <p>No hay casos para estos filtros.</p>
          ) : (
            <div className="table-responsive">
              <table className="table align-middle">
                <thead>
                  <tr>
                    <th>Caso</th>
                    <th>Prioridad / estado</th>
                    <th>Creado</th>
                    <th>Asignado</th>
                  </tr>
                </thead>
                <tbody>
                  {carga.datos.filas.map((f) => (
                    <tr key={f.clase + f.id}>
                      <td>
                        <Link
                          to={
                            "/admin/soporte/" +
                            (f.clase === "TICKET" ? "tickets" : "reportes") +
                            "/" +
                            f.id
                          }
                        >
                          {f.clase} #{f.id} · {f.titulo}
                        </Link>
                        {f.tipoObjetivo && <p className="mb-0">{f.tipoObjetivo}</p>}
                      </td>
                      <td>
                        <EstadoBadge estado={f.prioridad} /> <EstadoBadge estado={f.estado} />
                      </td>
                      <td>{fechaCaso(f.fecha)}</td>
                      <td>{f.asignado ?? "Sin asignar"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <nav className="d-flex gap-3 align-items-center" aria-label="Paginación de casos">
            <button
              className="btn btn-outline-light"
              disabled={pagina === 0}
              onClick={() => filtro("pagina", String(pagina - 1))}
            >
              Anterior
            </button>
            <span>Página {pagina + 1}</span>
            <button
              className="btn btn-outline-light"
              disabled={(pagina + 1) * 20 >= carga.datos.total}
              onClick={() => filtro("pagina", String(pagina + 1))}
            >
              Siguiente
            </button>
          </nav>
        </>
      )}
    </section>
  );
}
