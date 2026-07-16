# Desplegable de detalle del postre (carta pública)

**Fecha:** 2026-07-17
**Fichero afectado:** `frontend/index.html` (carta pública). Nada más: sin cambios en el backend
ni en el panel de administración.

## Problema

La carta muestra cada postre en una tarjeta con la foto a 84×84 px y la descripción a 12,5 px.
Un cliente que quiere ver bien el postre no puede: la foto es diminuta y el texto, pequeño.

No es una molestia menor. El `<meta viewport>` de la página lleva `user-scalable=no`, así que el
zoom con los dedos está desactivado. **Hoy no existe ninguna forma de ampliar la foto.**

## Solución

Al pulsar una tarjeta se despliega desde abajo una hoja (bottom sheet) con la foto grande, el
nombre, el precio, la descripción legible y los alérgenos.

## Decisiones acordadas

| Decisión | Elegido | Motivo |
|---|---|---|
| Postres sin foto | Abren igual, con el icono de «Sin fotografía» | Toda tarjeta responde igual: interacción predecible |
| Indicador de pulsable | Ninguno; sólo el efecto al pulsar | Preferencia del cliente: tarjeta limpia |
| Cierre | Arrastrar abajo + tocar fondo + Esc + botón Atrás | Es lo que se espera de algo que sube desde abajo |
| Implementación | `<dialog>` nativo + `history.pushState` | Ver más abajo |

## Arquitectura

Un único `<dialog id="hoja">` al final del `<body>`, reutilizado para todos los postres (no uno
por postre). Al pulsar una tarjeta se rellena con los datos de ese postre y se abre.

**Sin llamadas nuevas a la API.** Los datos ya están en memoria: `cargar()` guarda la respuesta
de `GET /api/postres` en el array `postres`, y la hoja lee de ahí por `id`.

### Por qué `<dialog>` y no un `div`

`<dialog>` + `showModal()` resuelve de serie lo que es fácil hacer mal a mano: fondo oscurecido
(`::backdrop`), cierre con Esc, foco atrapado dentro de la hoja y fondo inerte para lectores de
pantalla. Lo único que no cubre es el botón Atrás de Android, que se resuelve con una entrada en
el historial.

### Botón Atrás

- Al abrir: `history.pushState({hoja: id}, '')`.
- `popstate` → cerrar la hoja.
- Cerrar desde la interfaz (arrastre, fondo, Esc) → `history.back()`, que dispara `popstate`.

Así el único camino de cierre es `popstate`, y el botón Atrás cierra la hoja en vez de sacar al
cliente de la carta.

## Estructura de la hoja

De arriba abajo: asa de arrastre · foto grande (o placeholder) · nombre + precio ·
descripción · alérgenos.

Reutiliza las variables y fuentes que ya existen: Oswald para nombre y precio, Montserrat para
la descripción, y las mismas píldoras de alérgeno de la tarjeta.

- **Ancho:** limitado a `max-width: 480px` y centrado, como hace `.sprinkles`. El `<body>` está
  acotado a 480 px; sin esto, en un portátil la hoja se abriría a lo ancho de toda la ventana,
  despegada de la carta.
- **Alto:** el contenido manda, con tope de `85vh`. Si se pasa, la hoja hace scroll por dentro.
- **Descripción:** ~15 px (frente a los 12,5 de la tarjeta).

## Comportamiento

- **Abrir:** `translateY(100%)` → `0`, con la curva `cubic-bezier(0.2, 0.8, 0.3, 1)` que ya usa
  `@keyframes rise`, para que se sienta parte de la misma carta.
- **Arrastrar:** el asa sigue al dedo. Al soltar, cierra si se ha bajado más de ⅓ de la altura
  de la hoja **o** si el gesto fue rápido (velocidad > 0,5 px/ms); si no, vuelve a su sitio.
  Sólo se arrastra hacia abajo: hacia arriba no se mueve.
- **Fondo bloqueado:** mientras la hoja está abierta, el `<body>` no hace scroll.

## Casos límite

- **Imagen rota.** La carta ya sustituye la imagen por el placeholder con un `onerror`. La hoja
  hace lo mismo: si la foto falla, se ve el icono, no un hueco roto.
- **`prefers-reduced-motion`.** Sin deslizamiento: la hoja aparece y desaparece sin animación.
- **Texto de la base de datos.** Sigue pasando por `esc()`, el mismo escapado que ya se aplica
  al pintar las tarjetas.
- **Postre sin descripción.** `descripcion` admite null: si no hay, no se pinta el párrafo (no
  se deja un hueco vacío).
- **Navegador sin `<dialog>`.** Irrelevante en la práctica (soporte universal desde 2022), pero
  si `showModal` no existe, la tarjeta simplemente no responde: la carta se sigue leyendo.

## Verificación

No hay infraestructura de tests de frontend en el proyecto. La comprobación es manual, en el
navegador y con el móvil:

1. Pulsar un postre con foto → abre con la foto grande.
2. Pulsar el Coulant (sin foto) → abre con el icono de «Sin fotografía».
3. Arrastrar poco → vuelve a su sitio. Arrastrar hasta abajo → cierra.
4. Tocar el fondo → cierra. Esc → cierra. Botón Atrás → cierra sin salir de la carta.
5. Con la hoja abierta, el fondo no hace scroll.
6. En escritorio, la hoja queda dentro de la columna de 480 px.

## Fuera de alcance

Galería de varias fotos por postre, zoom con pinza dentro de la hoja, y compartir el postre por
enlace. Ninguno se ha pedido.
