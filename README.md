# Trama

Sistema de conciliación documental (three-way matching: orden de compra,
remito y factura) usando Gemini API con JSON Schema estricto, Java Spring Boot
con `BigDecimal` y PostgreSQL.

Caso de estudio: **DisCor** (gestionado junto al estudio **Eje Z**).

---

## Arranque local (Issue #13)

### Prerrequisitos
- **Java 21 LTS**
- **Docker** y **Docker Compose**

### 1. Configurar variables de entorno
Copiá la plantilla `.env.example` a `.env` en la raíz del repositorio y completá al menos `DB_PASSWORD`:

```bash
cp .env.example .env
```

> Si ya tenés un PostgreSQL local ocupando el puerto `5432`, cambiá `DB_PORT=5433` en tu archivo `.env` (tanto Docker Compose como el backend toman ese puerto automáticamente).

### 2. Levantar PostgreSQL en Docker
Desde la raíz del repositorio:

```bash
docker compose up -d
docker compose ps
```

Esperá hasta ver el contenedor `trama-postgres` en estado **`healthy`**.

### 3. Ejecutar el backend (`backend/`)
- **Desde IntelliJ IDEA:** abrí el archivo `backend/pom.xml` como proyecto Maven, verificá que **Annotation Processing** esté habilitado para Lombok (*Settings → Build, Execution, Deployment → Compiler → Annotation Processors → Enable annotation processing*) y ejecutá `TramaApplication`.
- **Desde terminal:**
  - macOS / Linux / Git Bash:
    ```bash
    cd backend && ./mvnw spring-boot:run
    ```
  - Windows PowerShell:
    ```powershell
    cd backend; .\mvnw.cmd spring-boot:run
    ```

### 4. Verificar que la API está arriba
Abrí o consultá el endpoint de salud de Spring Boot Actuator:

```text
http://localhost:8080/actuator/health
```

Deberías recibir `{"status":"UP"}`.

### Privacidad y seguridad
> **Importante:** `.env` y `datasets/private/` están excluidos en `.gitignore` y **nunca deben commitearse** ni subirse al repositorio.
