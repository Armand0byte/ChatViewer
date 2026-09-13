package com.example.chatviewer.parser;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Descomprime el .zip exportado por WhatsApp dentro de una carpeta privada
 * de la app (no requiere permisos de almacenamiento).
 */
public class ZipExtractor {

    /**
     * @param zipUri     Uri del .zip elegido por el usuario (selector de archivos).
     * @param destFolder Carpeta destino, normalmente algo dentro de
     *                   context.getFilesDir().
     */
    public static void extract(Context context, Uri zipUri, File destFolder) throws IOException {
        if (!destFolder.exists()) {
            //noinspection ResultOfMethodCallIgnored
            destFolder.mkdirs();
        }

        try (InputStream is = context.getContentResolver().openInputStream(zipUri)) {
            if (is == null) throw new IOException("No se pudo abrir el archivo seleccionado");

            try (ZipInputStream zis = new ZipInputStream(is)) {
                ZipEntry entry;
                byte[] buffer = new byte[8192];

                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) continue;

                    // Evitar path traversal (zip slip)
                    String safeName = new File(entry.getName()).getName();
                    File outFile = new File(destFolder, safeName);

                    try (OutputStream os = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            os.write(buffer, 0, len);
                        }
                    }
                    zis.closeEntry();
                }
            }
        }
    }
}
