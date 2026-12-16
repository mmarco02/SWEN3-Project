package fh.swen.paperless.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentDTO {
    private Long id;
    private String title;
    private String fileName;
    private String contentType;
    private Long fileSize;
    private Long ownerId;
    private String ownerUsername;
    private List<String> tags;
    // OCR text, null while the OCR is still running
    private String content;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
