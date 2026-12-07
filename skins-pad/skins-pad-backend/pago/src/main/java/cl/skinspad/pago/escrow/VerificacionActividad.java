package cl.skinspad.pago.escrow;

import cl.skinspad.pago.client.UsuarioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificacionActividad {
    private static final int OPERACIONES_REQUERIDAS = 10;

    private final OperacionRepository operaciones;
    private final UsuarioClient usuarios;

    // Serializa el recálculo y el envío para conservar el orden entre compras simultáneas.
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void sincronizar() {
        try {
            usuarios.actualizarVerificacionPorActividad(
                    operaciones.cuentasConActividadCompletada(OPERACIONES_REQUERIDAS));
        } catch (RuntimeException error) {
            log.warn(
                    "Verificación de cuentas pendiente de sincronización. Se reintentará en el próximo ciclo.",
                    error);
        }
    }
}
