package cl.skinspad.reporte.soporte;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;
import static cl.skinspad.reporte.soporte.EstadosSoporte.*;

@Entity
@Table(
        name = "soporte_evento",
        indexes = @Index(name = "ix_soporte_evento", columnList = "entidad,entidadId,fecha"))
@org.hibernate.annotations.Immutable
@Getter
@NoArgsConstructor
public class SoporteEvento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false, length = 15)
    private String entidad;

    @Column(nullable = false, updatable = false)
    private Long entidadId;

    @Column(nullable = false, updatable = false, length = 80)
    private String autor;

    @Column(nullable = false, updatable = false)
    private Instant fecha = Instant.now();

    @Column(nullable = false, updatable = false, length = 40)
    private String accion;

    @Column(updatable = false, length = 200)
    private String anterior;

    @Column(updatable = false, length = 200)
    private String nuevo;

    @Column(updatable = false, length = 1200)
    private String motivo;

    public SoporteEvento(
            String e, Long id, String actor, String accion, Object a, Object b, String m) {
        this(e, id, actor, accion, a, b, m, Instant.now());
    }

    SoporteEvento(
            String entidad,
            Long entidadId,
            String autor,
            String accion,
            Object anterior,
            Object nuevo,
            String motivo,
            Instant fecha) {
        this.entidad = entidad;
        this.entidadId = entidadId;
        this.autor = autor;
        this.accion = accion;
        this.anterior = anterior == null ? null : anterior.toString();
        this.nuevo = nuevo == null ? null : nuevo.toString();
        this.motivo = motivo;
        this.fecha = fecha;
    }
}
