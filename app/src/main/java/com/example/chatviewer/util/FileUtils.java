package com.example.chatviewer.util;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class FileUtils {

    private static final Pattern URL_PATTERN = Pattern.compile(
            "(https?://|www\\.)\\S+", Pattern.CASE_INSENSITIVE);

    private FileUtils() {
    }

    /**
     * WhatsApp suele nombrar los adjuntos con un prefijo numérico tipo
     * "00000023-Documento.pdf". Esto lo quita para mostrar un nombre más
     * limpio en la UI.
     */
    public static String displayName(String fileName) {
        if (fileName == null) return "";
        return fileName.replaceFirst("^\\d+[-_]", "");
    }

    public static String extensionLabel(String fileName) {
        String ext = extensionOf(fileName);
        return ext.isEmpty() ? "ARCHIVO" : ext.toUpperCase(Locale.ROOT);
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1);
    }

    public static String humanFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String unit = "KMGTPE".charAt(exp - 1) + "B";
        return String.format(Locale.getDefault(), "%.1f %s", bytes / Math.pow(1024, exp), unit);
    }

    /** Devuelve el primer enlace encontrado en el texto, o null si no hay. */
    public static String firstUrl(String text) {
        if (text == null) return null;
        Matcher m = URL_PATTERN.matcher(text);
        return m.find() ? m.group() : null;
    }

    /** Abre un documento con la app externa correspondiente (PDF, Word, Excel, etc). */
    public static void openDocument(Context context, File file) {
        try {
            Uri uri = FileProvider.getUriForFile(
                    context, context.getPackageName() + ".fileprovider", file);
            String mime = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(extensionOf(file.getName()).toLowerCase(Locale.ROOT));
            if (mime == null) mime = "*/*";

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "No tienes una app instalada para abrir este archivo",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(context, "No se pudo abrir el archivo: " + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** Abre un enlace en el navegador. */
    public static void openLink(Context context, String url) {
        if (url == null) return;
        String normalized = url.startsWith("http") ? url : "https://" + url;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(normalized));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, "No tienes una app instalada para abrir enlaces",
                    Toast.LENGTH_SHORT).show();
        }
    }
}
