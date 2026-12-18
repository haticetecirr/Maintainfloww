package com.maintainflow.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import com.maintainflow.common.exception.InvalidFileException;
import com.maintainflow.common.exception.NotFoundException;

/**
 * FR-8 and NFR-5: only JPEG or PNG (checked by content), at most 5 MB, random file names.
 */
class PhotoStorageServiceTest {

    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};

    @TempDir
    Path dir;

    private PhotoStorageService service() {
        return new PhotoStorageService(dir.toString());
    }

    @Test
    void storesJpegAndPngUnderRandomNames() throws Exception {  // TC-FR-8-1, TC-NFR-5-1
        PhotoStorageService service = service();

        String jpg = service.store(new MockMultipartFile("photo", "ariza.jpg", "image/jpeg", JPEG));
        String png = service.store(new MockMultipartFile("photo", "ariza.png", "image/png", PNG));

        assertThat(jpg).matches("[0-9a-f-]{36}\\.jpg").doesNotContain("ariza");
        assertThat(png).matches("[0-9a-f-]{36}\\.png");
        assertThat(Files.readAllBytes(dir.resolve(jpg))).isEqualTo(JPEG);
        Resource loaded = service.load(png);
        assertThat(loaded.exists()).isTrue();
        assertThat(PhotoStorageService.mediaTypeOf(png).toString()).isEqualTo("image/png");
    }

    @Test
    void refusesOtherFilesEvenWithAnImageNameAndContentType() {  // TC-NFR-5-2 wrong file type
        MockMultipartFile fake = new MockMultipartFile("photo", "photo.jpg", "image/jpeg", "%PDF-1.7 fake".getBytes());
        assertThatThrownBy(() -> service().store(fake)).isInstanceOf(InvalidFileException.class);
        MockMultipartFile gif = new MockMultipartFile("photo", "a.gif", "image/gif", "GIF89a......".getBytes());
        assertThatThrownBy(() -> service().store(gif)).isInstanceOf(InvalidFileException.class);
    }

    @Test
    void refusesFilesOver5MbAndEmptyFiles() {  // TC-NFR-5-3
        byte[] big = new byte[(int) PhotoStorageService.MAX_SIZE + 1];
        System.arraycopy(JPEG, 0, big, 0, JPEG.length);
        assertThatThrownBy(() -> service().store(new MockMultipartFile("photo", "big.jpg", "image/jpeg", big)))
                .isInstanceOf(InvalidFileException.class);
        assertThatThrownBy(() -> service().store(new MockMultipartFile("photo", "e.jpg", "image/jpeg", new byte[0])))
                .isInstanceOf(InvalidFileException.class);
    }

    @Test
    void loadsOnlyGeneratedNames() {
        assertThatThrownBy(() -> service().load("../../etc/passwd")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service().load("00000000-0000-0000-0000-000000000000.jpg"))
                .isInstanceOf(NotFoundException.class);
    }
}
