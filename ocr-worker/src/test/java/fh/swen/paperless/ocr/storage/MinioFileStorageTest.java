package fh.swen.paperless.ocr.storage;

import fh.swen.paperless.ocr.config.MinioProperties;
import fh.swen.paperless.ocr.exception.FileStorageException;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import io.minio.errors.MinioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MinioFileStorageTest {

    @Mock
    private MinioClient minioClient;

    private MinioFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new MinioFileStorage(minioClient, new MinioProperties("http://minio:9000", "user", "secret", "documents"));
    }

    @Test
    void load_returnsFileContent() throws Exception {
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(response.readAllBytes()).thenReturn(new byte[]{1, 2, 3});
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        assertThat(storage.load("key-1")).containsExactly(1, 2, 3);

        ArgumentCaptor<GetObjectArgs> args = ArgumentCaptor.forClass(GetObjectArgs.class);
        verify(minioClient).getObject(args.capture());
        assertThat(args.getValue().bucket()).isEqualTo("documents");
        assertThat(args.getValue().object()).isEqualTo("key-1");
        // Stream muss geschlossen werden, sonst bleibt die HTTP-Verbindung zu MinIO offen
        verify(response).close();
    }

    @Test
    void load_throwsFileStorageException_whenMinioFails() throws Exception {
        MinioException notFound = new MinioException("not found");
        when(minioClient.getObject(any(GetObjectArgs.class))).thenThrow(notFound);

        assertThatThrownBy(() -> storage.load("key-1"))
                .isInstanceOf(FileStorageException.class)
                .hasCause(notFound);
    }
}
