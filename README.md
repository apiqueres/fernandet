# Carta de Postres — API REST

Backend para gestionar la carta de postres de un bar: una API pública que consume la carta
digital y un área de administración protegida con JWT que consume el panel del dueño.

Solo backend. El frontend se desarrolla aparte y consume esta API.

- **Java 17** · **Spring Boot 3.5.16** · **PostgreSQL** · **Flyway** · **JWT (jjwt)**
- Toda la configuración va por variables de entorno: no hay dominios, credenciales ni rutas
  fijadas en el código.

---

## Índice

1. [Arranque rápido en local](#arranque-rápido-en-local)
2. [Endpoints](#endpoints)
3. [Variables de entorno](#variables-de-entorno)
4. [El usuario admin inicial](#el-usuario-admin-inicial)
5. [Imágenes](#imágenes)
6. [CORS](#cors)
7. [Probar la API](#probar-la-api)
8. [Tests](#tests)
9. [Despliegue en el VPS](#despliegue-en-el-vps)
10. [Estructura del proyecto](#estructura-del-proyecto)

---

## Arranque rápido en local

Para desarrollar el frontend contra esta API.

### 1. Requisitos

- JDK 17 o superior (`java -version`)
- PostgreSQL en marcha (`psql --version`)
- Maven **no** hace falta: el proyecto incluye el wrapper (`./mvnw`)

### 2. Crear la base de datos

```bash
sudo -u postgres psql -c "CREATE ROLE carta WITH LOGIN PASSWORD 'una-password-local';" \
                      -c "CREATE DATABASE carta_postres OWNER carta;"
```

No hay que crear ninguna tabla a mano: Flyway aplica las migraciones al arrancar.

### 3. Configurar el entorno

```bash
cp .env.example .env
```

Edite `.env` y ponga, como mínimo:

- `DB_PASSWORD` — la del paso anterior
- `JWT_SECRETO` — genérelo con `openssl rand -base64 48`
- `ADMIN_INICIAL_USERNAME` y `ADMIN_INICIAL_PASSWORD` — sus credenciales del panel

### 4. Arrancar

```bash
set -a && source .env && set +a
./mvnw spring-boot:run
```

En `http://localhost:8080`. Compruebe que responde:

```bash
curl http://localhost:8080/api/postres        # []  — carta vacía
curl http://localhost:8080/actuator/health    # {"status":"UP"}
```

En el primer arranque el log debe mostrar `Usuario admin inicial 'admin' creado`.

### 5. Obtener un token

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"su-password"}'
```

La respuesta trae el `token` que va en la cabecera `Authorization: Bearer <token>` de todas
las llamadas a `/api/admin/**`.

> El frontend en `localhost:4200`, `:3000` o `:5173` ya está permitido por CORS. Para otro
> puerto, añádalo a `CORS_ORIGENES`.

---

## Endpoints

### Públicos — sin token

| Método | Ruta | Descripción |
|---|---|---|
| `POST` | `/api/auth/login` | Devuelve el JWT. Cuerpo: `{username, password}` |
| `GET` | `/api/postres` | La carta: solo activos, ordenados por `orden` |
| `GET` | `/api/imagenes/{fichero}` | Imagen de un postre |
| `GET` | `/actuator/health` | Healthcheck |

### Protegidos — requieren `Authorization: Bearer <token>`

| Método | Ruta | Descripción |
|---|---|---|
| `PUT` | `/api/auth/cambiar-password` | Cuerpo: `{passwordActual, passwordNueva}` |
| `GET` | `/api/admin/postres` | Todos, incluidos los ocultos |
| `GET` | `/api/admin/postres/{id}` | Uno concreto |
| `POST` | `/api/admin/postres` | Crear. Devuelve 201 |
| `PUT` | `/api/admin/postres/{id}` | Actualizar |
| `DELETE` | `/api/admin/postres/{id}` | Borrado definitivo: elimina el registro y su imagen |
| `PUT` | `/api/admin/postres/reordenar` | Cuerpo: `{ids: [3, 1, 2]}` |
| `POST` | `/api/admin/postres/{id}/imagen` | `multipart/form-data`, campo `fichero` |

### El modelo `Postre`

```json
{
  "id": 1,
  "nombre": "Tarta de queso",
  "descripcion": "Al horno, con coulis de frutos rojos",
  "precio": 6.50,
  "alergenos": "gluten, lacteos, huevo",
  "imagenUrl": "/api/imagenes/9f8e7d6c-....jpg",
  "activo": true,
  "orden": 0,
  "fechaCreacion": "2026-01-15T12:00:00",
  "fechaActualizacion": "2026-01-15T12:00:00"
}
```

Al crear/actualizar solo se aceptan `nombre` (obligatorio), `descripcion`, `precio`
(obligatorio, ≥ 0), `alergenos`, `activo` y `orden`. `imagenUrl` es de solo lectura: se
establece con el endpoint de subida. Si se omite `orden`, el postre va al final de la carta.

### Formato de los errores

Todos los errores devuelven el mismo JSON:

```json
{ "codigo": 404, "mensaje": "No existe el postre con id 99", "timestamp": "2026-01-15T12:00:00" }
```

Los de validación añaden el detalle por campo:

```json
{
  "codigo": 400,
  "mensaje": "Error de validacion",
  "timestamp": "2026-01-15T12:00:00",
  "errores": { "precio": "El precio no puede ser negativo" }
}
```

Códigos: `400` validación o petición inválida · `401` sin token, token caducado o credenciales
incorrectas · `403` sin permiso · `404` no existe · `413` fichero demasiado grande · `500` error
interno (nunca expone el stacktrace).

> **Login:** un usuario inexistente y una password incorrecta devuelven exactamente el mismo
> `401 Credenciales incorrectas`. Es deliberado: distinguirlos permitiría a un atacante
> averiguar qué usuarios existen. El servicio gasta además el mismo tiempo de CPU en ambos
> casos, para que tampoco se distingan por la latencia.

### Reordenar

`PUT /api/admin/postres/reordenar` recibe la lista completa de ids en el orden deseado; la
posición de cada uno pasa a ser su campo `orden`:

```json
{ "ids": [3, 1, 2] }
```

Debe incluir **todos** los postres existentes, también los inactivos. Una lista parcial o con
duplicados devuelve 400: así la carta nunca queda con órdenes repetidos o con huecos.

---

## Variables de entorno

Todas están documentadas en [`.env.example`](.env.example). Resumen:

| Variable | Por defecto | Notas |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/carta_postres` | |
| `DB_USER` | `carta` | |
| `DB_PASSWORD` | — | |
| `SERVER_PORT` | `8080` | Puerto al que apunta Nginx |
| `JWT_SECRETO` | — | **Obligatoria.** Mínimo 32 caracteres |
| `JWT_EXPIRACION_SEGUNDOS` | `86400` | 24 h |
| `ADMIN_INICIAL_USERNAME` | vacío | Solo para el seed inicial |
| `ADMIN_INICIAL_PASSWORD` | vacío | Solo para el seed inicial |
| `ADMIN_INICIAL_NOMBRE` | `Administrador` | Nombre visible |
| `IMAGENES_DIRECTORIO` | `./data/imagenes` | En el VPS, ruta persistente |
| `IMAGENES_URL_PUBLICA` | `/api/imagenes` | Debe coincidir con la `location` de Nginx |
| `IMAGEN_TAMANO_MAXIMO_BYTES` | `3145728` (3 MB) | Validación del servicio |
| `IMAGEN_TAMANO_MAXIMO` | `3MB` | Límite de Spring. Manténgala coherente con la anterior |
| `CORS_ORIGENES` | puertos de localhost | Lista separada por comas |
| `LOG_LEVEL` | `INFO` | |

`JWT_SECRETO` es la única sin valor por defecto: la aplicación **no arranca** sin ella, ni con
un secreto de menos de 32 caracteres. Es intencionado — un secreto débil por defecto acabaría
en producción sin que nadie se diera cuenta.

---

## El usuario admin inicial

Al arrancar, si la tabla `usuario` está **vacía**, la aplicación crea un usuario con
`ADMIN_INICIAL_USERNAME` / `ADMIN_INICIAL_PASSWORD` y la password cifrada con BCrypt.

Detalles importantes:

- **Solo ocurre si no hay ningún usuario.** Con la tabla ya poblada, estas variables se
  ignoran por completo: cambiar `ADMIN_INICIAL_PASSWORD` y reiniciar **no** cambia la password.
  Para eso está `PUT /api/auth/cambiar-password`.
- Una vez creado el usuario, puede vaciar ambas variables del `.env` del servidor.
- Si la tabla está vacía y las variables no están definidas, la aplicación arranca igualmente
  pero avisa en el log de que nadie podrá entrar al panel.

Está implementado en [`AdminSeeder`](src/main/java/com/fernandet/carta/config/AdminSeeder.java)
y no en un script de Flyway a propósito: el hash debe generarlo el mismo `PasswordEncoder` que
luego valida el login. Hacerlo en SQL obligaría a poner la password en claro dentro de una
migración —que queda versionada en git y en la tabla de historial de Flyway— o a depender de la
extensión `pgcrypto`. Las migraciones crean el esquema; el seed lo hace la aplicación.

### Crear más usuarios

Todos los usuarios tienen acceso total (rol `ADMIN` implícito, sin sistema de roles). No hay
endpoint público de registro. `UsuarioService.crear(...)` está listo para exponerlo en un
endpoint protegido si el cliente llega a necesitar varias cuentas.

---

## Imágenes

`POST /api/admin/postres/{id}/imagen` con `multipart/form-data`, campo `fichero`:

```bash
curl -X POST http://localhost:8080/api/admin/postres/1/imagen \
  -H "Authorization: Bearer $TOKEN" \
  -F "fichero=@tarta.jpg"
```

Devuelve el postre con `imagenUrl` ya actualizado. Qué hace el servicio:

- Acepta **jpg, png y webp**, hasta **3 MB** (`IMAGEN_TAMANO_MAXIMO_BYTES`).
- Verifica los **magic bytes** del fichero, no solo el `Content-Type`: la cabecera la pone el
  cliente y es falsificable.
- Renombra a un **UUID**. El nombre original nunca toca el sistema de ficheros, lo que descarta
  de raíz el path traversal y las colisiones.
- Borra la imagen anterior del postre, pero solo **después** de confirmar el cambio en base de
  datos: si algo falla antes, la imagen vieja sigue sirviéndose.

Los ficheros van a `IMAGENES_DIRECTORIO` y se sirven bajo `IMAGENES_URL_PUBLICA`. En local los
sirve la propia aplicación, así que el frontend funciona sin Nginx delante. **En producción
debe servirlos Nginx directamente desde disco** (ver más abajo): no tiene sentido que una
petición de una imagen estática atraviese toda la aplicación.

---

## CORS

`CORS_ORIGENES` admite una lista separada por comas. Por defecto están los puertos habituales
de desarrollo (`4200`, `3000`, `5173`).

Al desplegar, añada el dominio del cliente:

```bash
CORS_ORIGENES=https://www.dominio-del-cliente.com,https://dominio-del-cliente.com
```

El origen debe coincidir **exactamente**: el esquema y el subdominio cuentan
(`https://www.x.com` y `https://x.com` son orígenes distintos). Se permiten los métodos
`GET, POST, PUT, DELETE, OPTIONS` y las cabeceras `Authorization` y `Content-Type`.

---

## Probar la API

### Con curl

[`docs/api.sh`](docs/api.sh) recorre el flujo completo — login, CRUD, subida de imagen,
reordenado, soft delete, y los casos de error. Útil como prueba de humo tras desplegar:

```bash
./docs/api.sh                                    # flujo completo
./docs/api.sh login                              # solo imprime el token
BASE_URL=https://api.dominio.com ./docs/api.sh   # contra el VPS
```

Requiere `curl` y `jq`. Las credenciales salen de `ADMIN_USERNAME` / `ADMIN_PASSWORD`.

### Con Bruno

[`docs/bruno/`](docs/bruno) es una colección lista para abrir con [Bruno](https://usebruno.com):
*Open Collection* → seleccione la carpeta → elija el entorno `local`.

Ejecute **01 - Login** primero: guarda el token en el entorno y el resto de peticiones lo usan
automáticamente. **05 - Crear postre** hace lo mismo con el id.

---

## Tests

```bash
./mvnw test
```

33 tests, sin Docker ni base de datos externa:

- `PostreServiceTest` — borrado, reordenado y sus casos inválidos, orden automático al crear.
- `AdminPostreControllerTest` — el borrado elimina también la imagen, y solo si la BD confirmó.
- `UsuarioServiceTest` — BCrypt real (no mockeado): verifica que la password se guarda cifrada,
  que el login no revela si falló el usuario o la password, y que un usuario inactivo no entra.
- `JwtServiceTest` — token manipulado, caducado o firmado con otro secreto se rechazan.
- `PostreRepositoryTest` — `@DataJpaTest` sobre H2: derived queries, defaults y auditoría de fechas.

> H2 no es Postgres y los scripts de Flyway no se ejecutan contra él: las migraciones se validan
> al arrancar la aplicación contra la base real. Con `ddl-auto: validate`, un desajuste entre las
> entidades y el esquema hace fallar el arranque, no una petición en caliente.

---

## Despliegue en el VPS

### 1. Compilar

```bash
./mvnw clean package
```

Genera `target/carta-postres-0.0.1-SNAPSHOT.jar`, con el servidor embebido dentro.

### 2. Base de datos

```bash
sudo -u postgres psql -c "CREATE ROLE carta WITH LOGIN PASSWORD 'password-fuerte';" \
                      -c "CREATE DATABASE carta_postres OWNER carta;"
```

Flyway crea las tablas en el primer arranque.

### 3. Colocar los ficheros

El proyecto vive en `/opt/fernandet`, propiedad del usuario que ejecuta el servicio:

```bash
git clone git@github.com:apiqueres/fernandet.git /opt/fernandet
cd /opt/fernandet
./mvnw clean package
cp target/carta-postres-*.jar /opt/fernandet/carta-postres.jar
```

El jar se copia a una ruta fija a propósito: `target/` se borra con cada `clean`, y la unidad
systemd necesita una ruta que no cambie de nombre en cada versión.

Las imágenes van a `/opt/fernandet/data/imagenes`, que **no se versiona** (está en `.gitignore`)
y sobrevive a los redespliegues: un `git pull` no se lleva por delante las fotos del cliente.

### 4. Variables de entorno

```bash
cp .env.example .env
chmod 600 .env          # contiene la password de la base de datos y el secreto JWT
nano .env
```

La unidad systemd lee este mismo fichero con `EnvironmentFile=/opt/fernandet/.env`, así que no
hay dos copias de la configuración que puedan desincronizarse.

Para producción:

```properties
DB_URL=jdbc:postgresql://localhost:5432/carta_postres
DB_USER=carta
DB_PASSWORD=<la password fuerte del paso 2>
SERVER_PORT=8081
JWT_SECRETO=<openssl rand -base64 48>
ADMIN_INICIAL_USERNAME=admin
ADMIN_INICIAL_PASSWORD=<password del primer arranque>
IMAGENES_DIRECTORIO=./data/imagenes
CORS_ORIGENES=https://www.dominio-del-cliente.com,https://dominio-del-cliente.com
```

> **El puerto no es cosmético.** En este servidor el 8080 lo ocupa `piq3d-backend.jar`, otra
> aplicación. Arrancar la carta en el 8080 falla por puerto en uso y la deja caída. El valor
> debe coincidir con el `proxy_pass` del bloque `location ^~ /reels-manager/` de Nginx.
>
> `IMAGENES_DIRECTORIO` es relativa a `WorkingDirectory=/opt/fernandet`, que fija la unidad.

### 5. Servicio systemd

La unidad está versionada en este repositorio: [`carta.service`](carta.service). Se instala
copiándola:

```bash
sudo cp /opt/fernandet/carta.service /etc/systemd/system/carta.service
sudo systemctl daemon-reload
sudo systemctl enable --now carta
systemctl status carta
sudo journalctl -u carta -f          # el log del primer arranque confirma el seed del admin
```

Antes de arrancarla, asegúrese de que no queda ningún proceso manual ocupando el puerto, o el
servicio fallará al no poder abrirlo:

```bash
sudo pkill -f 'spring-boot:run'; sudo pkill -f 'CartaApplication'
```

Detalles de la unidad que conviene entender antes de tocarla:

- **`After=postgresql.service`** — la aplicación valida el esquema contra Flyway al arrancar. Sin
  esperar a Postgres, al reiniciar el servidor arrancaría antes que la base de datos y moriría en
  el primer intento.
- **`Restart=always` + `RestartSec=10`** — si la aplicación se cae, vuelve sola. Verificado con un
  `kill -9`: systemd la levantó de nuevo en 14 segundos.
- **`SuccessExitStatus=143`** — 143 = 128 + SIGTERM, que es como termina la JVM cuando systemd la
  para. Sin esta línea, cada parada limpia se registraría como fallo.
- **Ejecuta el jar, no `mvnw spring-boot:run`** — una JVM en vez de dos, sin Maven de por medio y
  con un arranque mucho más rápido. `mvnw spring-boot:run` es para desarrollo.
- **`ReadWritePaths=/opt/fernandet/data`** — con `ProtectSystem=strict`, el resto del disco es de
  solo lectura para el servicio. Lo único que necesita escribir son las imágenes.

### 6. Nginx

> **Si la aplicación se sirve bajo un prefijo de ruta** (aquí `/reels-manager/`) en un `server`
> que ya tenga una `location` con expresión regular para ficheros estáticos, ese bloque **debe**
> declararse con `^~`:
>
> ```nginx
> location ^~ /reels-manager/ {     # sin el ^~, las imágenes devuelven 404
> ```
>
> En Nginx una regex gana a un prefijo normal. Una regla como
> `location ~* ^(?!/api/).*\.(png|jpg|...)$` se queda con
> `/reels-manager/api/imagenes/foto.png` —no empieza por `/api/` y acaba en `.png`— y la resuelve
> con `try_files` contra el disco: 404, sin llegar nunca a la aplicación. El síntoma engaña:
> las subidas funcionan (no tienen extensión en la URL) pero las fotos no se ven, y como el
> frontend sustituye la imagen rota por el icono de «sin fotografía», parece un fallo de subida.
> `^~` le dice a Nginx que decida en ese prefijo y no evalúe las regex.

`/etc/nginx/sites-available/carta`:

```nginx
server {
    listen 80;
    server_name dominio-del-cliente.com www.dominio-del-cliente.com;

    # Imágenes servidas directamente desde disco, sin pasar por la aplicación.
    # Debe coincidir con IMAGENES_URL_PUBLICA e IMAGENES_DIRECTORIO.
    location /api/imagenes/ {
        alias /var/lib/carta/imagenes/;
        expires 30d;
        add_header Cache-Control "public";
        access_log off;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host              $host;
        proxy_set_header X-Real-IP         $remote_addr;
        proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    # Debe ser >= IMAGEN_TAMANO_MAXIMO, o Nginx cortará la subida antes de que
    # la aplicación llegue a ver el fichero.
    client_max_body_size 5M;

    # El frontend compilado, cuando lo despliegue.
    # root /var/www/carta;
    # location / { try_files $uri $uri/ /index.html; }
}
```

```bash
sudo ln -s /etc/nginx/sites-available/carta /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
```

### 7. HTTPS

```bash
sudo certbot --nginx -d dominio-del-cliente.com -d www.dominio-del-cliente.com
```

El JWT viaja en cada petición: sin TLS, cualquiera en la red del bar puede capturarlo y entrar
al panel. Con el certificado puesto, `CORS_ORIGENES` debe usar `https://`.

### 8. Comprobar

```bash
curl https://dominio-del-cliente.com/api/postres      # []
BASE_URL=https://dominio-del-cliente.com ADMIN_PASSWORD='...' ./docs/api.sh
```

Y entre al panel con el admin inicial para **cambiar la password** desde
`PUT /api/auth/cambiar-password`.

### Redespliegue

**Backend:**

```bash
cd /opt/fernandet
git pull
./mvnw clean package
cp target/carta-postres-*.jar /opt/fernandet/carta-postres.jar
sudo systemctl restart carta
curl localhost:8081/actuator/health          # {"status":"UP"}
```

Las migraciones nuevas se aplican solas al arrancar. Los datos y las imágenes no se tocan.

**Frontend:** son ficheros estáticos; no hay que reiniciar nada.

```bash
cp /opt/fernandet/frontend/index.html       /var/www/piq3d/frontend/postres/index.html
cp /opt/fernandet/frontend/admin/index.html /var/www/piq3d/frontend/postres/admin/index.html
```

> Este paso es una copia manual, no un despliegue automatizado: el frontend servido vive en
> `/var/www/piq3d/frontend/postres/` y es una **copia**, no un enlace a este repositorio.
> Editar aquí sin copiar no cambia nada de lo que ve el cliente.

---

## Estructura del proyecto

```
src/main/java/com/fernandet/carta/
├── CartaApplication.java
├── auth/
│   ├── AuthController.java          POST /login, PUT /cambiar-password
│   ├── JwtService.java              genera y valida los tokens
│   └── dto/                         LoginRequest/Response, CambiarPasswordRequest
├── usuario/
│   ├── Usuario.java                 entidad; toString() no filtra el hash
│   ├── UsuarioRepository.java       findByUsername
│   └── UsuarioService.java          login, alta, cambio de password
├── postre/
│   ├── Postre.java                  entidad, con auditoría de fechas
│   ├── PostreRepository.java        findByActivoTrueOrderByOrdenAsc
│   ├── PostreService.java           CRUD, borrado, reordenado
│   ├── ImagenStorageService.java    validación y guardado en disco
│   ├── PostreController.java        GET /api/postres  (público)
│   ├── AdminPostreController.java   /api/admin/postres (protegido)
│   └── dto/                         PostreRequest/Response, ReordenarRequest
├── config/
│   ├── SecurityConfig.java          reglas de acceso, CORS, BCrypt
│   ├── JwtAuthenticationFilter.java lee el Bearer token de cada petición
│   ├── WebConfig.java               sirve las imágenes en local
│   └── AdminSeeder.java             usuario admin del primer arranque
└── common/
    ├── GlobalExceptionHandler.java  @RestControllerAdvice
    ├── ApiError.java                el JSON de error
    └── ...Exception.java

src/main/resources/
├── application.yml                  toda la config vía variables de entorno
└── db/migration/V1__crear_tablas.sql

docs/
├── api.sh                           flujo completo con curl
└── bruno/                           colección de Bruno
```

### Decisiones que conviene conocer antes de tocar el código

- **Ocultar y borrar son cosas distintas.** `activo = false` (vía `PUT`) retira un postre de la
  carta conservándolo: temporada baja, y se recupera sin volver a teclearlo. `DELETE` borra de
  verdad, registro e imagen, y no tiene vuelta atrás. Tenerlos separados evita el equívoco de
  que «Borrar» en realidad no borrase nada.
- **`ddl-auto: validate`.** El esquema lo gobierna Flyway; Hibernate nunca toca el DDL. Si una
  entidad y el esquema se desalinean, el arranque falla en el despliegue en vez de romper una
  petición cualquiera más tarde.
- **`open-in-view: false`.** Las sesiones de JPA no se mantienen abiertas durante el renderizado
  de la respuesta; las consultas quedan acotadas a la capa de servicio.
- **Sin estado de sesión ni CSRF.** El token va en una cabecera, no en una cookie, así que no
  hay superficie CSRF que proteger. Por eso `csrf().disable()` es correcto aquí y no un atajo.
- **El token se revalida contra la base de datos en cada petición.** Un usuario desactivado deja
  de entrar de inmediato, sin esperar a que caduque su token.
