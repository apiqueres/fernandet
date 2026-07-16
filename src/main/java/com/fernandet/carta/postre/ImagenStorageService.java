package com.fernandet.carta.postre;

import com.fernandet.carta.common.SolicitudInvalidaException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Guarda las imagenes de los postres en disco, en una carpeta configurable.
 * Los ficheros quedan bajo una ruta publica que en produccion sirve Nginx directamente.
 */
@Service
public class ImagenStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImagenStorageService.class);

    /** Tipos aceptados y su extension canonica. */
    private static final Map<String, String> TIPOS_PERMITIDOS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final Path directorio;
    private final String urlPublica;
    private final long tamanoMaximoBytes;

    public ImagenStorageService(
            @Value("${carta.imagenes.directorio}") String directorio,
            @Value("${carta.imagenes.url-publica}") String urlPublica,
            @Value("${carta.imagenes.tamano-maximo-bytes}") long tamanoMaximoBytes) {
        this.directorio = Paths.get(directorio).toAbsolutePath().normalize();
        this.urlPublica = urlPublica.endsWith("/")
                ? urlPublica.substring(0, urlPublica.length() - 1)
                : urlPublica;
        this.tamanoMaximoBytes = tamanoMaximoBytes;
    }

    /**
     * Valida y almacena el fichero.
     *
     * @return la URL publica relativa que se guarda en Postre.imagenUrl
     */
    public String guardar(MultipartFile fichero) {
        if (fichero == null || fichero.isEmpty()) {
            throw new SolicitudInvalidaException("El fichero esta vacio");
        }
        if (fichero.getSize() > tamanoMaximoBytes) {
            throw new SolicitudInvalidaException(
                    "La imagen supera el tamano maximo de " + (tamanoMaximoBytes / (1024 * 1024)) + " MB");
        }

        String contentType = fichero.getContentType();
        String extension = contentType == null ? null : TIPOS_PERMITIDOS.get(contentType.toLowerCase());
        if (extension == null) {
            throw new SolicitudInvalidaException("Tipo de imagen no permitido. Use jpg, png o webp");
        }

        // Verificamos los magic bytes: el Content-Type lo pone el cliente y es falsificable.
        if (!firmaCoincide(fichero, contentType)) {
            throw new SolicitudInvalidaException("El contenido del fichero no corresponde a " + contentType);
        }

        // Nombre generado por nosotros: el original del cliente nunca toca el sistema de ficheros.
        String nombre = UUID.randomUUID() + extension;
        Path destino = directorio.resolve(nombre).normalize();

        if (!destino.startsWith(directorio)) {
            throw new SolicitudInvalidaException("Ruta de destino invalida");
        }

        try {
            Files.createDirectories(directorio);
            try (InputStream in = fichero.getInputStream()) {
                Files.copy(in, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo guardar la imagen", e);
        }

        return urlPublica + "/" + nombre;
    }

    /** Borra la imagen anterior de un postre. Un fallo aqui no debe romper la peticion. */
    public void borrarSiExiste(String imagenUrl) {
        if (imagenUrl == null || imagenUrl.isBlank() || !imagenUrl.startsWith(urlPublica + "/")) {
            return;
        }
        String nombre = imagenUrl.substring(urlPublica.length() + 1);
        if (nombre.contains("/") || nombre.contains("..")) {
            return;
        }
        try {
            Path fichero = directorio.resolve(nombre).normalize();
            if (fichero.startsWith(directorio)) {
                Files.deleteIfExists(fichero);
            }
        } catch (IOException e) {
            log.warn("No se pudo borrar la imagen anterior {}", nombre, e);
        }
    }

    private boolean firmaCoincide(MultipartFile fichero, String contentType) {
        byte[] cabecera = new byte[12];
        try (InputStream in = fichero.getInputStream()) {
            int leidos = in.readNBytes(cabecera, 0, 12);
            if (leidos < 12) {
                return false;
            }
        } catch (IOException e) {
            return false;
        }

        return switch (contentType.toLowerCase()) {
            // JPEG: FF D8 FF
            case "image/jpeg" -> (cabecera[0] & 0xFF) == 0xFF
                    && (cabecera[1] & 0xFF) == 0xD8
                    && (cabecera[2] & 0xFF) == 0xFF;
            // PNG: 89 50 4E 47 0D 0A 1A 0A
            case "image/png" -> (cabecera[0] & 0xFF) == 0x89
                    && cabecera[1] == 'P' && cabecera[2] == 'N' && cabecera[3] == 'G'
                    && (cabecera[4] & 0xFF) == 0x0D && (cabecera[5] & 0xFF) == 0x0A
                    && (cabecera[6] & 0xFF) == 0x1A && (cabecera[7] & 0xFF) == 0x0A;
            // WEBP: "RIFF" .... "WEBP"
            case "image/webp" -> cabecera[0] == 'R' && cabecera[1] == 'I'
                    && cabecera[2] == 'F' && cabecera[3] == 'F'
                    && cabecera[8] == 'W' && cabecera[9] == 'E'
                    && cabecera[10] == 'B' && cabecera[11] == 'P';
            default -> false;
        };
    }
}
