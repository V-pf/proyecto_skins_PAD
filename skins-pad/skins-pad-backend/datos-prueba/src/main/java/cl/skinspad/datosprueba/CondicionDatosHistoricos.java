package cl.skinspad.datosprueba;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

public class CondicionDatosHistoricos implements Condition {
    @Override
    public boolean matches(ConditionContext contexto, AnnotatedTypeMetadata metadatos) {
        var entorno = contexto.getEnvironment();
        Boolean habilitado = entorno.getProperty("skinspad.datos-historicos", Boolean.class);
        if (habilitado != null) return habilitado;
        // Las cuentas de prueba se cargan por omisión en el entorno local.
        String direccion = entorno.getProperty("server.address", "");
        return java.util.Set.of("127.0.0.1", "localhost", "::1").contains(direccion)
                && !entorno.getProperty("spring.datasource.url", "").startsWith("jdbc:h2:mem:");
    }
}
