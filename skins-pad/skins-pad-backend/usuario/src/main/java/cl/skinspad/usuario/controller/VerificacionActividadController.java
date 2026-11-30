package cl.skinspad.usuario.controller;

import cl.skinspad.usuario.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class VerificacionActividadController {
    private final UsuarioService usuarios;

    public record Actividad(@NotNull List<@NotBlank @Size(max = 80) String> cuentas) {}

    @PutMapping("/api/internal/usuarios/verificacion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sincronizar(@Valid @RequestBody Actividad actividad) {
        usuarios.actualizarVerificacionPorActividad(actividad.cuentas());
    }
}
