# Configurar el envío de emails de CineClick

El backend manda un PDF con las entradas y el comprobante después de cada pago aprobado, el enlace para recuperar la contraseña y los mails del cambio de email de Mi cuenta. Usa la API HTTPS de [Brevo](https://www.brevo.com), no SMTP, porque algunos hostings gratuitos bloquean los puertos SMTP.

Es opcional: sin configurar, la app funciona igual y no se envía nada.

## 1. Preparar Brevo

1. Creá una cuenta en el plan gratuito (300 mails por día).
2. Agregá un remitente en la sección de remitentes y dominios. Brevo manda un código a esa dirección para verificarla. No hace falta un dominio propio: si el remitente es de Gmail u otro servicio gratuito, Brevo lo reemplaza por una dirección suya al enviar.
3. Generá una clave de API (no la clave SMTP).
4. En Seguridad, Authorized IPs, revisá que no esté activo el bloqueo de IP desconocidas: los hostings gratuitos suelen cambiar de IP.

## 2. Configurar las variables de entorno

| Variable | Valor |
|---|---|
| `BREVO_API_KEY` | La clave de API |
| `MAIL_REMITENTE` | La dirección verificada en Brevo |
| `CINECLICK_FRONTEND_URL` | La dirección pública del front, por ejemplo `https://mi-demo.example` |

En el hosting se cargan en la configuración del servicio. Para probar en Windows PowerShell:

```powershell
$env:BREVO_API_KEY = "tu-clave"
$env:MAIL_REMITENTE = "tu-remitente@gmail.com"
.\mvnw.cmd spring-boot:run
```

No guardes la clave en `application.properties` ni en Git.

## 3. Probar

- Creá una cuenta con tu mail, comprá una entrada y revisá que llegue el PDF (mirá también en spam). Trae cada entrada con su QR y un comprobante interno, no como factura fiscal.
- En el login, elegí "¿Olvidaste tu contraseña?". El enlace vence a los 30 minutos y se usa una sola vez.

## Límites de la demo

- Las cuentas de prueba (`@cineclick.com`, `@correo.example`) y los dominios de ejemplo nunca reciben mails.
- Hay un tope de 200 mails por día en total y 5 por casilla (`cineclick.mail.maximo-por-dia` y `cineclick.mail.maximo-por-destino`). Se cuentan en memoria y vuelven a cero al reiniciar.
- La recuperación de contraseña y el cambio de email tienen además un límite de 3 pedidos cada 15 minutos.
- Si Brevo falla, la compra se confirma igual y el error queda en los logs.
