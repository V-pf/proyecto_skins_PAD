package cl.skinspad.calificacion.config;

import cl.skinspad.calificacion.domain.Resena;
import cl.skinspad.calificacion.repository.ResenaRepository;
import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.ConsultaHistorica;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.datosprueba.PrecargaConDependencias;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@CargarDatosHistoricos
class CalificacionHistoricaSeed extends PrecargaConDependencias {
    private static final List<String> POSITIVAS =
            List.of(
                    "La skin coincidió con la publicación y la entrega fue rápida.",
                    "Buen precio. El intercambio se completó según lo indicado.",
                    "El desgaste coincidía con la ficha y recibí la skin el mismo día.");
    private static final List<String> REGULARES =
            List.of(
                    "La skin coincidía, pero la entrega tardó más de lo esperado.",
                    "El intercambio se completó. Habría agradecido más detalles en la publicación.");

    private final String pagoUrl;
    private final Environment entorno;
    private final ResenaRepository resenas;
    private final TransactionTemplate transaccion;

    CalificacionHistoricaSeed(
            @Value("${PAGO_URL:http://localhost:8084}") String pagoUrl,
            Environment entorno,
            ResenaRepository resenas,
            TransactionTemplate transaccion) {
        this.pagoUrl = pagoUrl;
        this.entorno = entorno;
        this.resenas = resenas;
        this.transaccion = transaccion;
    }

    @Override
    protected boolean cargarDatos() {
        var operaciones =
                ConsultaHistorica.operaciones(pagoUrl, ConsultaHistorica.claveInterna(entorno));
        var compras =
                DatosHistoricos.COMPRAS.stream()
                        .filter(c -> c.puntaje() != null)
                        .sorted(Comparator.comparingInt(DatosHistoricos.Compra::dias).reversed())
                        .toList();
        if (compras.stream().anyMatch(c -> !operaciones.containsKey(c.referencia()))) return false;
        transaccion.executeWithoutResult(
                estado -> {
                    for (var compra : compras) {
                        var operacion = operaciones.get(compra.referencia());
                        if (operacion.completada() != null
                                && "COMPLETADA".equals(operacion.estado())
                                && !resenas.existsByOperacionId(operacion.operacionId())) {
                            guardar(compra, operacion);
                        }
                    }
                });
        return true;
    }

    private void guardar(DatosHistoricos.Compra compra, ConsultaHistorica.Operacion operacion) {
        var resena = new Resena();
        resena.setOperacionId(operacion.operacionId());
        resena.setCompradorId(compra.comprador().id());
        resena.setVendedorId(compra.vendedor().id());
        resena.setPuntaje(compra.puntaje());
        var comentarios =
                compra.puntaje().compareTo(BigDecimal.valueOf(4)) >= 0 ? POSITIVAS : REGULARES;
        resena.setComentario(comentarios.get(compra.dias() % comentarios.size()));
        Instant fecha = operacion.completada().plus(Duration.ofHours(2));
        resena.setFecha(fecha.isAfter(Instant.now()) ? Instant.now() : fecha);
        resenas.save(resena);
    }
}
