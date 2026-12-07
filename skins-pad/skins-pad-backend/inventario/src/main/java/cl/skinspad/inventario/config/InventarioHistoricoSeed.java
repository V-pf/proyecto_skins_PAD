package cl.skinspad.inventario.config;

import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.inventario.domain.ItemInventario;
import cl.skinspad.inventario.repository.ItemInventarioRepository;
import java.util.stream.Collectors;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@CargarDatosHistoricos
class InventarioHistoricoSeed {
    @Bean
    @Order(20)
    CommandLineRunner cargarInventariosHistoricos(
            ItemInventarioRepository items, TransactionTemplate transaccion) {
        return args ->
                transaccion.executeWithoutResult(
                        estado -> {
                            var existentes =
                                    items
                                            .findByAssetIdStartingWith(DatosHistoricos.PREFIJO_ITEM)
                                            .stream()
                                            .map(ItemInventario::getAssetId)
                                            .collect(Collectors.toSet());
                            for (var publicacion : DatosHistoricos.PUBLICACIONES) {
                                if (existentes.add(publicacion.assetId())) {
                                    items.save(
                                            item(
                                                    publicacion.assetId(),
                                                    publicacion.propietario(),
                                                    publicacion.skin(),
                                                    publicacion.custodia()));
                                }
                            }
                            for (var libre : DatosHistoricos.ITEMS_LIBRES) {
                                if (existentes.add(libre.assetId())) {
                                    items.save(
                                            item(
                                                    libre.assetId(),
                                                    libre.propietario(),
                                                    libre.skin(),
                                                    null));
                                }
                            }
                        });
    }

    private ItemInventario item(
            String asset,
            DatosHistoricos.Cuenta cuenta,
            DatosHistoricos.Skin skin,
            String custodia) {
        var item = new ItemInventario();
        item.setAssetId(asset);
        item.setUsuarioId(cuenta.id());
        item.setNombre(skin.nombre());
        item.setTipo(skin.tipo());
        item.setGrado(skin.grado());
        item.setDesgaste(skin.desgaste());
        item.setFloatValor(skin.flotante());
        item.setStattrak(skin.stattrak());
        item.setPresente(true);
        item.setIntercambiable(true);
        item.setReferenciaCustodia(custodia);
        return item;
    }
}
