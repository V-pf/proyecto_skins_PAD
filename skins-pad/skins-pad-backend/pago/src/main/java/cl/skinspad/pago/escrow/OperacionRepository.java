package cl.skinspad.pago.escrow;

import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface OperacionRepository extends JpaRepository<Operacion, Long> {
    @Query("select o.pagoId from Operacion o where o.id=:id")
    Long pagoId(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Operacion o where o.id=:id")
    Optional<Operacion> bloquear(@Param("id") Long id);

    List<Operacion> findByPagoIdOrderById(Long pagoId);

    @Query(
            """
     select o from Operacion o
     where o.estado = :estado and o.completada >= :desde
       and not exists (select p.id from Pago p where p.id = o.pagoId and p.simulado = true)
     """)
    List<Operacion> findByEstadoAndCompletadaGreaterThanEqual(
            @Param("estado") EstadoOperacion estado, @Param("desde") java.time.Instant desde);

    @Query(
            """
     select o from Operacion o
     where o.vendedorId = :id and o.historica = false
       and o.estado = cl.skinspad.pago.escrow.EstadoOperacion.COMPLETADA
       and not exists (select p.id from Pago p where p.id = o.pagoId and p.simulado = true)
     order by o.id desc
     """)
    List<Operacion> findVentasLiquidadasDeVendedor(@Param("id") String id);

    List<Operacion> findByCompradorIdOrderByIdDesc(String id);

    List<Operacion> findByVendedorIdOrderByIdDesc(String id);

    @Query(
            value =
                    """
     select new cl.skinspad.pago.escrow.ResumenOperacionUsuario(
         o.id, o.pagoId, o.nombre, o.compradorId, o.vendedorId, o.precio, o.estado, o.creada, p.simulado)
     from Operacion o left join o.pago p
     where (:compras = true and o.compradorId = :usuarioId) or (:ventas = true and o.vendedorId = :usuarioId)
     order by o.creada desc, o.id desc
     """,
            countQuery =
                    """
     select count(o) from Operacion o
     where (:compras = true and o.compradorId = :usuarioId) or (:ventas = true and o.vendedorId = :usuarioId)
     """)
    Page<ResumenOperacionUsuario> historialUsuario(
            @Param("usuarioId") String usuarioId,
            @Param("compras") boolean compras,
            @Param("ventas") boolean ventas,
            Pageable pagina);

    @Query(
            value =
                    """
     SELECT actividad.cuenta
     FROM (
         SELECT DISTINCT o.pago_id, o.comprador_id AS cuenta
         FROM operaciones o JOIN pagos p ON p.id = o.pago_id
         WHERE o.estado = 'COMPLETADA' AND o.completada IS NOT NULL
           AND o.comprador_id <> o.vendedor_id AND (p.simulado IS NULL OR p.simulado = FALSE)
         UNION ALL
         SELECT DISTINCT o.pago_id, o.vendedor_id AS cuenta
         FROM operaciones o JOIN pagos p ON p.id = o.pago_id
         WHERE o.estado = 'COMPLETADA' AND o.completada IS NOT NULL
           AND o.comprador_id <> o.vendedor_id AND (p.simulado IS NULL OR p.simulado = FALSE)
     ) actividad
     GROUP BY actividad.cuenta
     HAVING COUNT(*) >= :minimo
     ORDER BY actividad.cuenta
     """,
            nativeQuery = true)
    List<String> cuentasConActividadCompletada(@Param("minimo") int minimo);

    @Query(
            "select o.id from Operacion o where o.accionPendiente is not null or (o.vence<=:now and o.estado in (cl.skinspad.pago.escrow.EstadoOperacion.PAGO_PENDIENTE,cl.skinspad.pago.escrow.EstadoOperacion.PAGO_RETENIDO,cl.skinspad.pago.escrow.EstadoOperacion.ACEPTADA_POR_VENDEDOR,cl.skinspad.pago.escrow.EstadoOperacion.ENTREGADA)) order by o.id")
    List<Long> pendientes(
            @Param("now") java.time.Instant now, org.springframework.data.domain.Pageable page);
}
