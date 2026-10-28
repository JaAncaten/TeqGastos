# TeqGastos — prototipo Android Kotlin

Proyecto fuente para **Android Studio**, creado a partir del caso DSY1105 y la documentación funcional TeqGastos v1.0. **No es un producto listo para producción**, y no se ha compilado un APK en este entorno.

## Requisitos
- Android Studio compatible con Android Gradle Plugin 8.7.3.
- JDK 17, SDK Platform 35 y conexión a Internet para descargar dependencias.
- Kotlin 2.0.21 y Jetpack Compose.

## Apertura
1. Descomprimir el ZIP en una carpeta.
2. En Android Studio usar **Open** y seleccionar la carpeta `TeqGastos_Android_v1` (donde está `settings.gradle.kts`).
3. Si Android Studio solicita configurar Gradle, seleccionar una instalación local compatible o generar el Gradle Wrapper. **El ZIP no contiene `gradle-wrapper.jar` porque no estaba disponible en el entorno de generación.**
4. Sincronizar Gradle, instalar SDK 35 si se solicita y ejecutar en un dispositivo/emulador Android 8.0+.
5. Si el IDE ofrece actualizar automáticamente dependencias, revisar la compatibilidad antes de hacerlo.

## Funcionalidades implementadas (demostración local)
- Selección de perfil de **técnico, jefatura y Finanzas** (sin autenticación real).
- Crear rendición con centro de costo de ejemplo, añadir varios gastos y registrar monto/fecha/proveedor/categoría/medio de pago.
- Fotografiar boletas mediante la cámara y guardarlas en el espacio privado de la app usando `FileProvider`.
- Persistencia local de rendiciones, gastos, estados, pagos y auditoría mediante SQLiteOpenHelper.
- Validaciones básicas de monto, campos, respaldo requerido para enviar y duplicados por ruta / identificador de importación.
- Envío **pendiente** cuando no hay backend. Botón separado para **simular** la recepción en servidor; no equivale a sincronización real.
- Aprobar, observar o rechazar rendiciones en el recorrido local (sin servicio remoto ni control de conflictos multiusuario).
- Aprobación final, registro de un pago efectuado fuera de la app y exportación CSV ilustrativa.
- Importación CSV ilustrativa de datos TeqRuta (no es contrato real): `id_linea,categoria,monto,proveedor,fecha`.
- Conversión numérica con tasa ingresada manualmente **solo de demostración** (no consulta fuente pública).

## Qué falta para satisfacer íntegramente el caso
1. Backend multiusuario y autenticación segura real; autorización en servidor por rol y jerarquía.
2. Sincronización **automática y segura** al recuperar conectividad, incluyendo fotos, reintentos idempotentes, versiones y resolución de conflictos.
3. Consulta real de fuente pública de UF/divisas, cacheado de tasas, fecha de referencia y redondeo acordado.
4. Contrato de integración TeqRuta confirmado (API o archivo), identidad de viajes y actualización de importaciones.
5. Archivo de exportación validado con las columnas y códigos reales del ERP.
6. Parámetros empresariales de topes, plazos, centros autorizados, respaldo, devolución y reembolso.
7. Detección robusta de comprobantes duplicados a nivel servidor (no solo misma ruta de archivo).
8. Protección integral de comprobantes, políticas de conservación y controles de privacidad para producción.
9. Pruebas instrumentadas, accesibilidad, migraciones, pruebas multiusuario y validación con rúbrica.

## Aclaraciones de seguridad
**Los perfiles son cuentas de ejemplo y no constituyen autenticación.** Los registros se guardan en una base SQLite local; no se deben ingresar comprobantes ni datos personales reales en esta demostración. No ejecutar pagos ni alegar integración real del ERP. La aplicación no contiene credenciales de servicios externos.

## Datos de muestra
- Técnico A (tec1), Técnico B (tec2), Jefatura (jef1), Finanzas (fin1)
- Centro de costo de ejemplo CC-001
- Los valores no representan políticas empresariales.

## Recorrido de prueba
1. Ingresar con Técnico A y crear una rendición.
2. Agregar uno o más gastos y fotografiar sus comprobantes.
3. Enviar la rendición. Queda `ENVIO_PENDIENTE`, sin afirmar que fue recibida.
4. Usar el control **Simular recepción en servidor**.
5. Cambiar a Jefatura y aprobar la rendición.
6. Cambiar a Finanzas y registrar aprobación final.
7. Registrar un pago ya realizado (si corresponde); exportar CSV ilustrativo.
8. Consultar Auditoría para observar el registro local de acciones.

## Alcance del código
`app/src/main/java/cl/duoc/teqgastos/Models.kt`, `Database.kt`, `MainActivity.kt`.
La documentación final fuente se incluye en `docs/`.
