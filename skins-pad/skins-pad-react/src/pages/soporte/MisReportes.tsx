import { Link, useParams } from "react-router-dom";
import useSoporte from "../../hooks/useSoporte";
import type { Reporte } from "../../services/soporte.service";
import EstadoBadge from "../../components/soporte/EstadoBadge";
import { CargaCaso, fechaCaso } from "../../components/soporte/ElementosSoporte";
import { AdjuntosCaso } from "../../components/soporte/Evidencias";
export default function MisReportes() {
  const { id } = useParams();
  return id ? <ReportePropio id={id} /> : <ListaReportes />;
}
function ListaReportes() {
  const carga = useSoporte<Reporte[]>("/reportes/mis-reportes");
  return (
    <main className="container py-4 soporte-contenido">
      <Link to="/cliente/soporte">Soporte</Link>
      <h1>Mis reportes</h1>
      <p>
        Reporta desde una publicación, un perfil o tus compras y ventas. Máximo 10 reportes diarios.
      </p>
      <CargaCaso {...carga} />
      {carga.datos?.length === 0 && <p>No has enviado reportes.</p>}
      <div className="list-group">
        {carga.datos?.map((r) => (
          <Link
            key={r.id}
            className="list-group-item list-group-item-action"
            to={"/cliente/soporte/reportes/" + r.id}
          >
            #{r.id} · {r.tipoObjetivo} #{r.objetivoId} <EstadoBadge estado={r.estado} />
            <p className="mb-0">{fechaCaso(r.creada)}</p>
          </Link>
        ))}
      </div>
    </main>
  );
}
function ReportePropio({ id }: { id: string }) {
  const carga = useSoporte<Reporte>("/reportes/" + id),
    r = carga.datos;
  return (
    <main className="container py-4 soporte-contenido">
      <Link to="/cliente/soporte/reportes">Mis reportes</Link>
      <h1 className="h3">Reporte #{id}</h1>
      <CargaCaso {...carga} />
      {r && (
        <>
          <p>
            <EstadoBadge estado={r.estado} />
          </p>
          <p>
            {r.tipoObjetivo} #{r.objetivoId} · {r.motivo.split("_").join(" ")}
          </p>
          <p className="soporte-texto">{r.descripcion}</p>
          <AdjuntosCaso adjuntos={r.adjuntos} />
          <h2 className="h5 mt-3">Resultado</h2>
          <p className="soporte-texto">
            {r.resolucion ??
              "Administración está revisando tu reporte. No se aplican sanciones automáticas."}
          </p>
        </>
      )}
    </main>
  );
}
