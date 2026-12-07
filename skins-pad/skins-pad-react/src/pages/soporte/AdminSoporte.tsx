import { useState } from "react";
import { Link } from "react-router-dom";
import BandejaAdmin from "../../components/soporte/BandejaAdmin";
import useSoporte from "../../hooks/useSoporte";
import {
  soporte,
  type AlertaPrecio,
  type ResumenSoporte,
  type Grupo,
} from "../../services/soporte.service";
import { CargaCaso } from "../../components/soporte/ElementosSoporte";
import { formatoCLP } from "../../lib/formato";
function Grupos({ titulo, datos }: { titulo: string; datos: Grupo[] }) {
  return (
    <section className="col-md-6 col-lg-4">
      <h3 className="h6">{titulo}</h3>
      {datos.length ? (
        <ul>
          {datos.map((g) => (
            <li key={g.etiqueta}>
              {g.etiqueta.split("_").join(" ")}: {g.cantidad}
            </li>
          ))}
        </ul>
      ) : (
        <p>Sin datos</p>
      )}
    </section>
  );
}
export default function AdminSoporte() {
  const stats = useSoporte<ResumenSoporte>("/admin/soporte/stats", 30000),
    precios = useSoporte<AlertaPrecio[]>("/admin/soporte/precios");
  const [error, setError] = useState(""),
    [ocupado, setOcupado] = useState(false),
    [aviso, setAviso] = useState("");
  async function ejecutar(fn: () => Promise<unknown>) {
    if (ocupado) return;
    setOcupado(true);
    setError("");
    try {
      await fn();
      setAviso("Análisis o revisión guardada.");
      precios.recargar();
      stats.recargar();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setOcupado(false);
    }
  }
  return (
    <main className="container py-4 soporte-contenido">
      <Link to="/admin/estadisticas">Panel de administrador</Link>
      <h1 className="mt-3">Soporte y reportes</h1>
      <CargaCaso {...stats} />
      {stats.datos && (
        <>
          <p className="lead">
            {stats.datos.pendientes} casos pendientes · {stats.datos.preciosPendientes} alertas de
            precio
          </p>
          <details className="mb-4">
            <summary>Métricas de soporte</summary>
            <p>
              Resolución promedio: tickets {stats.datos.horasTicket?.toFixed(1) ?? "sin datos"} h ·
              reportes {stats.datos.horasReporte?.toFixed(1) ?? "sin datos"} h. Reportes rechazados
              entre los finalizados: {stats.datos.porcentajeRechazados.toFixed(1)}%.
            </p>
            <div className="row">
              <Grupos titulo="Tickets por estado" datos={stats.datos.tickets} />
              <Grupos titulo="Reportes por estado" datos={stats.datos.reportes} />
              <Grupos titulo="Reportes por motivo" datos={stats.datos.motivos} />
              <Grupos
                titulo="Cuentas con más denuncias (no implica culpabilidad)"
                datos={stats.datos.denunciados}
              />
            </div>
          </details>
        </>
      )}
      <BandejaAdmin />
      <section className="border-top mt-5 pt-4" id="precios">
        <h2 className="h4">Precios atípicos pendientes</h2>
        <p>
          Señal orientativa basada en la mediana del catálogo. No prueba fraude y no aplica
          sanciones automáticas.
        </p>
        <button
          disabled={ocupado}
          className="btn btn-outline-light mb-3"
          onClick={() => void ejecutar(soporte.analizar)}
        >
          Actualizar análisis de precios
        </button>
        <CargaCaso {...precios} />
        {error && (
          <p role="alert" className="alert alert-danger">
            {error}
          </p>
        )}
        {aviso && <p role="status">{aviso}</p>}
        {precios.datos?.length === 0 && (
          <p>
            No hay precios atípicos pendientes. Los ítems sin comparables suficientes no generan
            alertas.
          </p>
        )}
        {precios.datos?.map((a) => (
          <article key={a.productoId} className="border rounded p-3 mb-3">
            <h3 className="h5">
              #{a.productoId} · {a.nombre}
            </h3>
            <p>
              {formatoCLP(a.precio)} · mediana{" "}
              {a.mediana === null ? "Sin datos" : formatoCLP(a.mediana)} · {a.comparables}{" "}
              comparables
            </p>
            <p>{a.explicacion}</p>
            <button
              disabled={ocupado}
              className="btn btn-outline-success"
              onClick={() => {
                const motivo = window.prompt("Motivo de la revisión (obligatorio):");
                if (
                  motivo?.trim() &&
                  window.confirm(
                    "¿Marcar la publicación como revisada y válida? No volverá a alertar hasta que cambien sus datos.",
                  )
                )
                  void ejecutar(() => soporte.validarPrecio(a, motivo));
              }}
            >
              Revisada y válida
            </button>
          </article>
        ))}
      </section>
    </main>
  );
}
