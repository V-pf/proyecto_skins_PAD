package cl.skinspad.inventario.repository;

import cl.skinspad.inventario.domain.ItemInventario;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ItemInventarioRepository extends JpaRepository<ItemInventario, Long> {
    List<ItemInventario> findByUsuarioIdOrderById(String usuarioId);

    List<ItemInventario> findByAssetIdStartingWith(String prefijo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from ItemInventario i where i.id = :id")
    Optional<ItemInventario> bloquear(@Param("id") Long id);

    Optional<ItemInventario> findByUsuarioIdAndAssetId(String usuarioId, String assetId);

    Optional<ItemInventario> findFirstByUsuarioIdAndAssetIdStartingWithOrderById(
            String usuarioId, String prefijo);
}
