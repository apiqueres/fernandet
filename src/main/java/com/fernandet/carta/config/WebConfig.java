package com.fernandet.carta.config;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sirve las imagenes subidas desde el directorio configurado.
 *
 * En produccion Nginx debe servir esta misma ruta directamente desde disco (ver README):
 * llegar hasta aqui significa que la peticion ha atravesado toda la aplicacion sin necesidad.
 * Se mantiene para que el frontend funcione en local sin Nginx delante.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final String directorio;
    private final String urlPublica;

    public WebConfig(
            @Value("${carta.imagenes.directorio}") String directorio,
            @Value("${carta.imagenes.url-publica}") String urlPublica) {
        this.directorio = directorio;
        this.urlPublica = urlPublica;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path ruta = Paths.get(directorio).toAbsolutePath().normalize();
        String patron = urlPublica.endsWith("/") ? urlPublica + "**" : urlPublica + "/**";

        registry.addResourceHandler(patron)
                .addResourceLocations(ruta.toUri().toString());
    }
}
