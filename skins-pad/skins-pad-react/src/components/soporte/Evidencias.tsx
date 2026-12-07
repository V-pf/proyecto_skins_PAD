import { useState } from "react";
import type { Archivo, Adjunto } from "../../services/soporte.service";
import { descargarAdjunto } from "../../services/http";
export function EvidenciasInput({
  value,
  onChange,
  disabled = false,
  onProcesando,
}: {
  value: Archivo[];
  onChange: (a: Archivo[]) => void;
  disabled?: boolean;
  onProcesando?: (v: boolean) => void;
}) {
  const [error, setError] = useState(""),
    [leyendo, setLeyendo] = useState(false);
  async function cargar(files: FileList | null) {
    setError("");
    const lista = Array.from(files ?? []);
    if (
      lista.length > 3 ||
      lista.some((f) => !["image/png", "image/jpeg"].includes(f.type) || f.size > 524288)
    ) {
      setError("Selecciona hasta 3 imágenes PNG/JPEG de máximo 512 KiB cada una.");
      onChange([]);
      return;
    }
    setLeyendo(true);
    onProcesando?.(true);
    try {
      onChange(
        await Promise.all(
          lista.map(
            (f) =>
              new Promise<Archivo>((resolve, reject) => {
                const reader = new FileReader();
                reader.onload = () =>
                  resolve({
                    nombre: f.name.slice(0, 100),
                    mime: f.type,
                    base64: String(reader.result).split(",")[1],
                  });
                reader.onerror = () => reject(new Error("No se pudo leer la imagen"));
                reader.readAsDataURL(f);
              }),
          ),
        ),
      );
    } catch (e) {
      setError((e as Error).message);
      onChange([]);
    } finally {
      setLeyendo(false);
      onProcesando?.(false);
    }
  }
  return (
    <div className="my-3">
      <label className="form-label">
        Evidencias (opcional)
        <input
          type="file"
          className="form-control"
          accept="image/png,image/jpeg"
          multiple
          disabled={disabled || leyendo}
          onChange={(e) => void cargar(e.target.files)}
        />
      </label>
      <p className="mb-1">
        Hasta 3 PNG/JPEG, 512 KiB cada uno. No incluyas claves ni datos de pago.
      </p>
      {leyendo && <p role="status">Leyendo imágenes…</p>}
      {value.length > 0 && <p>{value.length} imágenes listas para enviar</p>}
      {error && <p role="alert">{error}</p>}
    </div>
  );
}
export function AdjuntosCaso({ adjuntos }: { adjuntos: Adjunto[] }) {
  const [error, setError] = useState("");
  return (
    <>
      {adjuntos.map((a) => (
        <button
          key={a.id}
          type="button"
          className="btn btn-sm btn-outline-light me-2 mb-2"
          onClick={() => {
            setError("");
            void descargarAdjunto(
              a.id,
              a.nombre,
              a.mensajeId === null ? "reportes" : "tickets",
            ).catch((e) => setError(e.message));
          }}
        >
          Descargar {a.nombre}
        </button>
      ))}
      {error && <p role="alert">{error}</p>}
    </>
  );
}
