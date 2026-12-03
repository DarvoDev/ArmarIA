package com.example.armariointeligente.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/**
 * Fotos de las prendas en el almacenamiento interno de la app. Dueño: Integrante 2.
 *
 * <ul>
 *   <li>{@code cache/fotos/}: foto temporal que escribe la app de cámara (por FileProvider).</li>
 *   <li>{@code files/prendas/}: fotos definitivas, ya escaladas y con la rotación corregida.</li>
 * </ul>
 * Las rutas coinciden con {@code res/xml/file_paths.xml}. Los métodos que leen o escriben
 * archivos son lentos: llamarlos fuera del hilo principal.
 */
public final class ImagenUtils {

    /** Lado mayor máximo de la foto guardada (y de la que se envía a la API de fondo). */
    public static final int LADO_MAXIMO = 1024;
    private static final int CALIDAD_JPEG = 90;

    private static final String CARPETA_TEMPORAL = "fotos";
    private static final String CARPETA_PRENDAS = "prendas";

    private ImagenUtils() {
    }

    // =====================================================================
    // Cámara
    // =====================================================================

    /** Archivo vacío en cache/fotos/ donde la app de cámara guardará la foto. */
    public static File crearArchivoCamara(Context ctx) throws IOException {
        File carpeta = new File(ctx.getCacheDir(), CARPETA_TEMPORAL);
        if (!carpeta.exists() && !carpeta.mkdirs()) {
            throw new IOException("No se pudo crear " + carpeta);
        }
        return new File(carpeta, "camara_" + UUID.randomUUID() + ".jpg");
    }

    /** content:// que se le pasa a la cámara (la app de cámara no puede escribir en file://). */
    public static Uri uriParaCamara(Context ctx, File archivo) {
        return FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", archivo);
    }

    // =====================================================================
    // Guardar
    // =====================================================================

    /**
     * Lee la imagen (cámara o galería), corrige la rotación EXIF, la escala a
     * {@link #LADO_MAXIMO} y la guarda como JPEG en files/prendas/.
     *
     * @return ruta absoluta del archivo guardado.
     */
    public static String guardarOriginal(Context ctx, Uri origen) throws IOException {
        Bitmap bitmap = leerEscalado(ctx, origen);
        try {
            File destino = nuevoArchivoPrenda(ctx, "original", "jpg");
            try (OutputStream out = new FileOutputStream(destino)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, CALIDAD_JPEG, out)) {
                    throw new IOException("No se pudo comprimir la imagen");
                }
            }
            return destino.getAbsolutePath();
        } finally {
            bitmap.recycle();
        }
    }

    /**
     * Guarda los bytes de un PNG (p. ej. la respuesta de la API que quita el fondo)
     * en files/prendas/.
     *
     * @return ruta absoluta del archivo guardado.
     */
    public static String guardarPngSinFondo(Context ctx, byte[] png) throws IOException {
        File destino = nuevoArchivoPrenda(ctx, "sinfondo", "png");
        try (OutputStream out = new FileOutputStream(destino)) {
            out.write(png);
        }
        return destino.getAbsolutePath();
    }

    /** Bytes de un archivo (p. ej. la foto guardada, para enviarla a la API de fondo). */
    public static byte[] leerBytes(String ruta) throws IOException {
        File f = new File(ruta);
        byte[] datos = new byte[(int) f.length()];
        try (InputStream in = new java.io.FileInputStream(f)) {
            int leidos = 0;
            while (leidos < datos.length) {
                int n = in.read(datos, leidos, datos.length - leidos);
                if (n < 0) throw new IOException("Archivo incompleto: " + ruta);
                leidos += n;
            }
        }
        return datos;
    }

    /** Borra un archivo si existe. Ignora null y rutas vacías. */
    public static void borrar(String ruta) {
        if (ruta == null || ruta.isEmpty()) return;
        File f = new File(ruta);
        if (f.exists() && !f.delete()) {
            f.deleteOnExit();
        }
    }

    // =====================================================================
    // Internos
    // =====================================================================

    private static File nuevoArchivoPrenda(Context ctx, String sufijo, String extension) throws IOException {
        File carpeta = new File(ctx.getFilesDir(), CARPETA_PRENDAS);
        if (!carpeta.exists() && !carpeta.mkdirs()) {
            throw new IOException("No se pudo crear " + carpeta);
        }
        return new File(carpeta, UUID.randomUUID() + "_" + sufijo + "." + extension);
    }

    /**
     * Decodifica sin cargar la foto completa en memoria: primero lee solo el tamaño,
     * luego decodifica con inSampleSize (potencia de 2) y al final ajusta a LADO_MAXIMO exacto.
     */
    private static Bitmap leerEscalado(Context ctx, Uri uri) throws IOException {
        BitmapFactory.Options limites = new BitmapFactory.Options();
        limites.inJustDecodeBounds = true;
        try (InputStream in = abrir(ctx, uri)) {
            BitmapFactory.decodeStream(in, null, limites);
        }
        if (limites.outWidth <= 0 || limites.outHeight <= 0) {
            throw new IOException("El archivo no es una imagen válida");
        }

        BitmapFactory.Options opciones = new BitmapFactory.Options();
        opciones.inSampleSize = muestreo(limites.outWidth, limites.outHeight);
        Bitmap bitmap;
        try (InputStream in = abrir(ctx, uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, opciones);
        }
        if (bitmap == null) {
            throw new IOException("No se pudo leer la imagen");
        }

        int rotacion = rotacionExif(ctx, uri);
        int mayor = Math.max(bitmap.getWidth(), bitmap.getHeight());
        float escala = mayor > LADO_MAXIMO ? (float) LADO_MAXIMO / mayor : 1f;
        if (rotacion == 0 && escala == 1f) {
            return bitmap;
        }
        Matrix m = new Matrix();
        m.postScale(escala, escala);
        m.postRotate(rotacion);
        Bitmap ajustado = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
        if (ajustado != bitmap) bitmap.recycle();
        return ajustado;
    }

    private static int muestreo(int ancho, int alto) {
        int muestreo = 1;
        while (Math.max(ancho, alto) / (muestreo * 2) >= LADO_MAXIMO) {
            muestreo *= 2;
        }
        return muestreo;
    }

    /** Grados que hay que girar la foto según su EXIF (la cámara suele guardarla "acostada"). */
    private static int rotacionExif(Context ctx, Uri uri) {
        try (InputStream in = abrir(ctx, uri)) {
            int orientacion = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            if (orientacion == ExifInterface.ORIENTATION_ROTATE_90) return 90;
            if (orientacion == ExifInterface.ORIENTATION_ROTATE_180) return 180;
            if (orientacion == ExifInterface.ORIENTATION_ROTATE_270) return 270;
        } catch (IOException | RuntimeException ignored) {
            // sin EXIF (p. ej. PNG de la galería): no se gira
        }
        return 0;
    }

    private static InputStream abrir(Context ctx, Uri uri) throws IOException {
        InputStream in = ctx.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("No se pudo abrir " + uri);
        return in;
    }
}
