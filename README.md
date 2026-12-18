# Motor Rental Manager

Aplicación móvil nativa para **Android** diseñada para reemplazar el control manual en hojas de Excel por un sistema profesional, rápido y confiable de alquiler de motocicletas por tiempo.

## Stack tecnológico

- **Lenguaje:** Kotlin (`2.4.21`)
- **UI:** Jetpack Compose + Material Design 3 (`Compose BOM 2026.12.00`)
- **Arquitectura:** Clean Architecture + MVVM + Modularización (15 módulos)
- **Estado y asincronía:** `StateFlow` + Kotlin Coroutines (`1.11.0`)
- **Navegación:** Navigation Compose type-safe (`2.10.2`) + Kotlin Serialization (`1.13.0`)
- **Inyección de dependencias:** Hilt (`2.61`) + KSP (`2.3.16`)
- **Persistencia offline-first:** Room (`2.8.5`) + DataStore Preferences (`1.3.0`)
- **Segundo plano:** WorkManager (`2.12.0`) para alertas de vencimiento
- **Imágenes:** Coil 3 (`3.6.3`)
- **Pruebas:** JUnit 4, Coroutines Test, MockK, Turbine y Compose UI Tests
- **Build:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`) + Gradle `9.3.1` + AGP `9.1.1`

## Estructura de módulos

```text
AppOfero/
├── app/                     # Entry point, Hilt root, NavHost adaptativo, WorkManager init
├── core/
│   ├── common/              # Pure Kotlin: TimeProvider, formateadores COP/tiempo, AppResult, AppLogger
│   ├── designsystem/        # Tema claro/oscuro, tipografía tabular, tokens y componentes base
│   ├── database/            # Room DB, entidades, DAOs, índice único parcial y tabla de logs
│   ├── navigation/          # Rutas @Serializable
│   ├── security/            # Validación/sanitización de entradas y guardia de desfase de reloj
│   └── ui/                  # Estados visuales, paleta de colores, Coil thumbnail y diálogo de devolución
├── domain/                  # Pure Kotlin: modelos, RentalPricingCalculator, repositorios y UseCases
├── data/                    # Repositorios Room transaccionales, DataStore, Worker y Hilt bindings
├── feature/
│   ├── dashboard/           # Panel principal en vivo, KPIs, alertas de vencimiento y tarjetas
│   ├── motorcycles/         # CRUD motos, carga rápida por lote, estados e historial por moto
│   ├── rentals/             # Inicio de alquiler, cronómetro circular y confirmación manual
│   ├── history/             # Historial finalizado con filtros por fecha, moto y búsqueda
│   ├── reports/             # Estadísticas día/semana/mes, gráficos Canvas y top motos
│   └── settings/            # Tema, redondeo, periodo de gracia, notificaciones y logs
└── testing/                 # Fakes determinísticos compartidos
```

## Reglas de negocio implementadas

Toda la fórmula reside en un único punto en `:domain` (`RentalPricingCalculator`):

- **Duración mínima:** 20 minutos (bloquea iniciar alquileres menores).
- **Precio mínimo:** `$10.000 COP`.
- **Minuto adicional:** `$500 COP`.
- **Fórmula:** `Total = 10.000 + (minutos adicionales × 500)`.
- **Políticas de redondeo configurables** (en *Ajustes*, persistidas en DataStore):
  - `CEIL_MINUTE`: cualquier segundo extra cuenta como 1 minuto adicional (por defecto).
  - `FLOOR_MINUTE`: solo minutos adicionales completos.
  - `HALF_UP_MINUTE`: ≥ 30 segundos redondea al minuto siguiente.
  - `GRACE_PERIOD_THEN_CEIL`: descuenta gracia configurable (`0..5 min`) y redondea arriba.
- **Control de tiempo por timestamps reales (`Instant`):** se persisten `startedAt`, `plannedEndAt` y `returnedAt`. Nunca se guarda un contador por segundo en Room, por lo que los alquileres sobreviven cierres de la app, reinicios y cruces de medianoche.
- **Vencimiento sin liberación automática:** cuando un alquiler llega a cero pasa a estado `VENCIDO`, muestra alerta visual y notificación (WorkManager), pero la motocicleta permanece `ALQUILADA` hasta pulsar manualmente **CONFIRMAR DEVOLUCIÓN**.
- **Sin datos personales de clientes:** no se solicita ni almacena información personal.
- **Integridad de datos:** transacciones Room (`withTransaction`) + índice único parcial SQLite (`WHERE status IN ('ACTIVE', 'OVERDUE')`) + `Mutex` contra dobles pulsaciones.
- **Ingresos reales:** los reportes y las ganancias del día únicamente contabilizan alquileres `COMPLETED`.

## Requisitos para compilar

- **JDK:** 25 (recomendado **Eclipse Adoptium Temurin 25.0.4+**, evita un crash C2 JIT observado en JBR 25.0.2).
- **Android SDK:** `compileSdk 37`, `targetSdk 36`, `minSdk 26`.
- Configura `local.properties` con la ruta de tu Android SDK (`sdk.dir=...`).

## Comandos de compilación y pruebas

```powershell
# Ejecutar pruebas unitarias de dominio (reglas de negocio y tarifas)
.\gradlew.bat :domain:test

# Compilar APK de prueba (debug)
.\gradlew.bat :app:assembleDebug

# Compilar APK de pruebas de interfaz Compose
.\gradlew.bat :app:assembleDebugAndroidTest

# Ejecutar pruebas UI en dispositivo/emulador conectado
.\gradlew.bat :app:connectedDebugAndroidTest

# Compilar APK release (R8 habilitado)
.\gradlew.bat :app:assembleRelease

# Generar Android App Bundle (.aab)
.\gradlew.bat :app:bundleRelease
```

## Ubicación de artefactos generados

- **APK Debug:** `app/build/outputs/apk/debug/app-debug.apk`
- **APK Release (R8):** `app/build/outputs/apk/release/app-release.apk`
- **APK AndroidTest:** `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`
- **AAB Release:** `app/build/outputs/bundle/release/app-release.aab`

> **Nota de firma:** Para publicar en Google Play Store, reemplaza `signingConfigs.getByName("debug")` en `app/build.gradle.kts` por tu keystore de producción.

## Migración rápida desde Excel

1. Abre la pestaña **Flota**.
2. Pulsa **Por lote** para registrar rápidamente tu cantidad actual de motocicletas (por ejemplo 6, 15 o 55 motos), o **Registrar moto** para especificar color, referencia, marca, modelo, placa o imagen individual.
3. Desde el **Panel**, pulsa **INICIAR ALQUILER** (o **Alquilar** en una tarjeta disponible).
