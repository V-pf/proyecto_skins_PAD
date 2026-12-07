package cl.skinspad.usuario.config;

import cl.skinspad.datosprueba.CargarDatosHistoricos;
import cl.skinspad.datosprueba.DatosHistoricos;
import cl.skinspad.usuario.domain.Usuario;
import cl.skinspad.usuario.dto.MovimientoSaldoRequest;
import cl.skinspad.usuario.repository.UsuarioRepository;
import cl.skinspad.usuario.service.UsuarioService;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@CargarDatosHistoricos
class UsuarioHistoricoSeed {
    @Bean
    @Order(20)
    CommandLineRunner cargarCuentasHistoricas(
            UsuarioRepository usuarios,
            UsuarioService servicio,
            PasswordEncoder encoder,
            TransactionTemplate transaccion) {
        return args ->
                transaccion.executeWithoutResult(
                        estado -> {
                            for (var cuenta : DatosHistoricos.CUENTAS) {
                                if (usuarios.existsById(cuenta.id())) continue;
                                var usuario = new Usuario();
                                usuario.setId(cuenta.id());
                                usuario.setNombre(cuenta.nombre());
                                usuario.setUsername(cuenta.usuario());
                                usuario.setEmail(cuenta.correo());
                                usuario.setPasswordHash(
                                        encoder.encode(DatosHistoricos.CLAVE_PRUEBA));
                                usuario.setFechaNacimiento(LocalDate.of(1999, 1, 15));
                                usuario.setLinkSteam(
                                        "https://steamcommunity.com/id/" + cuenta.usuario());
                                usuarios.saveAndFlush(usuario);
                                mover(
                                        servicio,
                                        cuenta,
                                        "ABONO-HIST-INICIAL",
                                        2_000_000,
                                        225,
                                        "ABONO");
                            }
                            mover(
                                    servicio,
                                    DatosHistoricos.DIEGO,
                                    "RETIRO-HIST-1",
                                    25000,
                                    87,
                                    "RETIRO");
                            mover(
                                    servicio,
                                    DatosHistoricos.DIEGO,
                                    "RETIRO-HIST-2",
                                    45000,
                                    24,
                                    "RETIRO");
                            mover(
                                    servicio,
                                    DatosHistoricos.VALENTINA,
                                    "RETIRO-HIST-3",
                                    18000,
                                    51,
                                    "RETIRO");
                            mover(
                                    servicio,
                                    DatosHistoricos.CAMILA,
                                    "RETIRO-HIST-4",
                                    10000,
                                    8,
                                    "RETIRO");
                        });
    }

    private void mover(
            UsuarioService servicio,
            DatosHistoricos.Cuenta cuenta,
            String referencia,
            int monto,
            int dias,
            String tipo) {
        var fecha = LocalDate.now(DatosHistoricos.ZONA).minusDays(dias).atTime(12, 0);
        servicio.mover(
                cuenta.id(),
                new MovimientoSaldoRequest(BigDecimal.valueOf(monto), referencia, fecha),
                tipo);
    }
}
