package com.fernandet.carta.postre.dto;

import com.fernandet.carta.postre.Postre;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PostreResponse(
        Long id,
        String nombre,
        String descripcion,
        BigDecimal precio,
        String alergenos,
        String imagenUrl,
        boolean activo,
        Integer orden,
        LocalDateTime fechaCreacion,
        LocalDateTime fechaActualizacion
) {
    public static PostreResponse from(Postre p) {
        return new PostreResponse(
                p.getId(),
                p.getNombre(),
                p.getDescripcion(),
                p.getPrecio(),
                p.getAlergenos(),
                p.getImagenUrl(),
                p.isActivo(),
                p.getOrden(),
                p.getFechaCreacion(),
                p.getFechaActualizacion()
        );
    }
}
