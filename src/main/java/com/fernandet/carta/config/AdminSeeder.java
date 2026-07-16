package com.fernandet.carta.config;

import com.fernandet.carta.usuario.UsuarioRepository;
import com.fernandet.carta.usuario.UsuarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Crea el usuario admin inicial al arrancar, si y solo si aun no existe.
 *
 * Va aqui y no en un script Flyway a proposito: el hash BCrypt debe generarlo la aplicacion
 * con el mismo PasswordEncoder que valida el login. Hacerlo en SQL obligaria a meter la
 * password en claro dentro de la migracion (que queda versionada y en los logs de Flyway)
 * o a depender de la extension pgcrypto.
 *
 * Es idempotente: una vez creado el usuario en BD, estas variables de entorno dejan de tener
 * efecto y la gestion de usuarios pasa a ser exclusivamente por API.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UsuarioRepository repository;
    private final UsuarioService usuarioService;
    private final String username;
    private final String password;
    private final String nombre;

    public AdminSeeder(
            UsuarioRepository repository,
            UsuarioService usuarioService,
            @Value("${carta.admin-inicial.username:}") String username,
            @Value("${carta.admin-inicial.password:}") String password,
            @Value("${carta.admin-inicial.nombre:Administrador}") String nombre) {
        this.repository = repository;
        this.usuarioService = usuarioService;
        this.username = username;
        this.password = password;
        this.nombre = nombre;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }

        if (username.isBlank() || password.isBlank()) {
            log.warn("No hay usuarios en la base de datos y ADMIN_INICIAL_USERNAME/PASSWORD no estan "
                    + "definidas: no se podra acceder al panel. Defina ambas y reinicie.");
            return;
        }

        usuarioService.crear(username, password, nombre);
        log.info("Usuario admin inicial '{}' creado. Cambie su password desde el panel.", username);
    }
}
