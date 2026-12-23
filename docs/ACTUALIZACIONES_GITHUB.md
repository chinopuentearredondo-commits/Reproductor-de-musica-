# Actualizaciones sin desinstalar y firma Release en GitHub

Para que **Music 3000** se actualice siempre **encima** de la versión instalada (conservando tus listas, ajustes y ecualizador) y para reducir al máximo las alertas de **Google Play Protect**, todas las compilaciones de GitHub Actions deben firmarse con **tu propia llave permanente Release**.

## 1. Generar tu llave permanente (solo una vez)

En una terminal con Java instalado, ejecuta:

```bash
keytool -genkeypair -v -storetype PKCS12 \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

> Guarda `my-upload-key.jks` y tus contraseñas en un lugar seguro. **Nunca subas el archivo `.jks` a GitHub.**

## 2. Convertir la llave a Base64

- **Linux / macOS**:
  ```bash
  base64 -w 0 my-upload-key.jks > key.b64
  ```
- **Windows (PowerShell)**:
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Content key.b64
  ```

## 3. Agregar los 3 Secrets en GitHub

En tu repositorio abre **Settings → Secrets and variables → Actions → New repository secret** y crea:

| Nombre del Secret | Valor |
| --- | --- |
| `UPLOAD_KEYSTORE_BASE64` | Contenido completo de `key.b64` |
| `STORE_PASSWORD` | Contraseña del almacén de llaves |
| `KEY_PASSWORD` | Contraseña del alias `upload` |

A partir de ese momento, cada compilación en **GitHub Actions**:
- Compila **`assembleRelease`** (`debuggable=false`, sin módulo de depuración de App Check).
- Incrementa `versionCode` automáticamente (`17 + número de ejecución`).
- Publica un Release versionado (`v17.<n>`) con su huella **SHA-256** para que el avisador dentro de **Ajustes → Actualizaciones** lo detecte automáticamente.

## 4. Nota sobre la migración única

- Si antes instalaste un APK antiguo firmado con la llave aleatoria anterior, Android te pedirá **desinstalar una sola vez** antes de instalar el primer APK con tu llave fija.
- Desde entonces, **todas las versiones siguientes se actualizan encima sin perder tus datos**.
- Mientras aún no configures los 3 Secrets anteriores, GitHub Actions usa la llave fija `debug.keystore.base64` del repositorio (nunca una aleatoria) para que la firma no vuelva a cambiar.

## 5. Si Releases sigue mostrando el APK antiguo

1. **Sincroniza los cambios con GitHub**: los cambios hechos en AI Studio deben enviarse (Push/Sync) a la rama `main` o `master` de tu repositorio para que Actions se ejecute.
2. **Verifica los permisos de Actions**: en GitHub ve a **Settings → Actions → General → Workflow permissions**, activa **Read and write permissions** y pulsa **Save**.
3. **Ejecuta la compilación si hace falta**: abre la pestaña **Actions → Compilar APK de Music 3000 → Run workflow**.
4. **Enlaces actualizados automáticamente**:
   - **Última versión etiquetada** (`v<n>.<run>`, usada por **Ajustes → Actualizaciones**): `/releases/latest`
   - **Enlace directo fijo**: `/releases/download/latest/Music-3000.apk`

