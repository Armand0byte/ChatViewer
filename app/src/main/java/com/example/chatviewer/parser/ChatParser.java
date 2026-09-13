package com.example.chatviewer.parser;

import com.example.chatviewer.data.Message;
import com.example.chatviewer.data.MessageType;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Convierte el archivo _chat.txt (exportado por WhatsApp) en una lista de
 * objetos Message.
 *
 * WhatsApp exporta el texto en formatos ligeramente distintos según el
 * sistema operativo y el idioma del teléfono, por ejemplo:
 *
 *   Android:  12/1/24, 14:23 - Juan: Hola
 *   Android:  12/1/24, 2:23 p. m. - Juan: Hola
 *   iOS:      [12/01/24, 14:23:05] Juan: Hola
 *
 * En vez de tratar de adivinar el idioma exacto de las etiquetas de
 * adjuntos ("<attached: archivo.jpg>", "<adjunto: archivo.jpg>", etc), este
 * parser recibe también la lista real de archivos que quedaron en la
 * carpeta de medios y busca coincidencias por nombre de archivo dentro del
 * texto del mensaje. Esto lo hace independiente del idioma del teléfono
 * que generó el export.
 */
public class ChatParser {

    // iOS: [dd/mm/aa, hh:mm:ss] Nombre: texto
    private static final Pattern PATTERN_IOS_SENDER = Pattern.compile(
            "^\\[(\\d{1,2}/\\d{1,2}/\\d{2,4}),\\s*(\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[ap]\\.?\\s?m\\.?)?)\\]\\s*([^:]{1,60}):\\s(.*)$",
            Pattern.CASE_INSENSITIVE);

    // iOS: [dd/mm/aa, hh:mm:ss] mensaje de sistema (sin remitente)
    private static final Pattern PATTERN_IOS_SYSTEM = Pattern.compile(
            "^\\[(\\d{1,2}/\\d{1,2}/\\d{2,4}),\\s*(\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[ap]\\.?\\s?m\\.?)?)\\]\\s*(.*)$",
            Pattern.CASE_INSENSITIVE);

    // Android: dd/mm/aa, hh:mm - Nombre: texto
    private static final Pattern PATTERN_ANDROID_SENDER = Pattern.compile(
            "^(\\d{1,2}/\\d{1,2}/\\d{2,4}),\\s*(\\d{1,2}:\\d{2}(?:\\s?[ap]\\.?\\s?m\\.?)?)\\s*-\\s*([^:]{1,60}):\\s(.*)$",
            Pattern.CASE_INSENSITIVE);

    // Android: dd/mm/aa, hh:mm - mensaje de sistema (sin remitente)
    private static final Pattern PATTERN_ANDROID_SYSTEM = Pattern.compile(
            "^(\\d{1,2}/\\d{1,2}/\\d{2,4}),\\s*(\\d{1,2}:\\d{2}(?:\\s?[ap]\\.?\\s?m\\.?)?)\\s*-\\s*(.*)$",
            Pattern.CASE_INSENSITIVE);

    private static final DateTimeFormatter[] DATE_FORMATS = new DateTimeFormatter[]{
            DateTimeFormatter.ofPattern("d/M/yy, H:mm:ss", Locale.US),
            DateTimeFormatter.ofPattern("d/M/yy, h:mm:ss a", Locale.US),
            DateTimeFormatter.ofPattern("d/M/yyyy, H:mm:ss", Locale.US),
            DateTimeFormatter.ofPattern("d/M/yy, H:mm", Locale.US),
            DateTimeFormatter.ofPattern("d/M/yy, h:mm a", Locale.US),
            DateTimeFormatter.ofPattern("d/M/yyyy, H:mm", Locale.US),
            DateTimeFormatter.ofPattern("M/d/yy, H:mm", Locale.US),
            DateTimeFormatter.ofPattern("M/d/yy, h:mm a", Locale.US),
    };

    private static final Set<String> IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp");
    private static final Set<String> VIDEO_EXT = setOf("mp4", "3gp", "mov", "avi", "mkv");
    private static final Set<String> AUDIO_EXT = setOf("opus", "mp3", "m4a", "aac", "wav", "ogg");

    public static class Result {
        public final List<Message> messages;
        public final List<String> distinctSenders;

        Result(List<Message> messages, List<String> distinctSenders) {
            this.messages = messages;
            this.distinctSenders = distinctSenders;
        }
    }

    /**
     * @param chatTxtFile   Archivo _chat.txt ya descomprimido.
     * @param mediaFileNames Nombres de todos los archivos multimedia que se
     *                       encontraron en la carpeta descomprimida (para
     *                       poder emparejarlos con las referencias del texto).
     */
    public static Result parse(File chatTxtFile, Set<String> mediaFileNames) throws IOException {
        List<Message> messages = new ArrayList<>();
        LinkedHashSet<String> senders = new LinkedHashSet<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(chatTxtFile), StandardCharsets.UTF_8))) {

            String line;
            Message current = null;
            int sequence = 0;

            while ((line = reader.readLine()) != null) {
                // WhatsApp a veces incluye caracteres invisibles LRM/RLM al inicio de línea.
                line = stripInvisibleChars(line);

                ParsedHeader header = tryParseHeader(line);

                if (header != null) {
                    // Nueva "línea de mensaje" detectada -> cerramos la anterior.
                    if (current != null) {
                        finalizeMessage(current, mediaFileNames);
                        messages.add(current);
                    }

                    sequence++;
                    current = new Message();
                    current.sequence = sequence;
                    current.rawTimestamp = header.dateRaw + ", " + header.timeRaw;
                    current.timestampMillis = tryParseMillis(header.dateRaw, header.timeRaw);
                    current.sender = header.sender; // puede ser null (mensaje de sistema)
                    current.text = header.body;
                    current.type = header.sender == null ? MessageType.SYSTEM : MessageType.TEXT;

                    if (header.sender != null) senders.add(header.sender);
                } else if (current != null) {
                    // Continuación de un mensaje multilínea.
                    current.text = current.text + "\n" + line;
                }
                // Si current es null y la línea no matchea ningún header, se ignora
                // (normalmente solo pasa con la primera línea en blanco del archivo).
            }

            if (current != null) {
                finalizeMessage(current, mediaFileNames);
                messages.add(current);
            }
        }

        return new Result(messages, new ArrayList<>(senders));
    }

    private static final Pattern URL_PATTERN = Pattern.compile(
            "(https?://|www\\.)\\S+", Pattern.CASE_INSENSITIVE);

    private static void finalizeMessage(Message message, Set<String> mediaFileNames) {
        String matchedFile = findReferencedMediaFile(message.text, mediaFileNames);
        if (matchedFile != null) {
            message.mediaFileName = matchedFile;
            message.type = typeForFileName(matchedFile);
            message.text = extractCaption(message.text, matchedFile);
        }
        message.hasLink = message.text != null && URL_PATTERN.matcher(message.text).find();
    }

    /**
     * Quita del mensaje solo la referencia al archivo adjunto (por ejemplo
     * "<attached: archivo.jpg>" o "<adjunto: archivo.jpg>"), dejando
     * cualquier otro texto como "caption" de la foto/video — igual que
     * cuando en WhatsApp le agregas un comentario a una foto antes de
     * enviarla.
     */
    private static String extractCaption(String text, String fileName) {
        int idx = text.indexOf(fileName);
        if (idx < 0) return "";

        int start = idx;
        int end = idx + fileName.length();

        // Si el nombre de archivo está envuelto entre '<' y '>', quitamos
        // todo ese bloque en vez de solo el nombre de archivo.
        int lt = text.lastIndexOf('<', idx);
        int gt = text.indexOf('>', end);
        if (lt >= 0 && gt >= 0) {
            start = lt;
            end = gt + 1;
        }

        String before = text.substring(0, start);
        String after = text.substring(end);
        String caption = (before + " " + after).replaceAll("[ \\t]+", " ").trim();
        return caption;
    }

    /**
     * Busca, dentro del texto de un mensaje, el nombre de algún archivo que
     * sepamos que existe en la carpeta de medios descomprimida. Esto es lo
     * que hace que el parser funcione sin importar el idioma del teléfono
     * que generó el export (ya que no dependemos de la palabra "attached"/
     * "adjunto"/etc, sino del nombre real del archivo).
     */
    private static String findReferencedMediaFile(String text, Set<String> mediaFileNames) {
        if (text == null || text.isEmpty() || mediaFileNames == null) return null;
        for (String fileName : mediaFileNames) {
            if (text.contains(fileName)) {
                return fileName;
            }
        }
        return null;
    }

    private static MessageType typeForFileName(String fileName) {
        String ext = extensionOf(fileName);
        if (IMAGE_EXT.contains(ext)) return MessageType.IMAGE;
        if (VIDEO_EXT.contains(ext)) return MessageType.VIDEO;
        if (AUDIO_EXT.contains(ext)) return MessageType.AUDIO;
        return MessageType.DOCUMENT;
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) return "";
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static class ParsedHeader {
        String dateRaw;
        String timeRaw;
        String sender; // null si es mensaje de sistema
        String body;
    }

    private static ParsedHeader tryParseHeader(String line) {
        Matcher m;

        m = PATTERN_IOS_SENDER.matcher(line);
        if (m.matches()) return header(m.group(1), m.group(2), m.group(3).trim(), m.group(4));

        m = PATTERN_ANDROID_SENDER.matcher(line);
        if (m.matches()) return header(m.group(1), m.group(2), m.group(3).trim(), m.group(4));

        m = PATTERN_IOS_SYSTEM.matcher(line);
        if (m.matches()) return header(m.group(1), m.group(2), null, m.group(3));

        m = PATTERN_ANDROID_SYSTEM.matcher(line);
        if (m.matches()) return header(m.group(1), m.group(2), null, m.group(3));

        return null;
    }

    private static ParsedHeader header(String date, String time, String sender, String body) {
        ParsedHeader h = new ParsedHeader();
        h.dateRaw = date;
        h.timeRaw = time;
        h.sender = sender;
        h.body = body;
        return h;
    }

    private static long tryParseMillis(String dateRaw, String timeRaw) {
        String combined = dateRaw + ", " + normalizeAmPm(timeRaw);
        for (DateTimeFormatter fmt : DATE_FORMATS) {
            try {
                LocalDateTime dt = LocalDateTime.parse(combined, fmt);
                return dt.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            } catch (DateTimeParseException ignored) {
                // probamos el siguiente formato
            }
        }
        return 0L;
    }

    private static String normalizeAmPm(String timeRaw) {
        // Normaliza variantes como "p. m." / "p.m." / "pm" -> "PM"
        String t = timeRaw.toLowerCase(Locale.ROOT)
                .replace(".", "")
                .replace(" ", "");
        if (t.endsWith("am")) {
            return timeRaw.replaceAll("(?i)[ap]\\.?\\s?m\\.?", "").trim() + " AM";
        } else if (t.endsWith("pm")) {
            return timeRaw.replaceAll("(?i)[ap]\\.?\\s?m\\.?", "").trim() + " PM";
        }
        return timeRaw;
    }

    private static String stripInvisibleChars(String line) {
        return line.replace("\u200E", "").replace("\u200F", "").replace("\uFEFF", "");
    }

    private static Set<String> setOf(String... values) {
        return new LinkedHashSet<>(Arrays.asList(values));
    }
}
