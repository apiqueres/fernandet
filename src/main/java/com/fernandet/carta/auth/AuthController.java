package com.fernandet.carta.auth;

import com.fernandet.carta.auth.dto.CambiarPasswordRequest;
import com.fernandet.carta.auth.dto.LoginRequest;
import com.fernandet.carta.auth.dto.LoginResponse;
import com.fernandet.carta.usuario.Usuario;
import com.fernandet.carta.usuario.UsuarioService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final JwtService jwtService;

    public AuthController(UsuarioService usuarioService, JwtService jwtService) {
        this.usuarioService = usuarioService;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        Usuario usuario = usuarioService.autenticar(req.username(), req.password());
        String token = jwtService.generarToken(usuario.getUsername());

        return ResponseEntity.ok(LoginResponse.of(
                token,
                jwtService.getExpiracionSegundos(),
                usuario.getUsername(),
                usuario.getNombre()));
    }

    @PutMapping("/cambiar-password")
    public ResponseEntity<Void> cambiarPassword(
            @Valid @RequestBody CambiarPasswordRequest req,
            Principal principal) {

        usuarioService.cambiarPassword(principal.getName(), req.passwordActual(), req.passwordNueva());
        return ResponseEntity.noContent().build();
    }
}
