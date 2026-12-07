import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import useSoporte from "../../hooks/useSoporte";
import {
  soporte,
  categoriasTicket,
  textoEnum,
  type Archivo,
  type Ticket,
} from "../../services/soporte.service";
import EstadoBadge from "../../components/soporte/EstadoBadge";
import { EvidenciasInput } from "../../components/soporte/Evidencias";
import { CargaCaso, fechaCaso } from "../../components/soporte/ElementosSoporte";
export default function SoporteInicio() {
  const lista = useSoporte<Ticket[]>("/tickets/mis-tickets"),
    navigate = useNavigate();
  const [asunto, setAsunto] = useState(""),
    [categoria, setCategoria] = useState("OTRO"),
    [contenido, setContenido] = useState(""),
    [operacion, setOperacion] = useState(""),
    [arma, setArma] = useState(""),
    [adjuntos, setAdjuntos] = useState<Archivo[]>([]),
    [leyendo, setLeyendo] = useState(false),
    [error, setError] = useState(""),
    [ocupado, setOcupado] = useState(false);
  async function crear(e: FormEvent) {
    e.preventDefault();
    if (ocupado || leyendo) return;
    setOcupado(true);
    setError("");
    try {
      const t = await soporte.crearTicket({
        asunto,
        categoria,
        contenido,
        operacionId: operacion ? Number(operacion) : undefined,
        armaId: arma ? Number(arma) : undefined,
        adjuntos,
      });
      navigate("/cliente/soporte/tickets/" + t.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setOcupado(false);
    }
  }
  return (
    <main className="container py-4 soporte-contenido">
      <h1>Soporte</h1>
      <p>
        Conversa con administración sobre tu cuenta, pagos o publicaciones. Puedes crear hasta 5
        tickets al día.
      </p>
      <Link className="btn btn-outline-light mb-3" to="/cliente/soporte/reportes">
        Mis reportes
      </Link>
      <details className="border rounded p-3 mb-4">
        <summary className="h5 mb-0">Crear ticket</summary>
        <form onSubmit={(e) => void crear(e)} className="mt-3">
          <fieldset disabled={ocupado || leyendo}>
            <label className="d-block mb-3">
              Asunto
              <input
                className="form-control"
                required
                maxLength={160}
                value={asunto}
                onChange={(e) => setAsunto(e.target.value)}
              />
            </label>
            <label className="d-block mb-3">
              Categoría
              <select
                className="form-select"
                value={categoria}
                onChange={(e) => setCategoria(e.target.value)}
              >
                {categoriasTicket.map((c) => (
                  <option key={c} value={c}>
                    {textoEnum(c)}
                  </option>
                ))}
              </select>
            </label>
            <label className="d-block mb-3">
              Descripción
              <textarea
                className="form-control"
                required
                rows={4}
                maxLength={4000}
                value={contenido}
                onChange={(e) => setContenido(e.target.value)}
              />
            </label>
            <div className="row g-3">
              <label className="col-md-6">
                ID de operación propia (opcional)
                <input
                  className="form-control"
                  type="number"
                  min={1}
                  value={operacion}
                  onChange={(e) => setOperacion(e.target.value)}
                />
              </label>
              <label className="col-md-6">
                ID de publicación (opcional)
                <input
                  className="form-control"
                  type="number"
                  min={1}
                  value={arma}
                  onChange={(e) => setArma(e.target.value)}
                />
              </label>
            </div>
            <EvidenciasInput value={adjuntos} onChange={setAdjuntos} onProcesando={setLeyendo} />
            <button className="btn btn-primary">{ocupado ? "Creando…" : "Crear ticket"}</button>
          </fieldset>
          {error && (
            <p role="alert" className="alert alert-danger mt-3">
              {error}
            </p>
          )}
        </form>
      </details>
      <h2 className="h4">Mis tickets</h2>
      <CargaCaso {...lista} />
      {lista.datos?.length === 0 && (
        <p>No tienes tickets. Puedes crear uno cuando necesites ayuda.</p>
      )}
      <div className="list-group">
        {lista.datos?.map((t) => (
          <Link
            key={t.id}
            className="list-group-item list-group-item-action"
            to={"/cliente/soporte/tickets/" + t.id}
          >
            <strong>
              #{t.id} · {t.asunto}
            </strong>{" "}
            <EstadoBadge estado={t.estado} />
            <p className="mb-0">
              {textoEnum(t.categoria)} · {fechaCaso(t.actualizada)}
            </p>
          </Link>
        ))}
      </div>
    </main>
  );
}
