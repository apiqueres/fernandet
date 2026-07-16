package com.fernandet.carta.postre;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminPostreControllerTest {

    @Mock
    private PostreService service;

    @Mock
    private ImagenStorageService imagenStorage;

    @InjectMocks
    private AdminPostreController controller;

    private static Postre postreCon(String imagenUrl) {
        Postre p = new Postre();
        p.setId(1L);
        p.setNombre("Flan");
        p.setPrecio(new BigDecimal("5.50"));
        p.setImagenUrl(imagenUrl);
        p.setActivo(true);
        return p;
    }

    @Test
    void eliminar_borraLaImagenDelDiscoSoloDespuesDeConfirmarLaBd() {
        when(service.buscarPorId(1L)).thenReturn(postreCon("/api/imagenes/foto.png"));

        controller.eliminar(1L);

        InOrder orden = inOrder(service, imagenStorage);
        orden.verify(service).eliminar(1L);
        orden.verify(imagenStorage).borrarSiExiste("/api/imagenes/foto.png");
    }

    /**
     * Si el borrado en BD falla, el postre sigue vivo: borrar su imagen lo dejaria
     * con una foto rota. El fichero solo se toca cuando la fila ya no existe.
     */
    @Test
    void eliminar_siFallaLaBd_noBorraLaImagen() {
        when(service.buscarPorId(1L)).thenReturn(postreCon("/api/imagenes/foto.png"));
        doThrow(new RuntimeException("fallo de BD")).when(service).eliminar(1L);

        assertThatThrownBy(() -> controller.eliminar(1L)).isInstanceOf(RuntimeException.class);

        verify(imagenStorage, never()).borrarSiExiste(any());
    }

    @Test
    void eliminar_postreSinImagen_noRompe() {
        when(service.buscarPorId(1L)).thenReturn(postreCon(null));

        controller.eliminar(1L);

        verify(service).eliminar(1L);
        verify(imagenStorage).borrarSiExiste(null);
    }
}
