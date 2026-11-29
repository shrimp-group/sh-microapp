package com.wkclz.micro.fileos.helper;

import com.wkclz.micro.fileos.config.FileosConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Magic Bytes 文件类型校验测试（真实字节数组构造，无网络）
 */
@ExtendWith(MockitoExtension.class)
class FileTypeHelperTest {

    @Mock
    private FileosConfig fileosConfig;

    @InjectMocks
    private FileTypeHelper fileTypeHelper;

    private static final byte[] JPG_BYTES = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01};
    private static final byte[] PNG_BYTES = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
    private static final byte[] GIF_BYTES = {0x47, 0x49, 0x46, 0x38, 0x00};
    private static final byte[] PDF_BYTES = {0x25, 0x50, 0x44, 0x46, 0x2D, 0x00};
    private static final byte[] ZIP_BYTES = {0x50, 0x4B, 0x03, 0x04, 0x00};

    private void mockExtNames() {
        lenient().when(fileosConfig.getImageExtensionNames()).thenReturn("jpg,jpeg,png,gif,webp");
        lenient().when(fileosConfig.getVideoExtensionNames()).thenReturn("mp4,mov");
    }

    @Test
    void isImageShouldMatchConfiguredExtensions() {
        mockExtNames();
        assertTrue(fileTypeHelper.isImage("photo.JPG"));
        assertTrue(fileTypeHelper.isImage("a.jpeg"));
        assertFalse(fileTypeHelper.isImage("movie.mp4"));
    }

    @Test
    void isVideoShouldMatchConfiguredExtensions() {
        mockExtNames();
        assertTrue(fileTypeHelper.isVideo("movie.MP4"));
        assertFalse(fileTypeHelper.isVideo("photo.jpg"));
    }

    @Test
    void isExtNameShouldReturnFalseWhenNoExtension() {
        mockExtNames();
        assertFalse(fileTypeHelper.isImage("no-extension"));
        assertFalse(fileTypeHelper.isVideo(null));
        assertFalse(fileTypeHelper.isImage("trailing."));
    }

    @Test
    void isExtNameShouldReturnFalseWhenExtensionNamesBlank() {
        when(fileosConfig.getImageExtensionNames()).thenReturn(" ");
        assertFalse(fileTypeHelper.isImage("photo.jpg"));
    }

    @Test
    void getExtNameShouldHandleEdgeCases() {
        assertNull(FileTypeHelper.getExtName(null));
        assertNull(FileTypeHelper.getExtName(""));
        assertNull(FileTypeHelper.getExtName("nodot"));
        assertNull(FileTypeHelper.getExtName("dot."));
        assertEquals("txt", FileTypeHelper.getExtName("a.b.txt"));
    }

    @Test
    void validateFileContentShouldPassWhenNoFilenameOrNoDotOrUnknownExt() {
        MockMultipartFile noName = new MockMultipartFile("file", null, null, JPG_BYTES);
        assertTrue(fileTypeHelper.validateFileContent(noName));

        MockMultipartFile noDot = new MockMultipartFile("file", "nodot", null, JPG_BYTES);
        assertTrue(fileTypeHelper.validateFileContent(noDot));

        MockMultipartFile unknown = new MockMultipartFile("file", "a.xyz", null, new byte[0]);
        assertTrue(fileTypeHelper.validateFileContent(unknown));
    }

    @Test
    void validateFileContentShouldValidateSimpleMagicBytes() {
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.jpg", null, JPG_BYTES)));
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.png", null, PNG_BYTES)));
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.gif", null, GIF_BYTES)));
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.pdf", null, PDF_BYTES)));
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.zip", null, ZIP_BYTES)));

        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.jpg", null, new byte[]{1, 2, 3})));
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.jpg", null, new byte[]{(byte) 0xFF})));
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.png", null, new byte[4])));
    }

    @Test
    void validateFileContentShouldValidateWebp() {
        byte[] webp = {0x52, 0x49, 0x46, 0x46, 0, 0, 0, 0, 0x57, 0x45, 0x42, 0x50, 0x00};
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.webp", null, webp)));
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.webp", null, new byte[8])));
        // RIFF 头不匹配
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.webp", null,
            new byte[]{1, 2, 3, 4, 0, 0, 0, 0, 0x57, 0x45, 0x42, 0x50})));
        // WEBP 标识不匹配
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.webp", null,
            new byte[]{0x52, 0x49, 0x46, 0x46, 0, 0, 0, 0, 1, 2, 3, 4})));
    }

    @Test
    void validateFileContentShouldValidateMp4() {
        byte[] mp4 = {0x00, 0x00, 0x00, 0x1C, 0x66, 0x74, 0x79, 0x70, 0x6D, 0x70, 0x34, 0x32};
        assertTrue(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.mp4", null, mp4)));
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.mp4", null, new byte[4])));
        // ftyp 标识不匹配
        assertFalse(fileTypeHelper.validateFileContent(new MockMultipartFile("file", "a.mp4", null,
            new byte[]{0x00, 0x00, 0x00, 0x1C, 1, 2, 3, 4, 0x6D, 0x70, 0x34, 0x32})));
    }

    @Test
    void validateFileContentShouldPassOnReadException() throws IOException {
        MultipartFile file = org.mockito.Mockito.mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("a.jpg");
        when(file.getInputStream()).thenThrow(new IOException("boom"));
        assertTrue(fileTypeHelper.validateFileContent(file));
    }

    @Test
    void validateWebpShouldPassOnReadException() throws IOException {
        MultipartFile file = org.mockito.Mockito.mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("a.webp");
        when(file.getInputStream()).thenThrow(new IOException("boom"));
        assertTrue(fileTypeHelper.validateFileContent(file));
    }

    @Test
    void validateMp4ShouldPassOnReadException() throws IOException {
        MultipartFile file = org.mockito.Mockito.mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("a.mp4");
        when(file.getInputStream()).thenThrow(new IOException("boom"));
        assertTrue(fileTypeHelper.validateFileContent(file));
    }

}
