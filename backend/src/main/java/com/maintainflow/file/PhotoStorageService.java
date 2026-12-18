package com.maintainflow.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.maintainflow.common.exception.InvalidFileException;
import com.maintainflow.common.exception.NotFoundException;

/**
 * Stores the optional photo of a fault report (FR-8, NFR-5).
 * <ul>
 *   <li>Only JPEG or PNG, checked by the first bytes of the file, not by its name or the
 *       content type the browser sends.</li>
 *   <li>At most 5 MB.</li>
 *   <li>Saved under a random UUID name, so names cannot be guessed; the database keeps only
 *       this name. Photos are served only through an authenticated endpoint.</li>
 * </ul>
 */
@Service
public class PhotoStorageService {

    public static final long MAX_SIZE = 5L * 1024 * 1024;

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private final Path directory;

    public PhotoStorageService(@Value("${app.photo-dir}") String directory) {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
    }

    /** Checks and saves the photo. Returns the generated file name. */
    public String store(MultipartFile file) {
        if (file.isEmpty()) {
            throw new InvalidFileException("File is empty");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new InvalidFileException("File is larger than 5 MB");
        }
        try {
            String extension = extensionOf(file);
            String fileName = UUID.randomUUID() + extension;
            Files.createDirectories(directory);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, directory.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
            }
            return fileName;
        } catch (IOException e) {
            throw new IllegalStateException("Photo could not be saved", e);
        }
    }

    /** Loads a stored photo. Only names created by {@link #store} are accepted. */
    public Resource load(String fileName) {
        if (fileName == null || !fileName.matches("[0-9a-f-]{36}\\.(jpg|png)")) {
            throw new NotFoundException("Photo", fileName);
        }
        Path path = directory.resolve(fileName);
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("Photo", fileName);
        }
        return new FileSystemResource(path);
    }

    public static MediaType mediaTypeOf(String fileName) {
        return fileName.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
    }

    /** ".jpg" or ".png" from the file content (NFR-5); anything else is refused. */
    private static String extensionOf(MultipartFile file) throws IOException {
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(PNG.length);
        }
        if (startsWith(head, JPEG)) {
            return ".jpg";
        }
        if (startsWith(head, PNG)) {
            return ".png";
        }
        throw new InvalidFileException("Only JPEG or PNG photos are accepted");
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }
}
