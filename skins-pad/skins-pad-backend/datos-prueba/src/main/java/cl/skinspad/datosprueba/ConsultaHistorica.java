package cl.skinspad.datosprueba;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

public final class ConsultaHistorica {
    private ConsultaHistorica() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Publicacion(
            Long id,
            String nombre,
            String descripcion,
            BigDecimal precio,
            String estado,
            LocalDateTime fechaCreacion) {}

    public record Operacion(
            String referencia,
            Long operacionId,
            Long productoId,
            String estado,
            Instant creada,
            Instant completada) {}

    public static Map<String, Publicacion> publicaciones(String url) {
        var publicaciones =
                cliente(url)
                        .get()
                        .uri("/api/productos")
                        .retrieve()
                        .body(new ParameterizedTypeReference<List<Publicacion>>() {});
        var resultado = new HashMap<String, Publicacion>();
        if (publicaciones == null) return resultado;
        for (var publicacion : publicaciones) {
            String descripcion = publicacion.descripcion();
            if (descripcion != null
                    && descripcion.startsWith(DatosHistoricos.PREFIJO_PUBLICACION)
                    && descripcion.endsWith(".")) {
                String codigo =
                        descripcion.substring(
                                DatosHistoricos.PREFIJO_PUBLICACION.length(),
                                descripcion.length() - 1);
                resultado.put(codigo, publicacion);
            }
        }
        return resultado;
    }

    public static Map<String, Operacion> operaciones(String url, String clave) {
        var operaciones =
                cliente(url)
                        .get()
                        .uri("/api/internal/custodia/historicas")
                        .header("X-Skins-Internal", clave)
                        .retrieve()
                        .body(new ParameterizedTypeReference<List<Operacion>>() {});
        var resultado = new HashMap<String, Operacion>();
        if (operaciones != null) {
            for (var operacion : operaciones) resultado.put(operacion.referencia(), operacion);
        }
        return resultado;
    }

    public static RestClient cliente(String url) {
        var peticiones = new SimpleClientHttpRequestFactory();
        peticiones.setConnectTimeout(Duration.ofSeconds(2));
        peticiones.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(peticiones).build();
    }

    // Calificación solo necesita leer la credencial para esta consulta de precarga.
    public static String claveInterna(Environment entorno) {
        String configurada = entorno.getProperty("INTERNAL_API_KEY", "").trim();
        if (!configurada.isEmpty()) return configurada;
        for (Path carpeta = Path.of(System.getProperty("user.dir")).toAbsolutePath();
                carpeta != null;
                carpeta = carpeta.getParent()) {
            for (Path backend : List.of(carpeta, carpeta.resolve("skins-pad-backend"))) {
                if (!Files.isRegularFile(backend.resolve("pago/pom.xml"))) continue;
                try {
                    String clave = Files.readString(backend.resolve(".internal-api-key")).trim();
                    if (clave.length() >= 32) return clave;
                } catch (IOException error) {
                    throw new IllegalStateException(
                            "Pago aún no tiene disponible la credencial local.", error);
                }
            }
        }
        throw new IllegalStateException("No se encontró la credencial interna de pago.");
    }
}
