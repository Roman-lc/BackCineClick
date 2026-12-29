package com.cineclick.service;

import com.cineclick.model.Cine;
import com.cineclick.model.Compra;
import com.cineclick.model.Entrada;
import com.cineclick.model.EstadoEntrada;
import com.cineclick.model.FormatoFuncion;
import com.cineclick.model.Funcion;
import com.cineclick.model.MetodoPago;
import com.cineclick.model.Pago;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** PDF de una compra: primero las entradas, cada una con el mismo QR que muestra la web, y al final el comprobante. */
@Service
public class ComprobantePdfService {

    private static final PDFont NORMAL = PDType1Font.HELVETICA;
    private static final PDFont NEGRITA = PDType1Font.HELVETICA_BOLD;
    private static final Color TINTA = new Color(20, 17, 13);
    private static final Color GRIS = new Color(95, 89, 80);
    private static final Color ROJO = new Color(200, 16, 46);
    private static final Color LINEA = new Color(205, 199, 189);

    private static final float MARGEN = 48;
    private static final float ANCHO = PDRectangle.A4.getWidth() - 2 * MARGEN;
    private static final float ALTO_ENTRADA = 142;
    private static final float ALTO_COMPROBANTE = 215;
    private static final float LADO_QR = 110;

    private static final Locale ARGENTINA = Locale.forLanguageTag("es-AR");
    private static final DateTimeFormatter FUNCION = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm 'h'", ARGENTINA);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Map<FormatoFuncion, String> FORMATOS = Map.of(
        FormatoFuncion.DOS_D, "2D", FormatoFuncion.TRES_D, "3D", FormatoFuncion.IMAX, "IMAX", FormatoFuncion.CUATRO_D, "4D");
    private static final Map<MetodoPago, String> METODOS = Map.of(
        MetodoPago.TARJETA_CREDITO, "Tarjeta de crédito", MetodoPago.TARJETA_DEBITO, "Tarjeta de débito",
        MetodoPago.MERCADO_PAGO, "Mercado Pago", MetodoPago.EFECTIVO, "Efectivo", MetodoPago.SIN_CARGO, "Sin cargo");

    public byte[] generar(Pago pago) {
        Compra compra = pago.getCompra();
        List<Entrada> entradas = compra.getEntradas().stream().filter(e -> e.getEstado() != EstadoEntrada.CANCELADA).toList();
        try (PDDocument documento = new PDDocument(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            documento.getDocumentInformation().setTitle("CineClick - Compra " + compra.getId());
            try (Lienzo lienzo = new Lienzo(documento)) {
                encabezado(lienzo, compra);
                for (Entrada entrada : entradas) {
                    lienzo.reservar(ALTO_ENTRADA);
                    entrada(lienzo, entrada);
                }
                lienzo.reservar(ALTO_COMPROBANTE);
                comprobante(lienzo, pago, entradas);
            }
            documento.save(salida);
            return salida.toByteArray();
        } catch (IOException | WriterException e) {
            throw new IllegalStateException("No se pudo generar el PDF de la compra", e);
        }
    }

    private void encabezado(Lienzo l, Compra compra) throws IOException {
        l.logo(MARGEN, l.y - 24, 24);
        l.textoALaDerecha(NEGRITA, 12, TINTA, l.y - 16, "Compra N° " + compra.getId());
        l.y -= 44;
        l.texto(NORMAL, 10, GRIS, MARGEN, l.y, "Mostrá el código QR de cada entrada en el ingreso a la sala.");
        l.y -= 18;
    }

    private void entrada(Lienzo l, Entrada entrada) throws IOException, WriterException {
        Funcion funcion = entrada.getFuncion();
        Cine cine = funcion.getSala().getCine();
        float alto = ALTO_ENTRADA - 12;
        float base = l.y - alto;
        l.recuadro(MARGEN, base, ANCHO, alto);
        l.qr(entrada.getCodigoQr(), MARGEN + 10, base + 10);

        float x = MARGEN + LADO_QR + 26;
        float ancho = ANCHO - LADO_QR - 38;
        l.texto(NEGRITA, 14, TINTA, x, l.y - 23, l.recortar(NEGRITA, 14, funcion.getPelicula().getTitulo(), ancho));
        l.texto(NORMAL, 10.5f, TINTA, x, l.y - 40, enMayuscula(funcion.getFechaHoraInicio()));
        l.texto(NORMAL, 10.5f, GRIS, x, l.y - 55, l.recortar(NORMAL, 10.5f,
            cine.getNombre() + ", " + cine.getCalle() + " " + cine.getAltura() + ", " + cine.getLocalidad(), ancho));
        l.texto(NORMAL, 10.5f, GRIS, x, l.y - 70, l.recortar(NORMAL, 10.5f,
            funcion.getSala().getNombre() + " - " + FORMATOS.get(funcion.getFormato()) + " - " + funcion.getIdioma().getEtiqueta(), ancho));
        l.texto(NEGRITA, 16, ROJO, x, l.y - 93, "Butaca " + entrada.getButaca().codigo());
        l.texto(NORMAL, 10.5f, TINTA, x, l.y - 108,
            "Entrada " + entrada.getTipo().getNombre() + " - " + pesos(entrada.getPrecioUnitario()));
        l.texto(PDType1Font.COURIER, 10, GRIS, x, l.y - 122, entrada.getCodigoQr());
        l.y -= ALTO_ENTRADA;
    }

    private void comprobante(Lienzo l, Pago pago, List<Entrada> entradas) throws IOException {
        Compra compra = pago.getCompra();
        l.y -= 20;
        l.texto(NEGRITA, 14, TINTA, MARGEN, l.y, "Comprobante de pago");
        l.y -= 15;
        l.texto(NORMAL, 9, GRIS, MARGEN, l.y, "Comprobante interno: no es una factura fiscal.");
        l.y -= 22;
        fila(l, "Fecha del pago", pago.getFechaPago().format(FECHA));
        fila(l, "Medio de pago", medioDePago(pago));
        fila(l, "Operación", pago.getCodigoTransaccion());
        Map<String, Long> porTipo = entradas.stream()
            .collect(Collectors.groupingBy(e -> e.getTipo().getNombre(), TreeMap::new, Collectors.counting()));
        fila(l, "Entradas", porTipo.entrySet().stream().map(t -> t.getValue() + " " + t.getKey()).collect(Collectors.joining(", ")));
        BigDecimal descuento = compra.calcularSubtotal().subtract(pago.getMonto());
        if (descuento.signum() > 0) {
            fila(l, "Subtotal", pesos(compra.calcularSubtotal()));
            fila(l, compra.getPromocion() == null ? "Descuento" : "Descuento " + compra.getPromocion().getCodigo(), "-" + pesos(descuento));
        }
        l.linea(l.y + 8);
        l.y -= 10;
        l.texto(NEGRITA, 13, TINTA, MARGEN, l.y, "Total pagado");
        l.textoALaDerecha(NEGRITA, 13, TINTA, l.y, pesos(pago.getMonto()));
    }

    private void fila(Lienzo l, String nombre, String valor) throws IOException {
        l.texto(NORMAL, 10.5f, GRIS, MARGEN, l.y, nombre);
        l.textoALaDerecha(NORMAL, 10.5f, TINTA, l.y, valor);
        l.y -= 18;
    }

    private static String medioDePago(Pago pago) {
        String metodo = METODOS.get(pago.getMetodoPago());
        return pago.getUltimos4() == null ? metodo : metodo + " " + pago.getMarcaTarjeta() + " terminada en " + pago.getUltimos4();
    }

    private static String enMayuscula(LocalDateTime fecha) {
        String texto = fecha.format(FUNCION);
        return texto.substring(0, 1).toUpperCase(ARGENTINA) + texto.substring(1);
    }

    private static String pesos(BigDecimal monto) {
        DecimalFormatSymbols simbolos = new DecimalFormatSymbols(Locale.ROOT);
        simbolos.setGroupingSeparator('.');
        simbolos.setDecimalSeparator(',');
        return "$ " + new DecimalFormat("#,##0.00", simbolos).format(monto);
    }

    /** Escribe de arriba hacia abajo y pasa de hoja cuando lo que sigue no entra. */
    private static final class Lienzo implements AutoCloseable {

        private final PDDocument documento;
        private PDPageContentStream cs;
        private float y;

        Lienzo(PDDocument documento) throws IOException {
            this.documento = documento;
            nuevaHoja();
        }

        void reservar(float alto) throws IOException {
            if (y - alto < MARGEN) {
                cs.close();
                nuevaHoja();
            }
        }

        private void nuevaHoja() throws IOException {
            PDPage hoja = new PDPage(PDRectangle.A4);
            documento.addPage(hoja);
            cs = new PDPageContentStream(documento, hoja);
            y = PDRectangle.A4.getHeight() - MARGEN;
        }

        void texto(PDFont fuente, float tamano, Color color, float x, float base, String valor) throws IOException {
            cs.beginText();
            cs.setFont(fuente, tamano);
            cs.setNonStrokingColor(color);
            cs.newLineAtOffset(x, base);
            cs.showText(imprimible(fuente, valor));
            cs.endText();
        }

        void textoALaDerecha(PDFont fuente, float tamano, Color color, float base, String valor) throws IOException {
            texto(fuente, tamano, color, MARGEN + ANCHO - ancho(fuente, tamano, imprimible(fuente, valor)), base, valor);
        }

        String recortar(PDFont fuente, float tamano, String valor, float maximo) throws IOException {
            String texto = imprimible(fuente, valor);
            if (ancho(fuente, tamano, texto) <= maximo) {
                return texto;
            }
            while (!texto.isEmpty() && ancho(fuente, tamano, texto + "...") > maximo) {
                texto = texto.substring(0, texto.length() - 1);
            }
            return texto.stripTrailing() + "...";
        }

        void recuadro(float x, float base, float ancho, float alto) throws IOException {
            cs.setStrokingColor(LINEA);
            cs.setLineWidth(1);
            cs.addRect(x, base, ancho, alto);
            cs.stroke();
        }

        void linea(float altura) throws IOException {
            cs.setStrokingColor(LINEA);
            cs.setLineWidth(1);
            cs.moveTo(MARGEN, altura);
            cs.lineTo(MARGEN + ANCHO, altura);
            cs.stroke();
        }

        void logo(float x, float base, float alto) throws IOException {
            try (InputStream recurso = ComprobantePdfService.class.getResourceAsStream("/pdf/cineclick-logo.png")) {
                PDImageXObject logo = PDImageXObject.createFromByteArray(documento, recurso.readAllBytes(), "logo");
                cs.drawImage(logo, x, base, alto * logo.getWidth() / logo.getHeight(), alto);
            }
        }

        // Dibujado con rectangulos y no como imagen: se imprime nitido a cualquier tamano
        void qr(String codigo, float x, float base) throws IOException, WriterException {
            BitMatrix matriz = new QRCodeWriter().encode(codigo, BarcodeFormat.QR_CODE, 0, 0,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
            float modulo = LADO_QR / matriz.getWidth();
            cs.setNonStrokingColor(Color.BLACK);
            for (int fila = 0; fila < matriz.getHeight(); fila++) {
                for (int columna = 0; columna < matriz.getWidth(); columna++) {
                    int desde = columna;
                    while (columna < matriz.getWidth() && matriz.get(columna, fila)) {
                        columna++;
                    }
                    if (columna > desde) {
                        cs.addRect(x + desde * modulo, base + LADO_QR - (fila + 1) * modulo, (columna - desde) * modulo, modulo);
                    }
                }
            }
            cs.fill();
        }

        private static float ancho(PDFont fuente, float tamano, String texto) throws IOException {
            return fuente.getStringWidth(texto) / 1000 * tamano;
        }

        // Las fuentes incluidas en todo lector de PDF tienen tildes y ene, pero no cualquier caracter
        private static String imprimible(PDFont fuente, String valor) {
            if (valor == null) {
                return "-";
            }
            StringBuilder texto = new StringBuilder();
            valor.codePoints().forEach(c -> {
                String caracter = Character.toString(c);
                try {
                    fuente.encode(caracter);
                    texto.append(caracter);
                } catch (IOException | IllegalArgumentException e) {
                    texto.append(' ');
                }
            });
            return texto.toString();
        }

        @Override
        public void close() throws IOException {
            cs.close();
        }
    }
}
