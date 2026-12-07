# Skins PAD integrado

React consulta el gateway en el puerto 8090. Usuario usa el 8087, inventario el 8092, catálogo el 8081, carrito el 8083, pago el 8084, calificación el 8089, ticket el 8085 y reporte el 8086.

## Probar en Windows

Requisitos: Java 17, Maven 3.9, Node.js y npm.

1. Abre la carpeta `skins-pad/skins-pad-backend` del repositorio.
2. Dentro de la carpeta del backend, abre PowerShell y ejecuta:

   ```powershell
   .\iniciar-servicios.ps1 -Demo
   ```

   Espera el mensaje de arranque de los servicios. El modo demo usa H2 en disco. Conserva las cuentas, carritos y pagos tras reiniciar.
3. En otra terminal, dentro de la carpeta del frontend:

   ```powershell
   npm ci
   npm run dev
   ```
4. Abre http://localhost:5173. Ingresa con una de las cuentas de la tabla. Para probar una compra con saldo, el comprador de ejemplo tiene $12.500 iniciales. La comisión es el 5% truncado al peso.

| Cuenta | Usuario | Contraseña |
|---|---|---|
| Cliente con saldo | penquista_gamer | Demo1234! |
| Administrador | admin | Admin1234! |
| Cliente con inventario | PenquistaSkins | Demo1234! |

## Ejecutar con MySQL

Las bases requeridas se enumeran en `crear-bases.sql`. Configura las variables `*_DB_PASSWORD` para los prefijos `USUARIO`, `INVENTARIO`, `CATALOGO`, `CARRITO`, `PAGO`, `CALIFICACION`, `TICKET` y `REPORTE` en el entorno desde el que arranques los servicios. Si usas otro usuario, configura también las correspondientes variables `*_DB_USERNAME`.

Para arrancar desde las clases `Application`, abre `skins-pad-backend` como proyecto Maven y recarga sus proyectos desde el IDE. El `pom.xml` agrupa los servicios y las bibliotecas `seguridad` y `datos-prueba`. Inicia usuario → inventario → catálogo → carrito → pago → calificación → ticket → reporte → gateway. Si importas cada servicio como un proyecto Maven independiente, instala las bibliotecas con `mvn -pl "seguridad,datos-prueba" install` desde el backend.

## Inventario de demostración

Las skins de ejemplo se cargan automáticamente en los inventarios de sus propietarios. El registro solicita un enlace al perfil de Steam como dato de la cuenta. La demostración usa los inventarios locales y registra la entrega y la recepción dentro de Skins PAD.

## Datos históricos de prueba

Los servicios precargan el historial automáticamente al arrancar en localhost con la configuración habitual de MySQL o con el perfil demo de H2. La carga también completa bases locales existentes. Si un servicio depende de otro que todavía está arrancando, vuelve a intentar la carga. Las fechas se fijan en la primera carga y se conservan al reiniciar.

Se incluyen 36 compras completadas distribuidas a lo largo de unos siete meses y siete operaciones en otros estados. Los ejemplos tienen pagos de varios métodos, movimientos de billetera, retiros, reseñas, tickets y reportes vinculados con cuentas y operaciones de prueba.

El catálogo incluye 27 publicaciones adicionales de prueba, con tres modelos por cada uno de los nueve tipos de ítem. Las cinco cuentas reciben además cinco skins nuevas por cuenta en **Mi inventario CS2** para probar la publicación. Las skins nuevas se agregan al volver a iniciar inventario y catálogo con las bases existentes.

| Usuario | Qué se puede revisar |
|---|---|
| `hist_camila` | Compras, ventas, dos skins en el carrito, retiros y una operación en disputa |
| `hist_diego` | Historial de ventas y compras, vendedor de confianza, retiros y skins para republicar |
| `hist_valentina` | Ventas, compras, reseñas y una publicación rechazada |
| `hist_lucas` | Compras, una skin recibida por el personal y un reembolso |
| `hist_sofia` | Compras, una entrega por confirmar y reportes |

Las cinco cuentas usan `Demo1234!`. Desde **Mi inventario CS2**, selecciona una AWP | Asiimov publicable y consulta sus precios a 7, 30 o 90 días. Desde **Gestión web → Usuarios → Historial**, busca `hist_diego` para probar los filtros de compras y ventas. En **Estadísticas**, elige un período de 90 días con comparación para ver actividad de ambos períodos.

Para desactivar esta precarga en un entorno local, configura `SKINSPAD_DATOS_HISTORICOS=false` para sus servicios. El interruptor controla la carga al arrancar.

## Qué pasa en una compra

- El cliente inicia sesión. React conserva el token y obtiene los datos de la cuenta del microservicio usuario.
- Las skins publicadas desde el inventario aparecen de inmediato en el catálogo. Administración puede revisarlas y retirar una publicación no apta indicando el motivo.
- Los clientes pueden publicar desde el primer día. La cuenta obtiene la verificación al sumar diez compras y ventas completadas. Cada pago cuenta una vez por participante, incluso cuando incluye varias skins. La actividad simulada y las operaciones pendientes, canceladas o reembolsadas quedan fuera del recuento.
- El carrito pertenece al usuario. Cada publicación representa una skin única y admite una unidad.
- Al pagar se envían IDs de productos y método. El backend cotiza con los precios del catálogo y guarda el pago. Valida disponibilidad y toma las skins al confirmar la operación. Una solicitud repetida conserva el pago existente.
- El carrito y la compra directa permiten elegir el saldo de la billetera o una tarjeta de débito o crédito simulada. La tarjeta está disponible cuando el servicio de pago escucha en localhost y permite probar la custodia con importes ficticios. Configura `PAGO_TARJETA_SIMULADA=false` para ofrecer el pago con saldo como único medio.
- El saldo del comprador queda retenido cuando paga. En Gestión de Pagos → Operaciones de custodia, el personal marca la skin como recibida. La skin queda en custodia y sale del inventario visible del vendedor.
- El vendedor marca la entrega desde Mis ventas. La plataforma abona el precio a su billetera y transfiere la skin al inventario del comprador. El comprador confirma en Mis compras y puede calificar al vendedor desde ese momento. El historial de precios cuenta las compras completadas.
- Si el vendedor rechaza la compra o vence el plazo antes de que el personal reciba la skin, la plataforma devuelve el saldo retenido y libera la publicación. Una disputa resuelta a favor del comprador durante la custodia devuelve la skin al vendedor y el saldo al comprador. Tras la entrega al comprador, los problemas se reportan desde la operación.
- En Mis compras puedes seguir el pago y la entrega de cada skin. El campo original `pedidoId` se conserva como referencia de pago. El sitio excluye la gestión de pedidos y la mensajería.

Los antiguos datos del navegador se ignoran. Las bases locales anteriores no se migran al servidor. Ante una interrupción entre dos microservicios durante un débito se debe revisar el pago antes de repetirlo. La aplicación está preparada para una instancia local por servicio y pruebas académicas.

## Verificación

En el frontend, ejecuta `npm run typecheck`, `npm run build` y `node --test tests/*.test.cjs`.

En el backend, ejecuta `mvn test` desde la carpeta `skins-pad-backend`. Para comprobar el inicio de sesión, la renovación y una compra con saldo en bases H2 aisladas, ejecuta `mvn -Pdemo package` y luego `node scripts/probar-jwt.mjs` desde esa misma carpeta.

## Configurar los correos de la entrega

El servicio usuario conserva los comprobantes de registro y compra en su base de datos. Cada minuto intenta entregar los pendientes por SMTP. Para una demostración local se puede usar un servidor de pruebas en localhost, puerto 1025, y revisar su bandeja. Para un proveedor de correo configura SMTP_HOST, SMTP_PORT, SMTP_FROM, SMTP_USER, SMTP_PASSWORD, SMTP_AUTH y SMTP_STARTTLS en el entorno de usuario antes de iniciar los servicios.

## Probar el circuito de venta

1. Con una cuenta cliente, selecciona una skin en Mi inventario y publícala. Comprueba que aparece en el catálogo.
2. Con otra cuenta, compra la skin con saldo. Las skins precargadas siguen ese mismo flujo.
3. Con la cuenta de administración, entra a Gestión de Pagos → Operaciones de custodia y pulsa **Marcar skin recibida**. Comprueba que salió del inventario del vendedor.
4. En Mis ventas, el vendedor pulsa **Marcar como entregada**. Comprueba el abono en Billetera y retiros y la skin en el inventario del comprador. En Mis compras, el comprador pulsa **Confirmar recepción** y puede calificar al vendedor.
5. En Gestión web, Administración puede revisar si una publicación activa es apta. En Gestión de pagos puede consultar el historial e intervenir en disputas.

El frontend utiliza los roles cliente y administrador. El servicio usuario lee cuentas anteriores con rol comprador o vendedor como clientes. Los saldos históricos se conservan; los abonos por venta se generan al liquidar compras con esta versión.
