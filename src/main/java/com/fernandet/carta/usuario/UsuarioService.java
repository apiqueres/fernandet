package com.fernandet.carta.usuario;

import com.fernandet.carta.common.RecursoNoEncontradoException;
import com.fernandet.carta.common.SolicitudInvalidaException;
import java.util.Optional;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

    /**
     * Hash BCrypt de una password aleatoria, usado solo para gastar el mismo tiempo de CPU
     * cuando el usuario no existe. Sin esto, un atacante distinguiria "usuario inexistente"
     * de "password incorrecta" midiendo la latencia de la respuesta.
     */
    private static final String HASH_SENUELO =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Valida username + password contra el hash BCrypt almacenado.
     *
     * @throws BadCredentialsException si el usuario no existe, esta inactivo o la password no coincide.
     *         El motivo concreto nunca se propaga al cliente.
     */
    @Transactional(readOnly = true)
    public Usuario autenticar(String username, String password) {
        Optional<Usuario> encontrado = repository.findByUsername(username);

        if (encontrado.isEmpty()) {
            passwordEncoder.matches(password, HASH_SENUELO);
            throw new BadCredentialsException("Credenciales incorrectas");
        }

        Usuario usuario = encontrado.get();
        // El hash se evalua siempre, antes de mirar el flag: con || el usuario inactivo
        // saldria sin pasar por BCrypt y su latencia lo delataria.
        boolean passwordCorrecta = passwordEncoder.matches(password, usuario.getPassword());
        if (!usuario.isActivo() || !passwordCorrecta) {
            throw new BadCredentialsException("Credenciales incorrectas");
        }
        return usuario;
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorUsername(String username) {
        return repository.findByUsername(username)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el usuario " + username));
    }

    /** Crea un usuario con la password cifrada. No expuesto publicamente. */
    @Transactional
    public Usuario crear(String username, String passwordEnClaro, String nombre) {
        if (repository.existsByUsername(username)) {
            throw new SolicitudInvalidaException("Ya existe un usuario con username " + username);
        }
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setPassword(passwordEncoder.encode(passwordEnClaro));
        usuario.setNombre(nombre);
        usuario.setActivo(true);
        return repository.save(usuario);
    }

    /** Cambia la password exigiendo la actual. */
    @Transactional
    public void cambiarPassword(String username, String passwordActual, String passwordNueva) {
        Usuario usuario = autenticar(username, passwordActual);

        if (passwordEncoder.matches(passwordNueva, usuario.getPassword())) {
            throw new SolicitudInvalidaException("La nueva password debe ser distinta de la actual");
        }

        usuario.setPassword(passwordEncoder.encode(passwordNueva));
        repository.save(usuario);
    }
}
