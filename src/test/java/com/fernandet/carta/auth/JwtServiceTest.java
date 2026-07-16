package com.fernandet.carta.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRETO = "secreto-solo-para-tests-con-longitud-suficiente-256-bits";

    private final JwtService service = new JwtService(SECRETO, 86400);

    @Test
    void generarYExtraer_devuelveElMismoUsername() {
        String token = service.generarToken("admin");

        assertThat(service.extraerUsername(token)).isEqualTo("admin");
    }

    @Test
    void extraerUsername_conTokenManipulado_devuelveNull() {
        String token = service.generarToken("admin");
        String manipulado = token.substring(0, token.length() - 4) + "AAAA";

        assertThat(service.extraerUsername(manipulado)).isNull();
    }

    @Test
    void extraerUsername_conTokenBasura_devuelveNull() {
        assertThat(service.extraerUsername("esto-no-es-un-jwt")).isNull();
    }

    /** Un token firmado con otro secreto no debe colar. */
    @Test
    void extraerUsername_firmadoConOtroSecreto_devuelveNull() {
        JwtService otro = new JwtService("otro-secreto-completamente-distinto-de-256-bits-ok", 86400);

        assertThat(service.extraerUsername(otro.generarToken("admin"))).isNull();
    }

    @Test
    void extraerUsername_tokenCaducado_devuelveNull() {
        JwtService caducado = new JwtService(SECRETO, -60);

        assertThat(service.extraerUsername(caducado.generarToken("admin"))).isNull();
    }

    /** Arrancar con un secreto debil debe fallar en el momento del despliegue, no en runtime. */
    @Test
    void constructor_conSecretoCorto_falla() {
        assertThatThrownBy(() -> new JwtService("corto", 86400))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32");
    }
}
