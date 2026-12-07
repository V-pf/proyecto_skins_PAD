import { useCallback, useState } from "react";
import { useCarga } from "../../hooks/useCarga";
import { formatoCLP } from "../../lib/formato";
import {
  operacionService,
  type PaginaHistorialUsuario,
  type TipoHistorialUsuario,
} from "../../services/operacion.service";
import type { Usuario } from "../../types";
import { nombreEstadoOperacion } from "./EstadoOperacionBadge";

const HISTORIAL_VACIO: PaginaHistorialUsuario = { filas: [], total: 0, pagina: 0, tamano: 0 };
const FECHA = new Intl.DateTimeFormat("es-CL", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: "America/Santiago",
});

export default function HistorialUsuario({
  usuarioId,
  usuarios,
}: {
  usuarioId: string;
  usuarios: Usuario[];
}) {
  const [tipo, setTipo] = useState<TipoHistorialUsuario>("todas");
  const [pagina, setPagina] = useState(0);
  const cargar = useCallback(
    (signal: AbortSignal) => operacionService.historialUsuario(usuarioId, tipo, pagina, signal),
    [usuarioId, tipo, pagina],
  );
  const { datos, cargando, error, recargar } = useCarga(cargar, HISTORIAL_VACIO);
  const nombres = new Map(usuarios.map((usuario) => [usuario.id, usuario.usuario]));

  return (
    <div>
      <label className="form-label" htmlFor="tipo-historial-usuario">
        Tipo de operación
      </label>
      <select
        id="tipo-historial-usuario"
        className="form-select mb-3"
        value={tipo}
        onChange={(e) => {
          setTipo(e.target.value as TipoHistorialUsuario);
          setPagina(0);
        }}
      >
        <option value="todas">Todas</option>
        <option value="compras">Compras</option>
        <option value="ventas">Ventas</option>
      </select>
      {cargando ? (
        <p className="mb-0" role="status">
          Cargando historial…
        </p>
      ) : error ? (
        <div className="alert alert-danger mb-0" role="alert">
          {error}{" "}
          <button
            type="button"
            className="btn btn-sm btn-outline-light"
            onClick={() => void recargar()}
          >
            Reintentar
          </button>
        </div>
      ) : !datos.filas.length ? (
        <p className="mb-0">No hay operaciones para este filtro.</p>
      ) : (
        <>
          <ul className="list-group list-group-flush">
            {datos.filas.map((fila) => {
              const compra = fila.compradorId === usuarioId;
              const contraparteId = compra ? fila.vendedorId : fila.compradorId;
              const contraparte =
                nombres.get(contraparteId) ??
                (contraparteId === "LEGACY_DESCONOCIDO" ? "Sin identificar" : contraparteId);
              return (
                <li key={fila.id} className="list-group-item bg-transparent px-0">
                  <strong className="text-break">{fila.nombre}</strong>
                  <p className="small mb-1">
                    {compra ? "Compra" : "Venta"} ·{" "}
                    {nombreEstadoOperacion(fila.estado, fila.simulado ?? false)}
                  </p>
                  <p className="small text-body-secondary text-break mb-0">
                    {compra ? "Vendedor" : "Comprador"} {contraparte} ·{" "}
                    {fila.precio === null ? "Precio no disponible" : formatoCLP(fila.precio)}
                  </p>
                  <p className="small text-body-secondary mb-0">
                    <time dateTime={fila.creada}>{FECHA.format(new Date(fila.creada))}</time> ·
                    Operación #{fila.id} · Pago #{fila.pagoId}
                  </p>
                </li>
              );
            })}
          </ul>
          {datos.total > datos.tamano && (
            <nav
              className="d-flex flex-wrap align-items-center justify-content-between gap-2 mt-3"
              aria-label="Páginas del historial"
            >
              <button
                type="button"
                className="btn btn-sm btn-outline-light"
                disabled={datos.pagina === 0}
                onClick={() => setPagina(datos.pagina - 1)}
              >
                Anterior
              </button>
              <span className="small">
                Página {datos.pagina + 1} de {Math.ceil(datos.total / datos.tamano)}
              </span>
              <button
                type="button"
                className="btn btn-sm btn-outline-light"
                disabled={(datos.pagina + 1) * datos.tamano >= datos.total}
                onClick={() => setPagina(datos.pagina + 1)}
              >
                Siguiente
              </button>
            </nav>
          )}
        </>
      )}
    </div>
  );
}
