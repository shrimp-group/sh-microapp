package com.wkclz.micro.fileos.helper;

import com.wkclz.micro.fileos.config.FileosConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/**
 * 文件 Hash 计算测试（SHA-256，真实字节流，无网络）
 */
@ExtendWith(MockitoExtension.class)
class FileHashHelperTest {

    @Mock
    private FileosConfig fileosConfig;

    @InjectMocks
    private FileHashHelper fileHashHelper;

    @BeforeEach
    void setUp() {
        // IO 异常分支不触发算法读取，需宽松桩
        org.mockito.Mockito.lenient().when(fileosConfig.getHashAlgorithm()).thenReturn("SHA-256");
    }

    @Test
    void computeHashShouldReturnSha256HexOfContent() {
        // SHA-256("abc") 固定值
        InputStream is = new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", fileHashHelper.computeHash(is));
    }

    @Test
    void computeHashShouldReadLargeContentBeyondBuffer() {
        // 大于 8192 缓冲区，覆盖多轮 while 循环
        byte[] data = new byte[20_000];
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) (i % 251);
        }
        InputStream is = new ByteArrayInputStream(data);
        String hash = fileHashHelper.computeHash(is);
        assertEquals(64, hash.length());
    }

    @Test
    void computeHashFromMultipartFileShouldReturnSameHash() {
        MockMultipartFile file = new MockMultipartFile("file", "abc.txt", null, "abc".getBytes(StandardCharsets.UTF_8));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", fileHashHelper.computeHash(file));
    }

    @Test
    void computeHashShouldReturnNullOnBadAlgorithm() {
        when(fileosConfig.getHashAlgorithm()).thenReturn("NO-SUCH-ALG");
        assertNull(fileHashHelper.computeHash(new ByteArrayInputStream(new byte[0])));
    }

    @Test
    void computeHashFromMultipartFileShouldReturnNullOnIoException() throws IOException {
        MultipartFile file = org.mockito.Mockito.mock(MultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException("boom"));
        assertNull(fileHashHelper.computeHash(file));
    }

    @Test
    void computeHashShouldReturnNullOnStreamIoException() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("broken stream");
            }
        };
        assertNull(fileHashHelper.computeHash(broken));
    }

}
