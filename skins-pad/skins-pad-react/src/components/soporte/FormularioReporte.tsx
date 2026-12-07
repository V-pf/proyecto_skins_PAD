import { useState, type FormEvent } from "react";
import { useAuth } from "../../context/AuthContext";
import { Link } from "react-router-dom";
import {
  soporte,
  motivosReporte,
  textoEnum,
  type Archivo,
  type TipoObjetivo,
} from "../../services/soporte.service";
import { EvidenciasInput } from "./Evidencias";
import { DialogoSoporte } from "./ElementosSoporte";
export function FormularioReporte({
  tipo,
  objetivoId,
}: {
  tipo: TipoObjetivo;
  objetivoId: string;
}) {
  const [motivo, setMotivo] = useState("OTRO"),
    [descripcion, setDescripcion] = useState(""),
    [urls, setUrls] = useState(""),
    [adjuntos, setAdjuntos] = useState<Archivo[]>([]),
    [leyendo, setLeyendo] = useState(false),
    [error, setError] = useState(""),
    [enviando, setEnviando] = useState(false),
    [id, setId] = useState<number | null>(null);
  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (enviando || leyendo) return;
    setError("");
    const enlaces = urls
      .split("\n")
      .map((s) => s.trim())
      .filter(Boolean);
    try {
      if (
        enlaces.length > 3 ||
        enlaces.some((u) => {
          try {
            const x = new URL(u);
            return x.protocol !== "https:" || !!x.username || !!x.password;
          } catch {
            return true;
          }
        })
      )
        throw new Error("Usa hasta 3 enlaces HTTPS sin credenciales.");
      setEnviando(true);
      const r = await soporte.crearReporte({
        tipoObjetivo: tipo,
        objetivoId,
        motivo,
        descripcion,
        evidenciaUrls: enlaces,
        adjuntos,
      });
      setId(r.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setEnviando(false);
    }
  }
  if (id)
    return (
      <p role="status" className="alert alert-success">
        Reporte recibido. <Link to={"/cliente/soporte/reportes/" + id}>Consultar estado</Link>
      </p>
    );
  return (
    <form onSubmit={(e) => void enviar(e)}>
      <p>
        Objetivo: {textoEnum(tipo)} #{objetivoId}. Administración revisará la evidencia. Reportar no
        bloquea automáticamente al usuario ni la publicación.
      </p>
      <fieldset disabled={enviando || leyendo}>
        <label className="d-block mb-3">
          Motivo
          <select
            className="form-select"
            value={motivo}
            onChange={(e) => setMotivo(e.target.value)}
          >
            {motivosReporte.map((m) => (
              <option key={m} value={m}>
                {textoEnum(m)}
              </option>
            ))}
          </select>
        </label>
        <label className="d-block mb-3">
          Describe lo ocurrido
          <textarea
            className="form-control"
            required
            maxLength={4000}
            rows={4}
            value={descripcion}
            onChange={(e) => setDescripcion(e.target.value)}
          />
        </label>
        <label className="d-block">
          Enlaces de evidencia HTTPS (uno por línea, máximo 3)
          <textarea
            className="form-control"
            maxLength={1502}
            value={urls}
            onChange={(e) => setUrls(e.target.value)}
          />
        </label>
        <EvidenciasInput value={adjuntos} onChange={setAdjuntos} onProcesando={setLeyendo} />
        <button className="btn btn-warning">{enviando ? "Enviando…" : "Enviar reporte"}</button>
      </fieldset>
      {error && (
        <p role="alert" className="alert alert-danger mt-3">
          {error}
        </p>
      )}
    </form>
  );
}
export default function BotonReporte({
  tipo,
  objetivoId,
  propietario,
}: {
  tipo: TipoObjetivo;
  objetivoId: string;
  propietario?: string;
}) {
  const { usuario } = useAuth();
  const [abierto, setAbierto] = useState(false);
  if (!usuario || usuario.rol === "admin" || usuario.id === propietario) return null;
  return (
    <>
      <button
        type="button"
        className="btn btn-outline-warning btn-sm my-2"
        onClick={() => setAbierto(true)}
      >
        Reportar {textoEnum(tipo)}
      </button>
      {abierto && (
        <DialogoSoporte titulo="Reportar un problema" cerrar={() => setAbierto(false)}>
          <FormularioReporte tipo={tipo} objetivoId={objetivoId} />
        </DialogoSoporte>
      )}
    </>
  );
}
