package com.fernandet.carta.postre;

import com.fernandet.carta.common.RecursoNoEncontradoException;
import com.fernandet.carta.common.SolicitudInvalidaException;
import com.fernandet.carta.postre.dto.PostreRequest;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PostreService {

    private final PostreRepository repository;

    public PostreService(PostreRepository repository) {
        this.repository = repository;
    }

    /** Carta publica: solo activos, en el orden manual definido por el admin. */
    @Transactional(readOnly = true)
    public List<Postre> listarActivos() {
        return repository.findByActivoTrueOrderByOrdenAsc();
    }

    /** Panel admin: incluye los ocultos (activo = false). */
    @Transactional(readOnly = true)
    public List<Postre> listarTodos() {
        return repository.findAllByOrderByOrdenAsc();
    }

    @Transactional(readOnly = true)
    public Postre buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el postre con id " + id));
    }

    @Transactional
    public Postre crear(PostreRequest req) {
        Postre p = new Postre();
        aplicar(p, req);
        // Si no se indica orden, va al final de la carta.
        if (req.orden() == null) {
            p.setOrden(siguienteOrden());
        }
        return repository.save(p);
    }

    @Transactional
    public Postre actualizar(Long id, PostreRequest req) {
        Postre p = buscarPorId(id);
        aplicar(p, req);
        return repository.save(p);
    }

    /**
     * Borrado definitivo del registro. Para retirar un postre de la carta conservandolo
     * (fuera de temporada, por ejemplo) esta el campo `activo`, que cambia actualizar().
     *
     * El fichero de imagen lo borra el controlador despues, no aqui: este servicio no
     * conoce el almacenamiento, igual que en la subida.
     */
    @Transactional
    public void eliminar(Long id) {
        repository.delete(buscarPorId(id));
    }

    @Transactional
    public Postre actualizarImagen(Long id, String imagenUrl) {
        Postre p = buscarPorId(id);
        p.setImagenUrl(imagenUrl);
        return repository.save(p);
    }

    /**
     * Reordena la carta: la posicion de cada id en la lista pasa a ser su campo `orden`.
     * Exige la lista completa de postres para evitar quedarnos con ordenes duplicados o huecos.
     */
    @Transactional
    public List<Postre> reordenar(List<Long> ids) {
        Set<Long> unicos = new HashSet<>(ids);
        if (unicos.size() != ids.size()) {
            throw new SolicitudInvalidaException("La lista de ids contiene duplicados");
        }

        List<Postre> todos = repository.findAll();
        Set<Long> existentes = todos.stream().map(Postre::getId).collect(Collectors.toSet());

        if (!existentes.equals(unicos)) {
            throw new SolicitudInvalidaException(
                    "La lista debe contener exactamente los ids de todos los postres existentes");
        }

        Map<Long, Postre> porId = todos.stream()
                .collect(Collectors.toMap(Postre::getId, Function.identity()));

        for (int i = 0; i < ids.size(); i++) {
            porId.get(ids.get(i)).setOrden(i);
        }
        return repository.saveAll(todos);
    }

    private void aplicar(Postre p, PostreRequest req) {
        p.setNombre(req.nombre().trim());
        p.setDescripcion(req.descripcion());
        p.setPrecio(req.precio());
        p.setAlergenos(req.alergenos());
        if (req.activo() != null) {
            p.setActivo(req.activo());
        }
        if (req.orden() != null) {
            p.setOrden(req.orden());
        }
    }

    private int siguienteOrden() {
        return repository.findAll().stream()
                .map(Postre::getOrden)
                .filter(java.util.Objects::nonNull)
                .max(Integer::compareTo)
                .map(max -> max + 1)
                .orElse(0);
    }
}
