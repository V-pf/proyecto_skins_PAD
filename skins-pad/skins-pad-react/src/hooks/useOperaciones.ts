import { useCallback, useEffect, useState } from "react";
import { operacionService, type VistaOperacion } from "../services/operacion.service";
export default function useOperaciones(vista: string) {
  const [datos, setDatos] = useState<VistaOperacion[]>([]),
    [error, setError] = useState(""),
    [cargando, setCargando] = useState(true),
    [revision, setRevision] = useState(0);
  const recargar = useCallback(() => setRevision((x) => x + 1), []);
  useEffect(() => {
    const abort = new AbortController();
    setCargando(true);
    setError("");
    operacionService
      .listar(vista, abort.signal)
      .then((v) => {
        if (!abort.signal.aborted) setDatos(v);
      })
      .catch((e) => {
        if (!abort.signal.aborted) setError(e.message);
      })
      .finally(() => {
        if (!abort.signal.aborted) setCargando(false);
      });
    return () => abort.abort();
  }, [vista, revision]);
  useEffect(() => {
    const timer = setInterval(recargar, 30000);
    window.addEventListener("focus", recargar);
    return () => {
      clearInterval(timer);
      window.removeEventListener("focus", recargar);
    };
  }, [recargar]);
  return { datos, error, cargando, recargar };
}
