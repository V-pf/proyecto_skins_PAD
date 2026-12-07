package cl.skinspad.ticket.soporte;

import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.ConsultaHistorica;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.datosprueba.PrecargaConDependencias;
import cl.skinspad.ticket.config.InternalApiKey;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import static cl.skinspad.datosprueba.DatosHistoricos.*;
import static cl.skinspad.ticket.soporte.EstadosSoporte.*;

@Component
@CargarDatosHistoricos
class TicketHistoricoSeed extends PrecargaConDependencias {
    private record Caso(
            Cuenta cuenta,
            String asunto,
            Categoria categoria,
            Estado estado,
            Prioridad prioridad,
            int dias,
            String operacion,
            String consulta,
            String respuesta) {}

    private static final List<Caso> CASOS =
            List.of(
                    new Caso(
                            DIEGO,
                            "Comprobante de retiro",
                            Categoria.SALDO,
                            Estado.RESUELTO,
                            Prioridad.NORMAL,
                            83,
                            null,
                            "¿Dónde puedo ver el comprobante de mi retiro?",
                            "El retiro aparece con su referencia en tu billetera."),
                    new Caso(
                            SOFIA,
                            "Actualizar el enlace de Steam",
                            Categoria.CUENTA,
                            Estado.CERRADO,
                            Prioridad.NORMAL,
                            62,
                            null,
                            "Cambié mi nombre de Steam y quiero actualizar el perfil.",
                            "Puedes editar el enlace desde tu perfil."),
                    new Caso(
                            VALENTINA,
                            "Revisar datos de una venta",
                            Categoria.PUBLICACION,
                            Estado.RESUELTO,
                            Prioridad.NORMAL,
                            31,
                            "V15",
                            "Quisiera corroborar qué publicación correspondía a esta venta.",
                            "El detalle de la operación muestra la publicación y su precio."),
                    new Caso(
                            CAMILA,
                            "Validación de una operación en disputa",
                            Categoria.PAGO,
                            Estado.EN_REVISION,
                            Prioridad.ALTA,
                            0,
                            "DISPUTA",
                            "Necesito confirmar si el cobro sigue retenido durante la revisión.",
                            "Revisaremos los movimientos y el estado de custodia."),
                    new Caso(
                            LUCAS,
                            "Seguimiento de entrega en custodia",
                            Categoria.PAGO,
                            Estado.ABIERTO,
                            Prioridad.ALTA,
                            0,
                            "CUSTODIA",
                            "La skin ya fue recibida por el personal. ¿Dónde confirmo el siguiente paso?",
                            null),
                    new Caso(
                            CAMILA,
                            "Consulta sobre el gráfico de precios",
                            Categoria.OTRO,
                            Estado.ABIERTO,
                            Prioridad.NORMAL,
                            2,
                            null,
                            "Quisiera saber qué ventas se consideran al comparar una skin similar.",
                            null));

    private final String pagoUrl;
    private final InternalApiKey clave;
    private final TicketRepository tickets;
    private final TicketMensajeRepository mensajes;
    private final SoporteEventoRepository eventos;
    private final SoporteNotificacionRepository avisos;
    private final TransactionTemplate transaccion;

    TicketHistoricoSeed(
            @Value("${PAGO_URL:http://localhost:8084}") String pagoUrl,
            InternalApiKey clave,
            TicketRepository tickets,
            TicketMensajeRepository mensajes,
            SoporteEventoRepository eventos,
            SoporteNotificacionRepository avisos,
            TransactionTemplate transaccion) {
        this.pagoUrl = pagoUrl;
        this.clave = clave;
        this.tickets = tickets;
        this.mensajes = mensajes;
        this.eventos = eventos;
        this.avisos = avisos;
        this.transaccion = transaccion;
    }

    @Override
    protected boolean cargarDatos() {
        var pendientes =
                CASOS.stream()
                        .filter(
                                caso ->
                                        !tickets.existsByUsuarioIdAndAsunto(
                                                caso.cuenta().id(), caso.asunto()))
                        .toList();
        if (pendientes.isEmpty()) return true;
        var operaciones = ConsultaHistorica.operaciones(pagoUrl, clave.value());
        if (pendientes.stream()
                .map(Caso::operacion)
                .filter(java.util.Objects::nonNull)
                .anyMatch(codigo -> !operaciones.containsKey(PREFIJO_PAGO + codigo))) return false;
        transaccion.executeWithoutResult(
                estado -> {
                    for (var caso : pendientes)
                        guardar(caso, operaciones.get(PREFIJO_PAGO + caso.operacion()));
                });
        return true;
    }

    private void guardar(Caso caso, ConsultaHistorica.Operacion operacion) {
        boolean contestado = caso.respuesta() != null;
        Instant fecha =
                caso.dias() == 0
                        ? operacion.creada().plus(Duration.ofHours(2))
                        : LocalDate.now(ZONA)
                                .minusDays(caso.dias())
                                .atTime(11, 30)
                                .atZone(ZONA)
                                .toInstant();
        Instant actualizada = contestado ? fecha.plus(Duration.ofHours(1)) : fecha;
        var ticket = new Ticket();
        ticket.setUsuarioId(caso.cuenta().id());
        ticket.setAsunto(caso.asunto());
        ticket.setCategoria(caso.categoria());
        ticket.setEstado(caso.estado());
        ticket.setPrioridad(caso.prioridad());
        ticket.setFechaCreacion(fecha);
        ticket.setFechaActualizacion(actualizada);
        if (operacion != null) {
            ticket.setOperacionId(operacion.operacionId());
            ticket.setArmaId(operacion.productoId());
        }
        if (!abierto(caso.estado())) ticket.setFechaCierre(actualizada);
        if (contestado) ticket.setAdminAsignadoId(DatosHistoricos.PERSONAL);
        tickets.saveAndFlush(ticket);

        mensaje(ticket, caso.cuenta().id(), "cliente", caso.consulta(), fecha);
        eventos.save(
                new SoporteEvento(
                        "TICKET",
                        ticket.getId(),
                        caso.cuenta().id(),
                        "CREAR",
                        null,
                        Estado.ABIERTO,
                        "Ticket creado",
                        fecha));
        if (contestado) {
            mensaje(ticket, PERSONAL, "admin", caso.respuesta(), actualizada);
            eventos.save(
                    new SoporteEvento(
                            "TICKET",
                            ticket.getId(),
                            PERSONAL,
                            "ESTADO",
                            Estado.ABIERTO,
                            caso.estado(),
                            "Respuesta de soporte",
                            actualizada));
            avisos.save(
                    new SoporteNotificacion(
                            "T-HIST-" + ticket.getId(),
                            ticket.getUsuarioId(),
                            "Soporte respondió a tu ticket",
                            "/cliente/soporte/tickets/" + ticket.getId(),
                            actualizada));
        } else {
            avisos.save(
                    new SoporteNotificacion(
                            "T-HIST-" + ticket.getId(),
                            "ADMIN",
                            "Nuevo ticket de soporte",
                            "/admin/soporte/tickets/" + ticket.getId(),
                            fecha));
        }
    }

    private void mensaje(Ticket ticket, String autor, String rol, String contenido, Instant fecha) {
        var mensaje = new TicketMensaje();
        mensaje.setTicket(ticket);
        mensaje.setAutorId(autor);
        mensaje.setRolAutor(rol);
        mensaje.setContenido(contenido);
        mensaje.setFecha(fecha);
        mensajes.save(mensaje);
    }
}
