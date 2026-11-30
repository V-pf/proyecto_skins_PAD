package cl.skinspad.pago.service;

import cl.skinspad.pago.client.UsuarioClient;
import cl.skinspad.pago.domain.MetodoPago;
import cl.skinspad.pago.dto.RecargaTarjetaRequest;
import cl.skinspad.pago.escrow.CustodiaCheckout;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RecargaBilleteraService {
    private final CustodiaCheckout checkout;
    private final UsuarioClient usuarios;

    public void cargar(String usuarioId, RecargaTarjetaRequest solicitud) {
        if (!checkout.metodosDisponibles().contains(MetodoPago.TARJETA)) {
            throw new IllegalArgumentException("La recarga con tarjeta no está disponible.");
        }
        String referencia = "RECARGA-TARJETA-" + solicitud.solicitudId();
        try {
            usuarios.abonar(usuarioId, solicitud.monto(), referencia);
        } catch (FeignException.Conflict e) {
            throw new IllegalStateException("La referencia ya se utilizó para otra recarga.", e);
        }
    }
}
