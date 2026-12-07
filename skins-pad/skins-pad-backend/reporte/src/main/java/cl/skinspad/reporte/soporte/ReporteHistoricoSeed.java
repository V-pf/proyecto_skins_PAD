package cl.skinspad.reporte.soporte;

import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.ConsultaHistorica;
import cl.skinspad.datosprueba.PrecargaConDependencias;
import cl.skinspad.reporte.config.InternalApiKey;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import static cl.skinspad.datosprueba.DatosHistoricos.*;
import static cl.skinspad.reporte.soporte.EstadosSoporte.*;

@Component
@CargarDatosHistoricos
class ReporteHistoricoSeed extends PrecargaConDependencias {
    private record Caso(
            Cuenta reportante,
            Cuenta denunciado,
            Objetivo tipo,
            String codigo,
            Motivo motivo,
            Estado estado,
            Prioridad prioridad,
            int dias,
            String descripcion,
            String resolucion) {}

    private static final List<Caso> CASOS =
            List.of(
                    new Caso(
                            LUCAS,
                            SOFIA,
                            Objetivo.USUARIO,
                            null,
                            Motivo.SUPLANTACION,
                            Estado.RECHAZADO,
                            Prioridad.NORMAL,
                            127,
                            "El nombre del perfil se parece al de otra cuenta conocida.",
                            "No se encontraron antecedentes de suplantación."),
                    new Caso(
                            CAMILA,
                            DIEGO,
                            Objetivo.PUBLICACION,
                            "V28",
                            Motivo.SKIN_NO_COINCIDE_CON_DESCRIPCION,
                            Estado.RESUELTO,
                            Prioridad.NORMAL,
                            87,
                            "Quisiera verificar el desgaste indicado en la ficha de la skin.",
                            "El desgaste informado coincidía con el registro de la publicación."),
                    new Caso(
                            DIEGO,
                            SOFIA,
                            Objetivo.OPERACION,
                            "CANCELADA",
                            Motivo.OTRO,
                            Estado.RESUELTO,
                            Prioridad.NORMAL,
                            19,
                            "La compra fue cancelada y solicito confirmar si tenía fondos retenidos.",
                            "Se confirmó que la compra se canceló antes de recibir fondos."),
                    new Caso(
                            SOFIA,
                            DIEGO,
                            Objetivo.PUBLICACION,
                            "CAT-AWP",
                            Motivo.PRECIO_EXORBITANTE,
                            Estado.ABIERTO,
                            Prioridad.NORMAL,
                            2,
                            "Solicito revisar el precio frente a ventas de skins similares.",
                            null),
                    new Caso(
                            CAMILA,
                            DIEGO,
                            Objetivo.OPERACION,
                            "DISPUTA",
                            Motivo.FRAUDE_EN_OPERACION,
                            Estado.EN_REVISION,
                            Prioridad.ALTA,
                            2,
                            "El intercambio quedó en revisión y quiero confirmar qué skin recibió el personal.",
                            null),
                    new Caso(
                            VALENTINA,
                            LUCAS,
                            Objetivo.USUARIO,
                            null,
                            Motivo.OTRO,
                            Estado.ABIERTO,
                            Prioridad.NORMAL,
                            1,
                            "Solicito revisar los antecedentes de un perfil con datos inconsistentes.",
                            null));

    private final String catalogoUrl;
    private final String pagoUrl;
    private final InternalApiKey clave;
    private final ReporteRepository reportes;
    private final SoporteEventoRepository eventos;
    private final SoporteNotificacionRepository avisos;
    private final TransactionTemplate transaccion;

    ReporteHistoricoSeed(
            @Value("${CATALOGO_URL:http://localhost:8081}") String catalogoUrl,
            @Value("${PAGO_URL:http://localhost:8084}") String pagoUrl,
            InternalApiKey clave,
            ReporteRepository reportes,
            SoporteEventoRepository eventos,
            SoporteNotificacionRepository avisos,
            TransactionTemplate transaccion) {
        this.catalogoUrl = catalogoUrl;
        this.pagoUrl = pagoUrl;
        this.clave = clave;
        this.reportes = reportes;
        this.eventos = eventos;
        this.avisos = avisos;
        this.transaccion = transaccion;
    }

    @Override
    protected boolean cargarDatos() {
        var pendientes =
                CASOS.stream()
                        .filter(
                                c ->
                                        !reportes.existsByReportanteIdAndDescripcion(
                                                c.reportante().id(), c.descripcion()))
                        .toList();
        if (pendientes.isEmpty()) return true;
        var publicaciones = ConsultaHistorica.publicaciones(catalogoUrl);
        var operaciones = ConsultaHistorica.operaciones(pagoUrl, clave.value());
        if (pendientes.stream().anyMatch(c -> objetivo(c, publicaciones, operaciones) == null))
            return false;
        transaccion.executeWithoutResult(
                estado -> {
                    for (var caso : pendientes)
                        guardar(caso, objetivo(caso, publicaciones, operaciones));
                });
        return true;
    }

    private String objetivo(
            Caso caso,
            Map<String, ConsultaHistorica.Publicacion> publicaciones,
            Map<String, ConsultaHistorica.Operacion> operaciones) {
        return switch (caso.tipo()) {
            case USUARIO -> caso.denunciado().id();
            case PUBLICACION -> {
                var publicacion = publicaciones.get(caso.codigo());
                yield publicacion == null ? null : publicacion.id().toString();
            }
            case OPERACION -> {
                var operacion = operaciones.get(PREFIJO_PAGO + caso.codigo());
                yield operacion == null ? null : operacion.operacionId().toString();
            }
        };
    }

    private void guardar(Caso caso, String objetivo) {
        var fecha =
                LocalDate.now(ZONA).minusDays(caso.dias()).atTime(11, 45).atZone(ZONA).toInstant();
        var seguimiento = fecha.plus(Duration.ofHours(2));
        var reporte = new Reporte();
        reporte.setReportanteId(caso.reportante().id());
        reporte.setDenunciadoId(caso.denunciado().id());
        reporte.setTipoObjetivo(caso.tipo());
        reporte.setObjetivoId(objetivo);
        reporte.setMotivo(caso.motivo());
        reporte.setDescripcion(caso.descripcion());
        reporte.setEstado(caso.estado());
        reporte.setPrioridad(caso.prioridad());
        reporte.setFechaCreacion(fecha);
        if (abierto(caso.estado())) {
            reporte.setClaveAbierta(caso.reportante().id() + ":" + caso.tipo() + ":" + objetivo);
        } else {
            reporte.setFechaResolucion(seguimiento);
            reporte.setAdminResolutorId(PERSONAL);
            reporte.setResolucion(caso.resolucion());
            reporte.setAccionTomada(Accion.SIN_ACCION);
        }
        if (caso.estado() != Estado.ABIERTO) reporte.setAdminAsignadoId(PERSONAL);
        reportes.saveAndFlush(reporte);
        eventos.save(
                new SoporteEvento(
                        "REPORTE",
                        reporte.getId(),
                        caso.reportante().id(),
                        "CREAR",
                        null,
                        Estado.ABIERTO,
                        "Reporte creado",
                        fecha));
        if (caso.estado() != Estado.ABIERTO) {
            eventos.save(
                    new SoporteEvento(
                            "REPORTE",
                            reporte.getId(),
                            PERSONAL,
                            "ESTADO",
                            Estado.ABIERTO,
                            caso.estado(),
                            caso.resolucion() == null ? "Revisión iniciada" : caso.resolucion(),
                            seguimiento));
        }
        boolean abierto = abierto(caso.estado());
        avisos.save(
                new SoporteNotificacion(
                        "R-HIST-" + reporte.getId(),
                        abierto ? "ADMIN" : caso.reportante().id(),
                        abierto
                                ? "Reporte pendiente de revisión"
                                : "Tu reporte tiene una resolución",
                        (abierto ? "/admin" : "/cliente") + "/soporte/reportes/" + reporte.getId(),
                        abierto ? fecha : seguimiento));
    }
}
