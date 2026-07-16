package com.fernandet.carta.postre.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Cuerpo de creacion/actualizacion de un postre.
 * imagenUrl no se acepta aqui: se establece solo via POST /api/admin/postres/{id}/imagen.
 */
public record PostreRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre no puede superar 255 caracteres")
        String nombre,

        @Size(max = 5000, message = "La descripcion no puede superar 5000 caracteres")
        String descripcion,

        @NotNull(message = "El precio es obligatorio")
        @DecimalMin(value = "0.0", message = "El precio no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "El precio admite maximo 2 decimales")
        BigDecimal precio,

        @Size(max = 255, message = "Los alergenos no pueden superar 255 caracteres")
        String alergenos,

        Boolean activo,

        Integer orden
) {}
