package cl.skinspad.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.*;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.*;
import org.springframework.http.*;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.*;

@Component
public class AccesoFilter implements GlobalFilter, Ordered {
  private final WebClient cliente = WebClient.create();
  private final ObjectMapper mapper;
  @org.springframework.beans.factory.annotation.Autowired
  private cl.skinspad.seguridad.VerificadorJwt jwt;

  @Value("${USUARIO_URL:http://localhost:8087}")
  String usuarios;

  @Value("${CATALOGO_URL:http://localhost:8081}")
  String productos;

  @Value("${CARRITO_URL:http://localhost:8083}")
  String carritos;

  @Value("${PAGO_URL:http://localhost:8084}")
  String pagos;

  @Value("${TICKET_URL:http://localhost:8085}") String tickets;
  @Value("${REPORTE_URL:http://localhost:8086}") String reportes;

  public AccesoFilter(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  public int getOrder() {
    return -10;
  }

  private Mono<Map> recurso(String url) {
    return cliente.get().uri(url).retrieve().bodyToMono(Map.class);
  }

  private Mono<Void> error(ServerWebExchange x, HttpStatus s) {
    x.getResponse().setStatusCode(s);
    return x.getResponse().setComplete();
  }

  public Mono<Void> filter(ServerWebExchange x, GatewayFilterChain chain) {
    var request = x.getRequest();
    String p = request.getPath().value(), m = request.getMethod().name();
    // Permite consultar el catálogo y los perfiles públicos, registrarse e iniciar sesión.
    if (m.equals("OPTIONS")
        || (m.equals("GET")
            && (p.matches("/api/calificaciones/vendedor/[^/]+")
                || p.startsWith("/api/productos")
                || p.startsWith("/api/categorias")
                || p.equals("/api/auth/jwks") || p.equals("/api/usuarios/publicos")))
        || (m.equals("POST") && (p.equals("/api/auth/login") || p.equals("/api/auth/renovar") || p.equals("/api/auth/registro"))))
      return chain.filter(x);
    if (p.contains("/saldo/")
        || p.equals("/api/productos/reservas")
        || (p.equals("/api/pagos") && m.equals("POST"))) return error(x, HttpStatus.FORBIDDEN);
    // Para las demás rutas se consulta la sesión antes de reenviar la solicitud.
    String auth = request.getHeaders().getFirst("Authorization");
    if (auth == null || !auth.startsWith("Bearer ")) return error(x, HttpStatus.UNAUTHORIZED);
    String token = auth.substring(7);
    return Mono.fromRunnable(() -> jwt.verificar(token))
        .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
        .then(cliente.get()
        .uri(usuarios + "/api/auth/validar").header("Authorization", auth)
        .retrieve()
        .bodyToMono(Map.class))
        .flatMap(
            u -> {
              if (Boolean.TRUE.equals(u.get("suspendido"))) return error(x, HttpStatus.FORBIDDEN);
              return DataBufferUtils.join(request.getBody(), (p.startsWith("/api/tickets")||p.startsWith("/api/reportes"))?2200000:65536)
                  .map(
                      buf -> {
                        byte[] b = new byte[buf.readableByteCount()];
                        buf.read(b);
                        DataBufferUtils.release(buf);
                        return b;
                      })
                  .defaultIfEmpty(new byte[0])
                  .flatMap(
                      bytes -> {
                        Map body;
                        try {
                          body = bytes.length == 0 ? Map.of() : mapper.readValue(bytes, Map.class);
                        } catch (Exception e) {
                          return error(x, HttpStatus.BAD_REQUEST);
                        }
                        return permitido(x, p, m, u, body, token)
                            .flatMap(
                                ok -> {
                                  if (!ok) return error(x, HttpStatus.FORBIDDEN);
                                  var base =
                                      request
                                          .mutate()
                                          .headers(
                                              h ->
                                                  h.set(
                                                      "X-Skins-Usuario",
                                                      String.valueOf(u.get("id"))))
                                          .build();
                                  // Se repone el cuerpo que se leyó al revisar los permisos para que también llegue al servicio.
                                  var copia =
                                      new ServerHttpRequestDecorator(base) {
                                        @Override
                                        public Flux<DataBuffer> getBody() {
                                          return bytes.length == 0
                                              ? Flux.empty()
                                              : Flux.defer(
                                                  () ->
                                                      Flux.just(
                                                          x.getResponse()
                                                              .bufferFactory()
                                                              .wrap(bytes)));
                                        }
                                      };
                                  return chain.filter(x.mutate().request(copia).build());
                                });
                      });
            })
        .onErrorResume(
            WebClientResponseException.class,
            e ->
                error(
                    x,
                    e.getStatusCode().value() == 403 ? HttpStatus.FORBIDDEN : e.getStatusCode().is4xxClientError()
                        ? HttpStatus.UNAUTHORIZED
                        : HttpStatus.SERVICE_UNAVAILABLE))
        .onErrorResume(org.springframework.web.server.ResponseStatusException.class, e -> error(x, HttpStatus.valueOf(e.getStatusCode().value())))
        .onErrorResume(org.springframework.core.io.buffer.DataBufferLimitException.class,e->error(x,HttpStatus.PAYLOAD_TOO_LARGE))
        .onErrorResume(e -> error(x, HttpStatus.SERVICE_UNAVAILABLE));
  }

  // Las reglas usan el rol y la cuenta autenticada para decidir qué puede consultar o cambiar.
  private Mono<Boolean> permitido(
      ServerWebExchange x, String p, String m, Map u, Map body, String token) {
    boolean admin = "admin".equals(u.get("rol")), leer = m.equals("GET");
    String id = String.valueOf(u.get("id"));
    if(p.startsWith("/api/admin/soporte")||p.startsWith("/api/admin/tickets")||p.startsWith("/api/admin/reportes"))return Mono.just(admin);
    if(p.equals("/api/soporte/notificaciones")||p.equals("/api/soporte/acceso"))return Mono.just(leer);
    if(p.equals("/api/tickets")||p.equals("/api/reportes"))return Mono.just(!admin&&m.equals("POST"));
    if(p.equals("/api/tickets/mis-tickets")||p.equals("/api/reportes/mis-reportes"))return Mono.just(!admin&&leer);
    if(p.matches("/api/(tickets|reportes)/[0-9]+(/.*)?")||p.matches("/api/(tickets|reportes)/adjuntos/[0-9]+")){
      String tipo=p.contains("/adjuntos/")?"ADJUNTO":p.startsWith("/api/tickets")?"TICKET":p.startsWith("/api/reportes")?"REPORTE":"ADJUNTO";
      String objetivo=tipo.equals("ADJUNTO")?p.split("/")[4]:p.split("/")[3];
      return cliente.get().uri((p.startsWith("/api/tickets")?tickets:reportes)+"/api/soporte/acceso?tipo="+tipo+"&id="+objetivo).header("Authorization","Bearer "+token).retrieve().bodyToMono(Map.class).map(v->Boolean.TRUE.equals(v.get("permitido"))).onErrorReturn(false);
    }
    if(p.matches("/api/pagos/[0-9]+/(confirmar|rechazar|reembolsar)"))return Mono.just(false);
    if(p.matches("/api/pagos/[0-9]+/comprobante(/.*)?"))return Mono.just(false);
    if (p.startsWith("/api/operaciones")) {
      if(p.equals("/api/operaciones"))return Mono.just(leer);
      if (p.matches("/api/operaciones/usuario/[^/]+")) return Mono.just(admin && leer);
      if (p.matches("/api/operaciones/[0-9]+/recibir-custodia") && m.equals("POST")) {
        return Mono.just(admin);
      }
      if(p.matches("/api/operaciones/[0-9]+(/.*)?"))return cliente.get().uri(pagos+"/api/operaciones/"+p.split("/")[3]).header("Authorization","Bearer "+token).retrieve().bodyToMono(Map.class).map(v->{
        Map o=(Map)v.get("operacion");String action=p.substring(p.lastIndexOf('/')+1);
        if(leer)return admin || id.equals(o.get("compradorId")) || id.equals(o.get("vendedorId"));
        if(!m.equals("POST"))return false;
        if(action.equals("congelar"))return admin && "EN_DISPUTA".equals(o.get("estado"));
        if(java.util.Set.of("resolver-comprador","resolver-vendedor").contains(action))return admin;
        if(action.equals("cancelar"))return !admin && id.equals(o.get("compradorId"));
        if(admin)return false;
        return java.util.Set.of("aceptar","rechazar","entregar").contains(action)?id.equals(o.get("vendedorId")):java.util.Set.of("recibir","disputar").contains(action)&&id.equals(o.get("compradorId"));
      });
      return Mono.just(false);
    }
    if (p.equals("/api/admin/stats")) return Mono.just(admin && leer);
    if (p.equals("/api/auth/validar"))
        return Mono.just(leer);
    if (p.equals("/api/pagos/mis-ventas")) return Mono.just(leer && !admin);
    if (p.equals("/api/calificaciones") || p.equals("/api/inventario/publicaciones")) {
      return Mono.just(m.equals("POST") && "cliente".equals(u.get("rol")));
    }
    if (p.equals("/api/inventario") || p.matches("/api/inventario/[0-9]+/precios")) {
      return Mono.just(leer && "cliente".equals(u.get("rol")));
    }
    if (p.equals("/api/auth/logout")) return Mono.just(true);
    if (p.equals("/api/pagos/checkout")) return Mono.just(!admin);
    if (p.equals("/api/pagos/recargas")) return Mono.just(m.equals("POST") && "cliente".equals(u.get("rol")));
    if (p.equals("/api/pagos/metodos")) return Mono.just(leer && !admin);
    if (admin && (p.startsWith("/api/carritos") || p.endsWith("/retiros") || p.endsWith("/perfil") || (p.equals("/api/productos") && m.equals("POST")))) return Mono.just(false);
    if (admin) return Mono.just(true);
    if (p.equals("/api/usuarios/" + id + "/retiros") || p.equals("/api/usuarios/" + id + "/perfil"))
      return Mono.just(true);
    if (p.equals("/api/usuarios/" + id)) return Mono.just(leer);
    if (p.equals("/api/carritos/usuario/" + id) || p.equals("/api/pagos/usuario/" + id))
      return Mono.just(true);
    if (p.matches("/api/carritos/[0-9]+(/.*)?"))
      return cliente.get().uri(carritos + "/api/carritos/" + p.split("/")[3]).header("Authorization", "Bearer " + token).retrieve().bodyToMono(Map.class)
          .map(c -> id.equals(c.get("usuarioId")));
    if (p.matches("/api/pagos/[0-9]+(/.*)?"))
      return cliente.get().uri(pagos + "/api/pagos/" + p.split("/")[3]).header("Authorization","Bearer "+token).retrieve().bodyToMono(Map.class)
          .map(c -> id.equals(c.get("usuarioId")) && leer);
    if (p.matches("/api/productos/[0-9]+/imagenes(/[0-9]+)?"))
      return recurso(productos + "/api/productos/" + p.split("/")[3])
          .map(
              c ->
                  id.equals(c.get("vendedorId"))
                      && ("ACTIVO".equals(c.get("estado"))
                          || "PENDIENTE_APROBACION".equals(c.get("estado"))));
    if (p.matches("/api/productos/[0-9]+") && m.equals("DELETE"))
      return recurso(productos + p).map(c -> id.equals(c.get("vendedorId"))
          && ("ACTIVO".equals(c.get("estado")) || "PENDIENTE_APROBACION".equals(c.get("estado"))));
    boolean autor =
        id.equals(body.get("vendedorId")) && u.get("username").equals(body.get("vendedor"));
    if (p.equals("/api/productos"))
      return Mono.just(
          autor
              && m.equals("POST")
              && "PENDIENTE_APROBACION".equals(body.get("estado")));
    if (p.matches("/api/productos/[0-9]+") && m.equals("PUT"))
      return recurso(productos + p)
          .map(
              c ->
                  autor
                      && id.equals(c.get("vendedorId"))
                      && ("ACTIVO".equals(c.get("estado"))
                          || "PENDIENTE_APROBACION".equals(c.get("estado")))
                      && ("ELIMINADO".equals(body.get("estado"))
                          || c.get("estado").equals(body.get("estado"))));
    return Mono.just(false);
  }
}
