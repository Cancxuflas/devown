package com.devown.file;

import com.devown.common.exception.ApiException;
import com.devown.file.model.FileKind;
import com.devown.file.model.StoredFile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.gridfs.GridFsOperations;
import org.springframework.data.mongodb.gridfs.GridFsResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Almacenamiento privado, dentro de MongoDB (GridFS): así todas las instancias de la API ven los mismos archivos y
 * no se pierden al volver a desplegar. Este servicio no decide quién puede leer un archivo: lo comprueba antes
 * el módulo al que pertenece (perfil para los CV y las fotos, proyecto para los entregables).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    static final long MAX_CV_BYTES = 4L * 1024 * 1024;
    static final long MAX_AVATAR_BYTES = 2L * 1024 * 1024;
    static final long MAX_DELIVERABLE_BYTES = 4L * 1024 * 1024;
    private static final Set<String> DELIVERABLE_EXTENSIONS = Set.of(
            "pdf", "zip", "png", "jpg", "jpeg", "webp", "txt", "md", "csv", "docx", "xlsx", "pptx", "fig");

    private final StoredFileRepository files;
    private final GridFsOperations storage;

    public StoredFile storeCv(String ownerId, MultipartFile file) {
        checkSize(file, MAX_CV_BYTES);
        try (InputStream in = file.getInputStream()) {
            if (!new String(in.readNBytes(5), StandardCharsets.US_ASCII).equals("%PDF-")) {
                throw ApiException.badRequest("INVALID_FILE_TYPE", "El currículum debe ser un PDF");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return store(ownerId, null, FileKind.CV, file, MediaType.APPLICATION_PDF_VALUE);
    }

    public StoredFile storeAvatar(String ownerId, MultipartFile file) {
        checkSize(file, MAX_AVATAR_BYTES);
        try (InputStream in = file.getInputStream()) {
            return store(ownerId, null, FileKind.AVATAR, file, imageType(in.readNBytes(12)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public StoredFile storeDeliverable(String ownerId, String projectId, MultipartFile file) {
        checkSize(file, MAX_DELIVERABLE_BYTES);
        String name = cleanName(file.getOriginalFilename());
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!DELIVERABLE_EXTENSIONS.contains(extension)) {
            throw ApiException.badRequest("INVALID_FILE_TYPE", "Ese tipo de archivo no está permitido");
        }
        return store(ownerId, projectId, FileKind.DELIVERABLE, file, MediaType.APPLICATION_OCTET_STREAM_VALUE);
    }

    /** Respuesta de descarga. Quien la llama debe haber comprobado antes los permisos. */
    public ResponseEntity<Resource> download(String fileId) {
        StoredFile file = files.findById(fileId).orElseThrow(FileService::notFound);
        GridFsResource content = storage.getResource(file.getStorageKey());
        if (!content.exists()) {
            throw notFound();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .contentLength(file.getSize())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.getName(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(content);
    }

    public Map<String, StoredFile> byIds(Collection<String> ids) {
        List<String> present = ids.stream().filter(Objects::nonNull).toList();
        return files.findAllById(present).stream().collect(Collectors.toMap(StoredFile::getId, Function.identity()));
    }

    public void delete(String fileId) {
        files.findById(fileId).ifPresent(f -> {
            files.delete(f);
            try {
                storage.delete(Query.query(Criteria.where("filename").is(f.getStorageKey())));
            } catch (RuntimeException e) {
                log.warn("No se pudo borrar el archivo {}", f.getStorageKey(), e);
            }
        });
    }

    private StoredFile store(String ownerId, String projectId, FileKind kind, MultipartFile file, String contentType) {
        String key = UUID.randomUUID().toString();
        try (InputStream in = file.getInputStream()) {
            storage.store(in, key, contentType);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        StoredFile stored = new StoredFile();
        stored.setOwnerId(ownerId);
        stored.setProjectId(projectId);
        stored.setKind(kind);
        stored.setName(cleanName(file.getOriginalFilename()));
        stored.setContentType(contentType);
        stored.setSize(file.getSize());
        stored.setStorageKey(key);
        return files.save(stored);
    }

    /** El tipo se decide por el contenido, no por lo que declara el navegador. */
    private static String imageType(byte[] head) {
        String text = new String(head, StandardCharsets.ISO_8859_1);
        if (text.startsWith("\u00FF\u00D8\u00FF")) {
            return MediaType.IMAGE_JPEG_VALUE;
        }
        if (text.startsWith("\u0089PNG\r\n")) {
            return MediaType.IMAGE_PNG_VALUE;
        }
        if (text.startsWith("RIFF") && text.startsWith("WEBP", 8)) {
            return "image/webp";
        }
        throw ApiException.badRequest("INVALID_FILE_TYPE", "La foto debe ser una imagen JPG, PNG o WebP");
    }

    private static void checkSize(MultipartFile file, long max) {
        if (file.isEmpty()) {
            throw ApiException.badRequest("EMPTY_FILE", "El archivo está vacío");
        }
        if (file.getSize() > max) {
            throw ApiException.badRequest("FILE_TOO_LARGE",
                    "El archivo supera el límite de " + max / (1024 * 1024) + " MB");
        }
    }

    private static String cleanName(String original) {
        String name = original == null ? "archivo" : original.replaceAll("^.*[/\\\\]", "").replaceAll("\\p{Cntrl}", "");
        if (name.isBlank()) {
            return "archivo";
        }
        return name.length() > 120 ? name.substring(name.length() - 120) : name;
    }

    private static ApiException notFound() {
        return ApiException.notFound("FILE_NOT_FOUND", "Archivo no encontrado");
    }
}
