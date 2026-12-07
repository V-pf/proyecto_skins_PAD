package cl.skinspad.datosprueba;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;

public abstract class PrecargaConDependencias {
    private final Logger log = LoggerFactory.getLogger(getClass());
    private boolean lista;
    private boolean avisado;

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(initialDelay = 15000, fixedDelay = 15000)
    public synchronized void cargar() {
        if (lista) return;
        try {
            lista = cargarDatos();
        } catch (RuntimeException e) {
            if (!avisado)
                log.warn(
                        "Precarga histórica pendiente. Se reintentará al estar disponibles sus dependencias.",
                        e);
            avisado = true;
        }
    }

    protected abstract boolean cargarDatos();
}
