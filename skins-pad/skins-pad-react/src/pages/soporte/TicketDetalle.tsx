import { useEffect, useState, type FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { useAuth } from "../../context/AuthContext";
import useSoporte from "../../hooks/useSoporte";
import {
  soporte,
  textoEnum,
  type Archivo,
  type Ticket,
  type EstadoCaso,
  type Prioridad,
} from "../../services/soporte.service";
import ConversacionTicket from "../../components/soporte/ConversacionTicket";
import EstadoBadge from "../../components/soporte/EstadoBadge";
import { CargaCaso, HistorialCaso } from "../../components/soporte/ElementosSoporte";
import { EvidenciasInput } from "../../components/soporte/Evidencias";
export default function TicketDetalle() {
  const { id } = useParams(),
    { usuario } = useAuth(),
    admin = usuario?.rol === "admin";
  const carga = useSoporte<Ticket>("/tickets/" + id);
  const t = carga.datos;
  const [texto, setTexto] = useState(""),
    [adjuntos, setAdjuntos] = useState<Archivo[]>([]),
    [leyendo, setLeyendo] = useState(false),
    [error, setError] = useState(""),
    [aviso, setAviso] = useState(""),
    [ocupado, setOcupado] = useState(false),
    [estado, setEstado] = useState<EstadoCaso>("EN_REVISION"),
    [prioridad, setPrioridad] = useState<Prioridad>("NORMAL"),
    [motivo, setMotivo] = useState(""),
    [asignado, setAsignado] = useState("");
  useEffect(() => {
    if (t && admin) {
      setEstado(t.estado as EstadoCaso);
      setPrioridad(t.prioridad ?? "NORMAL");
      setAsignado(t.asignado ?? "");
    }
  }, [t, admin]);
  async function ejecutar(fn: () => Promise<unknown>) {
    if (ocupado || leyendo) return;
    setOcupado(true);
    setError("");
    setAviso("");
    try {
      await fn();
      setAviso("Cambio guardado.");
      carga.recargar();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setOcupado(false);
    }
  }
  function responder(e: FormEvent) {
    e.preventDefault();
    if (t)
      void ejecutar(async () => {
        await soporte.responder(t.id, texto, adjuntos);
        setTexto("");
        setAdjuntos([]);
      });
  }
  const abierto = t && ["ABIERTO", "EN_REVISION", "En atención"].includes(t.estado);
  return (
    <main className="container py-4 soporte-contenido">
      <Link to={admin ? "/admin/soporte" : "/cliente/soporte"}>Volver a soporte</Link>
      <h1 className="h3 mt-3">Ticket #{id}</h1>
      <CargaCaso {...carga} />
      {error && (
        <p role="alert" className="alert alert-danger">
          {error}
        </p>
      )}
      {aviso && <p role="status">{aviso}</p>}
      {t && (
        <>
          <h2 className="h4">{t.asunto}</h2>
          <p>
            <EstadoBadge estado={t.estado} /> {t.prioridad && <EstadoBadge estado={t.prioridad} />}
          </p>
          {(t.operacionId || t.armaId) && (
            <p>
              Contexto: operación {t.operacionId ?? "—"} · publicación {t.armaId ?? "—"}
            </p>
          )}
          <ConversacionTicket ticket={t} />
          {abierto ? (
            <form onSubmit={responder}>
              <fieldset disabled={ocupado || leyendo}>
                <label className="d-block">
                  Nuevo mensaje
                  <textarea
                    className="form-control"
                    required
                    maxLength={4000}
                    rows={4}
                    value={texto}
                    onChange={(e) => setTexto(e.target.value)}
                  />
                </label>
                <EvidenciasInput
                  value={adjuntos}
                  onChange={setAdjuntos}
                  onProcesando={setLeyendo}
                />
                <button className="btn btn-primary">Enviar mensaje</button>
              </fieldset>
            </form>
          ) : (
            <p>El ticket está finalizado. Crea otro si necesitas atención adicional.</p>
          )}
          {!admin && t.estado !== "Cerrado" && (
            <button
              disabled={ocupado}
              className="btn btn-outline-warning mt-3"
              onClick={() => {
                if (window.confirm("¿Cerrar este ticket? Después no podrás añadir mensajes."))
                  void ejecutar(() => soporte.cerrar(t));
              }}
            >
              Cerrar ticket
            </button>
          )}
          {admin && (
            <section className="border rounded p-3 mt-4">
              <h2 className="h5">Gestión administrativa</h2>
              <p>Asignado: {t.asignado ?? "Sin asignar"}</p>
              <fieldset disabled={ocupado}>
                <label className="d-block mb-3">
                  Motivo obligatorio
                  <textarea
                    className="form-control"
                    maxLength={1000}
                    value={motivo}
                    onChange={(e) => setMotivo(e.target.value)}
                  />
                </label>
                <div className="row g-3">
                  <label className="col-md-6">
                    Estado
                    <select
                      className="form-select"
                      value={estado}
                      onChange={(e) => setEstado(e.target.value as EstadoCaso)}
                    >
                      {[
                        t.estado,
                        ...(abierto
                          ? ["EN_REVISION", "RESUELTO", "RECHAZADO", "CERRADO"]
                          : t.estado !== "CERRADO"
                            ? ["CERRADO"]
                            : []),
                      ]
                        .filter((v, i, a) => a.indexOf(v) === i)
                        .map((v) => (
                          <option key={v} value={v}>
                            {textoEnum(v)}
                          </option>
                        ))}
                    </select>
                  </label>
                  <label className="col-md-6">
                    Prioridad
                    <select
                      className="form-select"
                      value={prioridad}
                      onChange={(e) => setPrioridad(e.target.value as Prioridad)}
                    >
                      {["NORMAL", "ALTA", "URGENTE"].map((v) => (
                        <option key={v} value={v}>
                          {textoEnum(v)}
                        </option>
                      ))}
                    </select>
                  </label>
                </div>
                <button
                  className="btn btn-outline-warning mt-3"
                  disabled={!motivo.trim()}
                  onClick={() => {
                    if (window.confirm("¿Aplicar el cambio al ticket?"))
                      void ejecutar(() => soporte.cambiarTicket(t, estado, prioridad, motivo));
                  }}
                >
                  Actualizar estado y prioridad
                </button>
                <label className="d-block mt-3">
                  ID de administrador (vacío para quitar asignación)
                  <input
                    className="form-control"
                    maxLength={80}
                    value={asignado}
                    onChange={(e) => setAsignado(e.target.value)}
                  />
                </label>
                <button
                  disabled={!motivo.trim()}
                  className="btn btn-outline-light mt-2"
                  onClick={() =>
                    void ejecutar(() =>
                      soporte.asignar("tickets", t.id, t.version, asignado || null, motivo),
                    )
                  }
                >
                  Guardar asignación
                </button>
                <button className="btn btn-link" onClick={() => setAsignado(usuario?.id ?? "")}>
                  Asignarme
                </button>
              </fieldset>
              <HistorialCaso eventos={t.eventos} />
            </section>
          )}
        </>
      )}
    </main>
  );
}
