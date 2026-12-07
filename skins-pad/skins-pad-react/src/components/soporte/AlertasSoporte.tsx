import { Link } from "react-router-dom";
import useSoporte from "../../hooks/useSoporte";
import type { ResumenSoporte, PaginaCasos } from "../../services/soporte.service";
export default function AlertasSoporte() {
  const resumen = useSoporte<ResumenSoporte>("/admin/soporte/stats", 30000),
    casos = useSoporte<PaginaCasos>("/admin/soporte/bandeja?estado=PENDIENTES&tamano=3", 30000);
  return (
    <section className="stat-tile p-3 mb-4" aria-label="Alertas de soporte">
      <h2 className="h5">Pendientes de revisión</h2>
      {resumen.error ? (
        <p role="alert">
          {resumen.error} <button onClick={resumen.recargar}>Reintentar</button>
        </p>
      ) : resumen.datos ? (
        <p>
          <strong>{resumen.datos.pendientes}</strong> tickets y reportes ·{" "}
          <strong>{resumen.datos.preciosPendientes}</strong> precios atípicos por revisar
        </p>
      ) : (
        <p role="status">Cargando alertas…</p>
      )}
      <Link to="/admin/soporte?estado=PENDIENTES">Abrir bandeja de soporte y reportes</Link>
      {casos.error ? (
        <p role="alert">
          No se pudieron cargar los casos prioritarios.{" "}
          <button onClick={casos.recargar}>Reintentar</button>
        </p>
      ) : (
        <ul className="mb-0 mt-2">
          {casos.datos?.filas.map((c) => (
            <li key={c.clase + c.id}>
              <Link
                to={
                  "/admin/soporte/" + (c.clase === "TICKET" ? "tickets" : "reportes") + "/" + c.id
                }
              >
                {c.prioridad} · {c.clase} #{c.id}: {c.titulo}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
