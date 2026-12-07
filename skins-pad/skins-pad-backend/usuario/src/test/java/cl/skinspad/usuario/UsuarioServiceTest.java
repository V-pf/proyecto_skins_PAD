package cl.skinspad.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.skinspad.usuario.domain.Sesion;
import cl.skinspad.usuario.domain.Usuario;
import cl.skinspad.usuario.dto.PerfilRequest;
import cl.skinspad.usuario.dto.RegistroRequest;
import cl.skinspad.usuario.repository.SesionRepository;
import cl.skinspad.usuario.repository.UsuarioRepository;
import cl.skinspad.usuario.service.CorreoService;
import cl.skinspad.usuario.service.UsuarioService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock private UsuarioRepository usuarios;

    @Mock private SesionRepository sesiones;

    @Mock private PasswordEncoder encoder;

    @Mock private CorreoService correo;

    @Mock private cl.skinspad.usuario.repository.MovimientoRepository movimientos;

    @InjectMocks private UsuarioService service;

    @Test
    void registroGuardaElAliasComoEnlaceDePerfil() {
        when(encoder.encode("ClaveDemo123")).thenReturn("hash");
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        var registro =
                new RegistroRequest(
                        "Camila Torres",
                        "camila",
                        "camila@ejemplo.test",
                        "ClaveDemo123",
                        LocalDate.of(1995, 1, 1),
                        "camila-torres");

        assertEquals(
                "https://steamcommunity.com/id/camila-torres",
                service.registrar(registro).getLinkSteam());
    }

    @Test
    void registroRechazaElPerfilSteamAusente() {
        var registro =
                new RegistroRequest(
                        "Camila Torres",
                        "camila",
                        "camila@ejemplo.test",
                        "ClaveDemo123",
                        LocalDate.of(1995, 1, 1),
                        " ");

        assertThrows(IllegalArgumentException.class, () -> service.registrar(registro));
    }

    @Test
    void perfilNormalizaSteamIdYPermiteConservarOQuitarElEnlace() {
        var usuario = new Usuario();
        usuario.setEmail("camila@ejemplo.test");
        when(usuarios.bloquear("u1")).thenReturn(Optional.of(usuario));
        when(usuarios.save(usuario)).thenReturn(usuario);

        var perfil =
                new PerfilRequest(
                        "Camila",
                        usuario.getEmail(),
                        "https://steamcommunity.com/profiles/76561198000000001/");
        assertEquals(
                "https://steamcommunity.com/profiles/76561198000000001",
                service.perfil("u1", perfil).getLinkSteam());
        assertEquals(
                perfil.linkSteam().substring(0, perfil.linkSteam().length() - 1),
                service.perfil("u1", new PerfilRequest("Camila", usuario.getEmail(), null))
                        .getLinkSteam());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.perfil(
                                "u1",
                                new PerfilRequest(
                                        "Camila",
                                        usuario.getEmail(),
                                        "https://ejemplo.test/id/camila")));
        assertNull(
                service.perfil("u1", new PerfilRequest("Camila", usuario.getEmail(), ""))
                        .getLinkSteam());
    }

    @Test
    void validaTokenDeSesionVigente() {
        Sesion sesion = new Sesion("token", "u1", LocalDateTime.now().minusMinutes(1), null);
        Usuario usuario = new Usuario();
        usuario.setId("u1");
        when(sesiones.findByTokenAndCierreIsNull("token")).thenReturn(Optional.of(sesion));
        when(usuarios.findById("u1")).thenReturn(Optional.of(usuario));

        Usuario resultado = service.usuarioDeSesion("token");

        assertEquals("u1", resultado.getId());
    }

    @Test
    void rechazaTokenConInicioEnElFuturo() {
        Sesion sesion = new Sesion("token", "u1", LocalDateTime.now().plusMinutes(3), null);
        when(sesiones.findByTokenAndCierreIsNull("token")).thenReturn(Optional.of(sesion));

        assertThrows(IllegalArgumentException.class, () -> service.usuarioDeSesion("token"));
    }

    @Test
    void cerrarSesionRegistraLaFechaDeCierreEnElServicio() {
        Sesion sesion = new Sesion("token", "u1", LocalDateTime.now().minusMinutes(1), null);
        when(sesiones.findByTokenAndCierreIsNull("token")).thenReturn(Optional.of(sesion));
        when(sesiones.save(sesion)).thenReturn(sesion);

        service.cerrarSesion("token");

        verify(sesiones).save(sesion);
        org.junit.jupiter.api.Assertions.assertNotNull(sesion.getCierre());
    }

    @Test
    void retiroDuplicadoDescuentaUnaVez() {
        var monto = new java.math.BigDecimal("500");
        Usuario u = new Usuario();
        u.setId("u1");
        u.setSaldo(monto);
        when(usuarios.bloquear("u1")).thenReturn(Optional.of(u));
        var movimiento =
                new cl.skinspad.usuario.domain.Movimiento("u1", "RETIRO-x", monto, "RETIRO");
        when(movimientos.findByCuentaAndReferencia("u1", "RETIRO-x"))
                .thenReturn(Optional.empty(), Optional.of(movimiento));
        var solicitud = new cl.skinspad.usuario.dto.MovimientoSaldoRequest(monto, "RETIRO-x");
        service.mover("u1", solicitud, "RETIRO");
        service.mover("u1", solicitud, "RETIRO");
        assertEquals(java.math.BigDecimal.ZERO, u.getSaldo());
        verify(movimientos).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void conservaLaVerificacionAlSuspenderLaCuenta() {
        Usuario u = new Usuario();
        u.setId("u1");
        u.setVerificado(true);
        u.setSuspendido(false);
        when(usuarios.bloquear("u1")).thenReturn(Optional.of(u));
        when(usuarios.save(u)).thenReturn(u);
        var resultado =
                service.actualizarEstado(
                        "u1",
                        new cl.skinspad.usuario.dto.EstadoUsuarioRequest(
                                true, null, "Revisión administrativa"));
        assertEquals(true, resultado.isVerificado());
        assertEquals(true, resultado.isSuspendido());
        verify(usuarios).save(u);
    }

    @Test
    void verificacionManualPersisteCuandoSeActualizaActividad() {
        Usuario manual = new Usuario();
        manual.setId("u1");
        Usuario automatica = new Usuario();
        automatica.setId("u2");
        automatica.setVerificado(true);
        when(usuarios.bloquear("u1")).thenReturn(Optional.of(manual));
        when(usuarios.save(manual)).thenReturn(manual);
        when(usuarios.bloquearParaVerificacion(java.util.Set.of()))
                .thenReturn(java.util.List.of(manual, automatica));

        var solicitud = new cl.skinspad.usuario.dto.EstadoUsuarioRequest(null, null, null, true);
        assertEquals(true, service.actualizarEstado("u1", solicitud).isVerificado());
        service.actualizarVerificacionPorActividad(java.util.List.of());
        assertEquals(true, manual.isVerificado());
        assertEquals(false, automatica.isVerificado());
    }
}
