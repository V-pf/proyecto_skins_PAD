import type { Ticket } from "../../services/soporte.service";
import { fechaCaso } from "./ElementosSoporte";
import { AdjuntosCaso } from "./Evidencias";
export default function ConversacionTicket({ ticket }: { ticket: Ticket }) {
  return (
    <section aria-label="Conversación del ticket">
      {ticket.mensajes.map((m) => (
        <article key={m.id} className="soporte-mensaje">
          <p>
            <strong>{m.rol === "admin" ? "Soporte" : m.autor}</strong> ·{" "}
            <time dateTime={m.fecha}>{fechaCaso(m.fecha)}</time>
          </p>
          <p className="soporte-texto">{m.contenido}</p>
          <AdjuntosCaso adjuntos={ticket.adjuntos.filter((a) => a.mensajeId === m.id)} />
        </article>
      ))}
    </section>
  );
}
