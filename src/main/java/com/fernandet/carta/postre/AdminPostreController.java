package com.fernandet.carta.postre;

import com.fernandet.carta.postre.dto.PostreRequest;
import com.fernandet.carta.postre.dto.PostreResponse;
import com.fernandet.carta.postre.dto.ReordenarRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Panel de administracion. Todo protegido con JWT (ver SecurityConfig). */
@RestController
@RequestMapping("/api/admin/postres")
public class AdminPostreController {

    private final PostreService service;
    private final ImagenStorageService imagenStorage;

    public AdminPostreController(PostreService service, ImagenStorageService imagenStorage) {
        this.service = service;
        this.imagenStorage = imagenStorage;
    }

    @GetMapping
    public ResponseEntity<List<PostreResponse>> listarTodos() {
        return ResponseEntity.ok(service.listarTodos().stream().map(PostreResponse::from).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PostreResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(PostreResponse.from(service.buscarPorId(id)));
    }

    @PostMapping
    public ResponseEntity<PostreResponse> crear(@Valid @RequestBody PostreRequest req) {
        Postre creado = service.crear(req);
        return ResponseEntity
                .created(URI.create("/api/admin/postres/" + creado.getId()))
                .body(PostreResponse.from(creado));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PostreResponse> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody PostreRequest req) {
        return ResponseEntity.ok(PostreResponse.from(service.actualizar(id, req)));
    }

    /** Borrado definitivo: elimina el registro y su imagen del disco. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        String imagen = service.buscarPorId(id).getImagenUrl();

        service.eliminar(id);

        // Solo tras confirmar el borrado en BD: un fichero huerfano es preferible a un
        // postre vivo cuya imagen ya no existe. Mismo criterio que en subirImagen.
        imagenStorage.borrarSiExiste(imagen);

        return ResponseEntity.noContent().build();
    }

    @PutMapping("/reordenar")
    public ResponseEntity<List<PostreResponse>> reordenar(@Valid @RequestBody ReordenarRequest req) {
        List<PostreResponse> reordenados = service.reordenar(req.ids()).stream()
                .map(PostreResponse::from)
                .sorted((a, b) -> Integer.compare(a.orden(), b.orden()))
                .toList();
        return ResponseEntity.ok(reordenados);
    }

    @PostMapping(path = "/{id}/imagen", consumes = "multipart/form-data")
    public ResponseEntity<PostreResponse> subirImagen(
            @PathVariable Long id,
            @RequestParam("fichero") MultipartFile fichero) {

        Postre postre = service.buscarPorId(id);
        String anterior = postre.getImagenUrl();

        String url = imagenStorage.guardar(fichero);
        Postre actualizado = service.actualizarImagen(id, url);

        // Solo tras confirmar el cambio en BD: si algo falla antes, la imagen vieja sigue sirviendo.
        imagenStorage.borrarSiExiste(anterior);

        return ResponseEntity.ok(PostreResponse.from(actualizado));
    }
}
