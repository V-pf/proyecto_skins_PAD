package cl.skinspad.usuario.dto;

import cl.skinspad.usuario.domain.Rol;

public record EstadoUsuarioRequest(Boolean suspendido, Rol rol, String motivo, Boolean verificado) {
    public EstadoUsuarioRequest(Boolean suspendido, Rol rol, String motivo) {
        this(suspendido, rol, motivo, null);
    }
}
