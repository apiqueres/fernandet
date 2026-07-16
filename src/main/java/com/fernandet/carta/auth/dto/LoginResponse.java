package com.fernandet.carta.auth.dto;

public record LoginResponse(
        String token,
        String tipo,
        long expiraEnSegundos,
        String username,
        String nombre
) {
    public static LoginResponse of(String token, long expiraEnSegundos, String username, String nombre) {
        return new LoginResponse(token, "Bearer", expiraEnSegundos, username, nombre);
    }
}
