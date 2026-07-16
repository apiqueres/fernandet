package com.fernandet.carta.postre;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fernandet.carta.common.RecursoNoEncontradoException;
import com.fernandet.carta.common.SolicitudInvalidaException;
import com.fernandet.carta.postre.dto.PostreRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PostreServiceTest {

    @Mock
    private PostreRepository repository;

    @InjectMocks
    private PostreService service;

    private static Postre postre(Long id, String nombre, int orden, boolean activo) {
        Postre p = new Postre();
        p.setId(id);
        p.setNombre(nombre);
        p.setPrecio(new BigDecimal("5.50"));
        p.setOrden(orden);
        p.setActivo(activo);
        return p;
    }

    private static PostreRequest request(String nombre, String precio) {
        return new PostreRequest(nombre, "desc", new BigDecimal(precio), "gluten", null, null);
    }

    @Test
    void listarActivos_usaLaConsultaFiltradaYOrdenada() {
        List<Postre> esperados = List.of(postre(1L, "Flan", 0, true));
        when(repository.findByActivoTrueOrderByOrdenAsc()).thenReturn(esperados);

        assertThat(service.listarActivos()).isEqualTo(esperados);
        verify(repository).findByActivoTrueOrderByOrdenAsc();
    }

    /**
     * Borrado real. Ocultar un postre temporalmente es responsabilidad de `activo`,
     * que se cambia con actualizar(): son dos operaciones distintas a proposito.
     */
    @Test
    void eliminar_borraElRegistroDeVerdad() {
        Postre p = postre(1L, "Flan", 0, true);
        when(repository.findById(1L)).thenReturn(Optional.of(p));

        service.eliminar(1L);

        verify(repository).delete(p);
        verify(repository, never()).save(any());
    }

    @Test
    void eliminar_inexistente_lanza404() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.eliminar(99L))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void buscarPorId_inexistente_lanza404() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscarPorId(99L))
                .isInstanceOf(RecursoNoEncontradoException.class)
                .hasMessageContaining("99");
    }

    @Test
    void crear_sinOrden_loColocaAlFinalDeLaCarta() {
        when(repository.findAll()).thenReturn(List.of(
                postre(1L, "Flan", 0, true),
                postre(2L, "Tarta", 7, true)));
        when(repository.save(any(Postre.class))).thenAnswer(inv -> inv.getArgument(0));

        Postre creado = service.crear(request("Brownie", "6.00"));

        assertThat(creado.getOrden()).isEqualTo(8);
    }

    @Test
    void crear_primerPostre_empiezaEnCero() {
        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any(Postre.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.crear(request("Brownie", "6.00")).getOrden()).isZero();
    }

    @Test
    void reordenar_asignaOrdenSegunLaPosicionEnLaLista() {
        Postre flan = postre(1L, "Flan", 0, true);
        Postre tarta = postre(2L, "Tarta", 1, true);
        Postre brownie = postre(3L, "Brownie", 2, true);
        when(repository.findAll()).thenReturn(List.of(flan, tarta, brownie));
        when(repository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        service.reordenar(List.of(3L, 1L, 2L));

        assertThat(brownie.getOrden()).isZero();
        assertThat(flan.getOrden()).isEqualTo(1);
        assertThat(tarta.getOrden()).isEqualTo(2);
    }

    @Test
    void reordenar_incluyeLosInactivos() {
        Postre visible = postre(1L, "Flan", 0, true);
        Postre oculto = postre(2L, "Tarta", 1, false);
        when(repository.findAll()).thenReturn(List.of(visible, oculto));
        when(repository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        service.reordenar(List.of(2L, 1L));

        assertThat(oculto.getOrden()).isZero();
        assertThat(visible.getOrden()).isEqualTo(1);
    }

    @Test
    void reordenar_conIdsDuplicados_falla() {
        assertThatThrownBy(() -> service.reordenar(List.of(1L, 1L)))
                .isInstanceOf(SolicitudInvalidaException.class)
                .hasMessageContaining("duplicados");

        verify(repository, never()).saveAll(any());
    }

    @Test
    void reordenar_listaIncompleta_falla() {
        when(repository.findAll()).thenReturn(List.of(
                postre(1L, "Flan", 0, true),
                postre(2L, "Tarta", 1, true)));

        assertThatThrownBy(() -> service.reordenar(List.of(1L)))
                .isInstanceOf(SolicitudInvalidaException.class);

        verify(repository, never()).saveAll(any());
    }

    @Test
    void reordenar_conIdInexistente_falla() {
        when(repository.findAll()).thenReturn(List.of(postre(1L, "Flan", 0, true)));

        assertThatThrownBy(() -> service.reordenar(List.of(99L)))
                .isInstanceOf(SolicitudInvalidaException.class);
    }

    @Test
    void actualizar_conservaLaImagenExistente() {
        Postre p = postre(1L, "Flan", 0, true);
        p.setImagenUrl("/api/imagenes/abc.jpg");
        when(repository.findById(1L)).thenReturn(Optional.of(p));
        when(repository.save(any(Postre.class))).thenAnswer(inv -> inv.getArgument(0));

        Postre actualizado = service.actualizar(1L, request("Flan de la casa", "7.25"));

        assertThat(actualizado.getNombre()).isEqualTo("Flan de la casa");
        assertThat(actualizado.getPrecio()).isEqualByComparingTo("7.25");
        assertThat(actualizado.getImagenUrl()).isEqualTo("/api/imagenes/abc.jpg");
    }

    @Test
    void crear_recortaEspaciosDelNombre() {
        when(repository.findAll()).thenReturn(List.of());
        when(repository.save(any(Postre.class))).thenAnswer(inv -> inv.getArgument(0));
        ArgumentCaptor<Postre> captor = ArgumentCaptor.forClass(Postre.class);

        service.crear(request("  Brownie  ", "6.00"));

        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getNombre()).isEqualTo("Brownie");
    }
}
