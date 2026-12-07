package cl.skinspad.catalogo.dto;

public record EstadoPublicacionInventario(
        Long itemId, Long productoId, String estado, boolean libre) {}
