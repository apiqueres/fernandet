package com.fernandet.carta.postre.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** Lista de IDs en el nuevo orden: la posicion en la lista pasa a ser el campo `orden`. */
public record ReordenarRequest(

        @NotEmpty(message = "Debe indicar al menos un id")
        List<Long> ids
) {}
