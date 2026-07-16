package com.fernandet.carta.postre;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/**
 * Verifica las derived queries y la auditoria de fechas contra H2.
 * Ojo: H2 no es Postgres. La validez de los scripts Flyway se comprueba al arrancar
 * la aplicacion contra la BD real (ver README).
 */
@DataJpaTest
class PostreRepositoryTest {

    @Autowired
    private PostreRepository repository;

    private Postre nuevo(String nombre, int orden, boolean activo) {
        Postre p = new Postre();
        p.setNombre(nombre);
        p.setPrecio(new BigDecimal("5.50"));
        p.setOrden(orden);
        p.setActivo(activo);
        return p;
    }

    @Test
    void findByActivoTrueOrderByOrdenAsc_excluyeInactivosYRespetaElOrden() {
        repository.save(nuevo("Tarta", 2, true));
        repository.save(nuevo("Oculto", 1, false));
        repository.save(nuevo("Flan", 0, true));

        List<Postre> carta = repository.findByActivoTrueOrderByOrdenAsc();

        assertThat(carta).extracting(Postre::getNombre).containsExactly("Flan", "Tarta");
    }

    @Test
    void findAllByOrderByOrdenAsc_incluyeInactivos() {
        repository.save(nuevo("Tarta", 1, true));
        repository.save(nuevo("Oculto", 0, false));

        assertThat(repository.findAllByOrderByOrdenAsc())
                .extracting(Postre::getNombre)
                .containsExactly("Oculto", "Tarta");
    }

    @Test
    void alGuardar_seRellenanLasFechasAutomaticamente() {
        Postre guardado = repository.save(nuevo("Flan", 0, true));

        assertThat(guardado.getFechaCreacion()).isNotNull();
        assertThat(guardado.getFechaActualizacion()).isNotNull();
    }

    @Test
    void activoYOrden_tienenValoresPorDefecto() {
        Postre p = new Postre();
        p.setNombre("Flan");
        p.setPrecio(new BigDecimal("4.00"));

        Postre guardado = repository.save(p);

        assertThat(guardado.isActivo()).isTrue();
        assertThat(guardado.getOrden()).isZero();
    }
}
