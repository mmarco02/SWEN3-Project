package fh.swen.paperless.ocr.storage;

import fh.swen.paperless.ocr.config.MinioProperties;
import fh.swen.paperless.ocr.exception.FileStorageException;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.InputStream;

@Slf4j
@Component
public class MinioFileStorage implements FileStorage {

    private final MinioClient minioClient;
    private final String bucket;

    public MinioFileStorage(MinioClient minioClient, MinioProperties properties) {
        this.minioClient = minioClient;
        this.bucket = properties.bucket();
    }

    // uploads are limited to 20 MB, so the whole file is read into memory
    @Override
    public byte[] load(String key) {
        try (InputStream content = minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(key).build())) {
            byte[] bytes = content.readAllBytes();
            log.info("Loaded file {} ({} bytes) from bucket {}", key, bytes.length, bucket);
            return bytes;
        } catch (Exception e) {
            log.error("Could not load file {} from bucket {}", key, bucket, e);
            throw new FileStorageException("Could not load file " + key, e);
        }
    }
}
