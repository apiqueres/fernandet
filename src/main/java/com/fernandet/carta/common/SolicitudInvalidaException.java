package com.fernandet.carta.common;

/** Error de negocio atribuible al cliente (400). */
public class SolicitudInvalidaException extends RuntimeException {

    public SolicitudInvalidaException(String mensaje) {
        super(mensaje);
    }
}
