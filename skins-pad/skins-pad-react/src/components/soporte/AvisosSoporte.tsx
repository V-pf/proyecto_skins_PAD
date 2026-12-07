import { Link } from "react-router-dom";
import useSoporte from "../../hooks/useSoporte";
import type { AvisoSoporte } from "../../services/soporte.service";
import { fechaCaso } from "./ElementosSoporte";
export default function AvisosSoporte() {
  const carga = useSoporte<AvisoSoporte[]>("/soporte/notificaciones", 30000);
  return (
    <details className="nav-item position-relative">
      <summary className="nav-link">Avisos de soporte ({carga.datos?.length ?? 0})</summary>
      <div
        className="position-absolute end-0 border rounded bg-body p-3 shadow"
        style={{ width: "min(360px,90vw)", maxHeight: "60vh", overflowY: "auto", zIndex: 1100 }}
      >
        {carga.error ? (
          <p role="alert">
            {carga.error} <button onClick={carga.recargar}>Reintentar</button>
          </p>
        ) : carga.cargando ? (
          <p>Cargando avisos…</p>
        ) : !carga.datos?.length ? (
          <p>No hay avisos.</p>
        ) : (
          carga.datos.map((n) => (
            <p key={n.enlace + "-" + n.id}>
              <Link to={n.enlace}>{n.texto}</Link>
              <br />
              <small>{fechaCaso(n.fecha)}</small>
            </p>
          ))
        )}
      </div>
    </details>
  );
}
