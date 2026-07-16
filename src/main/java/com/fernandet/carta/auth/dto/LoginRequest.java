package com.fernandet.carta.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(

        @NotBlank(message = "El username es obligatorio")
        String username,

        @NotBlank(message = "La password es obligatoria")
        String password
) {
    /** Evita que la password acabe en un log. */
    @Override
    public String toString() {
        return "LoginRequest{username='" + username + "'}";
    }
}
