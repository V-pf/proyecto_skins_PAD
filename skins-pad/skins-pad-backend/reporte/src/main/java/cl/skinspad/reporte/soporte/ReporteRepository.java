package cl.skinspad.reporte.soporte;

import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.repository.query.Param;

public interface ReporteRepository extends JpaRepository<Reporte, Long> {
    List<Reporte> findByReportanteIdOrderByFechaCreacionDesc(String id);

    List<Reporte> findByTipoObjetivoAndObjetivoId(EstadosSoporte.Objetivo tipo, String id);

    List<Reporte> findByAccionPendienteTrue();

    boolean existsByClaveAbierta(String clave);

    boolean existsByReportanteIdAndDescripcion(String reportanteId, String descripcion);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from Reporte x where x.id=:id")
    Optional<Reporte> bloquear(@org.springframework.data.repository.query.Param("id") Long id);

    interface ConteoPublicacion {
        String getObjetivoId();

        long getTotal();

        long getPendientes();
    }

    @Query(
            """
            select r.objetivoId as objetivoId, count(r) as total,
                   sum(case when r.estado in (:pendientes) then 1 else 0 end) as pendientes
            from Reporte r
            where r.tipoObjetivo = :tipo
            group by r.objetivoId
            """)
    List<ConteoPublicacion> contarPorPublicacion(
            @Param("tipo") EstadosSoporte.Objetivo tipo,
            @Param("pendientes") Collection<EstadosSoporte.Estado> pendientes);

    Slice<Reporte> findByTipoObjetivoAndObjetivoIdOrderByFechaCreacionDescIdDesc(
            EstadosSoporte.Objetivo tipo, String objetivoId, Pageable pagina);
}
