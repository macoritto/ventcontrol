# Web comercial · catálogo conectado al sistema ventcontrol

Una web de catálogo (productos, fotos, precios, disponibilidad, pedido por WhatsApp) que se alimenta sola de la base del
sistema del local, **sin abrir esa base a internet**.

```
   LOCAL (la PC del sistema)                                NUBE (un servidor chico)
 ┌────────────────────────────┐                      ┌───────────────────────────────────┐
 │ ventcontrol + PostgreSQL   │                      │  Caddy (HTTPS)                    │
 │   vista public.producto_web│                      │    ├─ sitio  (Next.js)  ──┐       │
 │   tabla producto_imagen    │   HTTPS (sale solo   │    └─ /imagenes, /api/sync│       │
 │            ▲               │   desde el local)    │            API (Spring Boot)      │
 │  sincronizador (Java 8) ───┼─────────────────────►│            Postgres propio de     │
 │  cada 15 min               │                      │            la web (solo catálogo) │
 └────────────────────────────┘                      └───────────────────────────────────┘
```

* El **sincronizador** lee solo `producto_web` (productos activos y marcados "publicar en web", sin costos) y las fotos, y
  manda únicamente lo que cambió. Si el local se apaga o pierde internet, la web sigue mostrando el último catálogo.
* La base de la nube **no tiene** costos, clientes, ventas ni usuarios. Si se pierde el servidor, se levanta otro y el
  sincronizador vuelve a cargar todo: no hace falta hacer backups de esa base.
* Lo que se da de baja o se despublica en el sistema desaparece de la web en la siguiente sincronización.

## Carpetas

| Carpeta | Qué es |
|---|---|
| `api/` | API en Spring Boot (Java 21): catálogo, fotos y entrada protegida del sincronizador |
| `web/` | Sitio en Next.js (React): portada, listado con filtros, ficha, sitemap, SEO |
| `sync/` | Sincronizador del local (Java 8, corre donde está el sistema). `dist/ventcontrol-sync.jar` ya está armado |
| `deploy/` | `docker-compose.yml`, `Caddyfile` y `.env.example` para el servidor |

## Puesta en marcha

### 1. Dejar lista la base del local
1. Compilar y abrir el sistema actualizado (Clean & Build) en cada PC una vez: crea la tabla de fotos y deja `producto_web`
   con la columna `imagen_hash`.
2. Crear el usuario de solo lectura: editar `sync/sql/rol_lectura_web.sql` (nombre de la base y una clave) y correrlo en la
   base del sistema con el usuario administrador de Postgres.

### 2. Servidor en la nube
Hace falta un VPS Linux chico (1 GB de RAM alcanza para un catálogo de miles de productos; mejor 2 GB para compilar) y un
dominio con el DNS apuntando a su IP.

```bash
# Docker (una vez)
curl -fsSL https://get.docker.com | sh

# subir esta carpeta al servidor (git clone, scp, etc.) y, dentro de ella:
cd deploy
cp .env.example .env
nano .env                     # dominio, claves y datos del negocio
#   claves:  openssl rand -hex 24   (una para DB_PASSWORD y otra para SYNC_API_KEY)
docker compose up -d --build  # la primera vez tarda unos minutos
docker compose ps             # los 4 servicios deben figurar "running"
```

Abrir en el firewall solo los puertos **80 y 443**. La base y la API no se publican hacia afuera. El certificado HTTPS se
pide solo la primera vez que alguien entra al dominio.

### 3. Sincronizador en el local
1. Copiar `sync/dist/ventcontrol-sync.jar`, `sync/sync.properties.example` e `iniciar-sync.bat` a una carpeta de la PC
   donde está la base (por ejemplo `C:\ventcontrol-sync\`).
2. Renombrar `sync.properties.example` a `sync.properties` y completar: base local (usuario `web_sync`), la dirección de la
   web y `api.clave` (la misma `SYNC_API_KEY` del `.env` del servidor).
3. Probar una vez: `java -jar ventcontrol-sync.jar --una-vez`. Debe terminar con una línea "Listo: N productos…".
4. Dejarlo corriendo: doble clic en `iniciar-sync.bat`. Para que arranque solo con Windows: Programador de tareas →
   *Crear tarea básica* → desencadenador "Al iniciar el equipo" → acción: ejecutar `iniciar-sync.bat`.

Lo que hizo cada vuelta queda en `sync.log`. Necesita Java 8 o más nuevo (el mismo del sistema).

### 4. Qué se ve en la web
* Los datos del negocio (nombre, WhatsApp, dirección, horario) se cambian en `deploy/.env` y se aplican con
  `docker compose up -d` (no hace falta volver a compilar).
* Un producto aparece si en el sistema está **activo** y con **publicar en web** en SÍ. Sin foto muestra un recuadro "Sin foto".
* El stock exacto no se publica: se muestra "Disponible" o "Agotado".
* "Pedir por WhatsApp" abre el chat con el producto, el precio y el enlace ya escritos.

## Probarla en tu propia PC (Windows)
Sirve para ver todo funcionando con tus productos reales antes de contratar el servidor.

1. Instalar **Docker Desktop** (docker.com) y reiniciar la PC si lo pide. Dejarlo abierto.
2. En la carpeta `deploy`: copiar `.env.example` como `.env` y abrirlo con el Bloc de notas. Comentar con `#` la línea
   `DOMINIO=www.tu-dominio.com` y quitar el `#` de `DOMINIO=http://localhost` y `SITE_URL=http://localhost`. Completar
   `DB_PASSWORD` y `SYNC_API_KEY` con cualquier texto (la clave del sincronizador, de 20 caracteres o más), y el nombre y
   el WhatsApp del negocio.
3. Abrir PowerShell en esa carpeta (Shift + clic derecho → "Abrir ventana de PowerShell aquí") y correr
   `docker compose up -d --build`. La primera vez tarda varios minutos.
4. Configurar el sincronizador como en el paso 3 de arriba, pero con `api.url=http://localhost` y la misma clave, y correr
   `java -jar ventcontrol-sync.jar --una-vez`.
5. Abrir **http://localhost** en el navegador.

Para apagarlo: `docker compose down`. Si el puerto 80 está ocupado por otro programa, Docker lo avisa al arrancar.

## Desarrollo en tu PC (sin servidor)
* **Web:** `cd web && npm install && npm run dev` (necesita Node 22). Variables en `web/.env.example`.
* **API:** `cd api && mvn spring-boot:run` con una base Postgres local (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `SYNC_API_KEY`).
* **Solo para pruebas:** `api/dev/ServidorPrueba.java` expone las mismas rutas sin Spring, sobre el mismo código de acceso a datos (necesita Jackson y el driver de Postgres en el classpath). No se despliega.

## Seguridad
* La clave del sincronizador se compara en tiempo constante; sin `SYNC_API_KEY` de 20+ caracteres la entrada queda cerrada.
* El usuario `web_sync` solo puede leer `producto_web` y `producto_imagen`. Probado: no puede leer `producto` ni escribir.
* La API pública es de solo lectura y no recibe datos de visitantes. Todo el HTML viene escapado por React.

## Si algo falla
| Síntoma | Qué mirar |
|---|---|
| `La API respondió 401` | `api.clave` distinta de `SYNC_API_KEY` |
| `La API respondió 503` | el servidor no tiene `SYNC_API_KEY` (o tiene menos de 20 caracteres) |
| `La vista producto_web no devolvió productos` | no hay productos activos con "publicar en web"; el sincronizador no toca la web para no vaciarla por error |
| `no tiene imagen_hash` | abrir una vez el sistema actualizado para que cree la columna |
| La web dice "No pudimos cargar el catálogo" | `docker compose logs api` |
| Cambié un precio y no se ve | esperar el intervalo del sincronizador (15 min) y un minuto de caché del sitio |

## Estado de las pruebas
Probado de punta a punta: sincronizador contra base Postgres real (alta, cambios de precio, bajas, reactivaciones, fotos,
clave incorrecta, vista vacía), acceso a datos de la API sobre Postgres, y el sitio completo (portada, filtros, ficha,
sitemap, versión celular). **La capa Spring Boot (`pom.xml` y los controladores, ~200 líneas) y los archivos de Docker
no pudieron compilarse en el entorno donde se escribieron** (sin acceso a los repositorios de Maven); se escribieron
sobre el mismo código de acceso a datos ya probado. Si `docker compose up --build` marca algún error de compilación o
de versión, es lo primero a revisar.
