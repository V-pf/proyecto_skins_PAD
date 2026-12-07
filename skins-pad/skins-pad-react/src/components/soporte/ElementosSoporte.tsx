import { useEffect, useRef, type ReactNode } from "react";
import type { Evento } from "../../services/soporte.service";
export const fechaCaso = (s: string) =>
  new Date(s).toLocaleString("es-CL", { timeZone: "America/Santiago" });
export function CargaCaso({
  cargando,
  error,
  recargar,
}: {
  cargando: boolean;
  error: string;
  recargar: () => void;
}) {
  return (
    <>
      {cargando && <p role="status">Cargando…</p>}
      {error && (
        <div role="alert" className="alert alert-danger">
          {error}{" "}
          <button className="btn btn-outline-light" onClick={recargar}>
            Reintentar
          </button>
        </div>
      )}
    </>
  );
}
export function DialogoSoporte({
  titulo,
  cerrar,
  children,
}: {
  titulo: string;
  cerrar: () => void;
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const previo = document.activeElement as HTMLElement | null;
    const dialogo = ref.current;
    dialogo?.showModal();
    return () => {
      dialogo?.close();
      previo?.focus();
    };
  }, []);
  return (
    <dialog
      ref={ref}
      aria-label={titulo}
      className="soporte-dialogo"
      onCancel={(e) => {
        e.preventDefault();
        cerrar();
      }}
    >
      <div className="d-flex justify-content-between gap-3">
        <h2 className="h4">{titulo}</h2>
        <button type="button" className="btn btn-outline-light" onClick={cerrar}>
          Cerrar
        </button>
      </div>
      {children}
    </dialog>
  );
}
export function HistorialCaso({ eventos }: { eventos: Evento[] }) {
  return (
    <section className="mt-4">
      <h2 className="h5">Historial de acciones</h2>
      {!eventos.length && <p>Sin eventos.</p>}
      <ol>
        {eventos.map((e) => (
          <li key={e.id} className="mb-2">
            <strong>{e.accion}</strong> · {fechaCaso(e.fecha)} · {e.autor}
            <br />
            {e.anterior ?? "—"} → {e.nuevo ?? "—"}
            <p className="soporte-texto">{e.motivo}</p>
          </li>
        ))}
      </ol>
    </section>
  );
}
