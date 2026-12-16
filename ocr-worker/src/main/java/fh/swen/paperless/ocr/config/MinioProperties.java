package fh.swen.paperless.ocr.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Connection settings for MinIO, bound from the "minio.*" properties (same values as in the REST server).
 */
@ConfigurationProperties(prefix = "minio")
public record MinioProperties(String endpoint, String accessKey, String secretKey, String bucket) {
}
