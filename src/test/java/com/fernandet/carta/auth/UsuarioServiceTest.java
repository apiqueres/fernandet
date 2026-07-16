package com.fernandet.carta.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fernandet.carta.common.SolicitudInvalidaException;
import com.fernandet.carta.usuario.Usuario;
import com.fernandet.carta.usuario.UsuarioRepository;
import com.fernandet.carta.usuario.UsuarioService;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    // Encoder real: queremos verificar que el hash BCrypt se genera y valida de verdad.
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private UsuarioService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(repository, encoder);
    }

    private Usuario usuario(String username, String passwordEnClaro, boolean activo) {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setUsername(username);
        u.setPassword(encoder.encode(passwordEnClaro));
        u.setActivo(activo);
        return u;
    }

    @Test
    void autenticar_credencialesCorrectas_devuelveUsuario() {
        when(repository.findByUsername("admin")).thenReturn(Optional.of(usuario("admin", "secreta123", true)));

        assertThat(service.autenticar("admin", "secreta123").getUsername()).isEqualTo("admin");
    }

    @Test
    void autenticar_passwordIncorrecta_lanzaBadCredentials() {
        when(repository.findByUsername("admin")).thenReturn(Optional.of(usuario("admin", "secreta123", true)));

        assertThatThrownBy(() -> service.autenticar("admin", "equivocada"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void autenticar_usuarioInexistente_lanzaBadCredentials() {
        when(repository.findByUsername("fantasma")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.autenticar("fantasma", "loquesea"))
                .isInstanceOf(BadCredentialsException.class);
    }

    /** Usuario inexistente y password incorrecta deben ser indistinguibles para el cliente. */
    @Test
    void autenticar_noRevelaSiFalloUsuarioOPassword() {
        when(repository.findByUsername("admin")).thenReturn(Optional.of(usuario("admin", "secreta123", true)));
        when(repository.findByUsername("fantasma")).thenReturn(Optional.empty());

        Throwable porPassword = org.assertj.core.api.Assertions
                .catchThrowable(() -> service.autenticar("admin", "equivocada"));
        Throwable porUsuario = org.assertj.core.api.Assertions
                .catchThrowable(() -> service.autenticar("fantasma", "equivocada"));

        assertThat(porPassword).hasSameClassAs(porUsuario);
        assertThat(porPassword.getMessage()).isEqualTo(porUsuario.getMessage());
    }

    @Test
    void autenticar_usuarioInactivo_lanzaBadCredentials() {
        when(repository.findByUsername("antiguo")).thenReturn(Optional.of(usuario("antiguo", "secreta123", false)));

        assertThatThrownBy(() -> service.autenticar("antiguo", "secreta123"))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void crear_guardaLaPasswordCifradaConBCrypt() {
        when(repository.existsByUsername("nuevo")).thenReturn(false);
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);

        service.crear("nuevo", "miPasswordEnClaro", "Dueno del bar");

        verify(repository).save(captor.capture());
        String guardada = captor.getValue().getPassword();

        assertThat(guardada).isNotEqualTo("miPasswordEnClaro");
        assertThat(guardada).startsWith("$2");
        assertThat(encoder.matches("miPasswordEnClaro", guardada)).isTrue();
    }

    @Test
    void crear_usernameDuplicado_falla() {
        when(repository.existsByUsername("admin")).thenReturn(true);

        assertThatThrownBy(() -> service.crear("admin", "otra", null))
                .isInstanceOf(SolicitudInvalidaException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void cambiarPassword_conActualCorrecta_guardaElNuevoHash() {
        Usuario u = usuario("admin", "vieja123", true);
        when(repository.findByUsername("admin")).thenReturn(Optional.of(u));
        when(repository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        service.cambiarPassword("admin", "vieja123", "nueva4567");

        assertThat(encoder.matches("nueva4567", u.getPassword())).isTrue();
        assertThat(encoder.matches("vieja123", u.getPassword())).isFalse();
    }

    @Test
    void cambiarPassword_conActualIncorrecta_noCambiaNada() {
        Usuario u = usuario("admin", "vieja123", true);
        String hashOriginal = u.getPassword();
        when(repository.findByUsername("admin")).thenReturn(Optional.of(u));

        assertThatThrownBy(() -> service.cambiarPassword("admin", "equivocada", "nueva4567"))
                .isInstanceOf(BadCredentialsException.class);

        assertThat(u.getPassword()).isEqualTo(hashOriginal);
        verify(repository, never()).save(any());
    }

    @Test
    void cambiarPassword_repitiendoLaActual_falla() {
        when(repository.findByUsername("admin")).thenReturn(Optional.of(usuario("admin", "vieja123", true)));

        assertThatThrownBy(() -> service.cambiarPassword("admin", "vieja123", "vieja123"))
                .isInstanceOf(SolicitudInvalidaException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void toString_noFiltraElHash() {
        assertThat(usuario("admin", "secreta123", true).toString()).doesNotContain("$2");
    }
}
