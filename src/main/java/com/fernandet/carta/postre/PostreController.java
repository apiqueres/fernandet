package com.fernandet.carta.postre;

import com.fernandet.carta.postre.dto.PostreResponse;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Carta publica. Sin autenticacion: es lo que ve el cliente final del bar. */
@RestController
@RequestMapping("/api/postres")
public class PostreController {

    private final PostreService service;

    public PostreController(PostreService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<PostreResponse>> listar() {
        List<PostreResponse> carta = service.listarActivos().stream()
                .map(PostreResponse::from)
                .toList();
        return ResponseEntity.ok(carta);
    }
}
