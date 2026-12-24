# Guía rápida: Secrets de Release y Actualizaciones en GitHub

Si **GitHub Actions** mostró este error (como en la ejecución **#29**):

> `No se encontró debug.keystore.base64 y faltan los Secrets de Release`

es porque aún faltan las **3 claves de firma** en tu repositorio. Agregarlas te da **dos ventajas grandes**:

1. **Todas las actualizaciones se instalan encima** sin desinstalar ni perder listas, ecualizador o ajustes.
2. GitHub compila el APK en modo **Release** (`debuggable=false`), que en Android se ejecuta **mucho más fluido** y reduce alertas de Google Play Protect.

---

## Opción A — Desde tu celular Android (con Termux, 3 minutos)

Instala **Termux** desde F-Droid o GitHub oficial, ábrelo y pega estos comandos uno por uno:

```bash
pkg update && pkg install openjdk-17 coreutils -y
```

1. **Crea tu llave permanente** (usa una contraseña fácil de recordar y **guárdala**):
```bash
keytool -genkeypair -v -storetype PKCS12 \
  -keystore ~/my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```
*(Cuando pregunte nombre/ciudad/etc., puedes pulsar Enter o poner tus datos; al final escribe `si` / `yes`.)*

2. **Convierte la llave a texto Base64** en una sola línea:
```bash
base64 -w 0 ~/my-upload-key.jks > ~/key.b64
```

3. **Guarda una copia de seguridad** de `my-upload-key.jks` (por ejemplo en tu carpeta de Descargas o Google Drive privado):
```bash
cp ~/my-upload-key.jks /sdcard/Download/my-upload-key-respaldo.jks
```

4. **Copia el texto de `key.b64`** (o muéstralo para copiar):
```bash
cat ~/key.b64
```
*(Si usas `termux-api`, puedes usar `termux-clipboard-set < ~/key.b64` para copiarlo al portapapeles de una vez.)*

---

## Opción B — Desde PC (Windows, macOS o Linux)

### 1. Generar la llave permanente (solo una vez)

```bash
keytool -genkeypair -v -storetype PKCS12 \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

> **Muy importante:** guarda `my-upload-key.jks` y tus contraseñas en un lugar seguro y privado. **Nunca subas el archivo `.jks` al repositorio de GitHub.**

### 2. Convertir la llave a Base64

- **Linux / macOS**:
  ```bash
  base64 -w 0 my-upload-key.jks > key.b64
  ```
- **Windows (PowerShell)**:
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Content -NoNewline key.b64
  ```

---

## Paso final — Agregar los 3 Secrets en GitHub

En tu navegador (celular o PC), abre tu repositorio:
`chinopuentearredondo-commits/Reproductor-de-musica-`

Ve a **Settings → Secrets and variables → Actions → New repository secret** y crea exactamente estos **3**:

| Nombre exacto del Secret | Qué pegar en el valor |
| --- | --- |
| `UPLOAD_KEYSTORE_BASE64` | Todo el contenido de `key.b64` (sin comillas) |
| `STORE_PASSWORD` | La contraseña que elegiste para `my-upload-key.jks` |
| `KEY_PASSWORD` | La contraseña del alias `upload` (normalmente la misma que `STORE_PASSWORD` en PKCS12) |

---

## Volver a compilar el APK

1. Abre la pestaña **Actions** de tu repositorio.
2. Selecciona la ejecución **#29** (o la más reciente) y pulsa **Re-run all jobs** (o **Compilar APK de Music 3000 → Run workflow**).
3. Espera a que termine en verde: GitHub publicará automáticamente:
   - **Última versión etiquetada** (`v24.<n>`, detectada por **Ajustes → Actualizaciones**): `/releases/latest`
   - **Enlace directo fijo**: `/releases/download/latest/Music-3000.apk`

---

## Solución rápida de problemas

- **Error: "UPLOAD_KEYSTORE_BASE64 no es un texto Base64 válido"**: vuelve a copiar el contenido completo de `key.b64` asegurándote de no incluir espacios, comillas ni el comando.
- **Error: "No se pudo abrir my-upload-key.jks"**: revisa que `STORE_PASSWORD` coincida exactamente con la contraseña que escribiste al crear la llave.
- **Error: "falta el alias 'upload'"**: la llave debe crearse con `-alias upload`.
- **No aparece la ejecución nueva en Actions**: recuerda sincronizar/enviar los cambios a la rama `main` y activar **Settings → Actions → General → Workflow permissions → Read and write permissions**.
- **Primera vez cambiando de firma**: si ya tenías instalado un APK antiguo firmado con otra llave, Android te pedirá **desinstalar una sola vez** antes de instalar el primer APK Release. Desde ese momento todas las versiones siguientes se instalarán encima conservando tus datos.
