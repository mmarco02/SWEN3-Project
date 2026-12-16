package fh.swen.paperless.service;

import fh.swen.paperless.domain.Document;
import fh.swen.paperless.domain.User;
import fh.swen.paperless.exception.FileStorageException;
import fh.swen.paperless.exception.InvalidFileException;
import fh.swen.paperless.exception.NotFoundException;
import fh.swen.paperless.messaging.DocumentEventPublisher;
import fh.swen.paperless.persistence.DocumentRepository;
import fh.swen.paperless.search.DocumentSearch;
import fh.swen.paperless.storage.FileStorage;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@AllArgsConstructor
public class DocumentService {

    // PDFs and images, the formats the OCR worker will handle later
    public static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf", "image/png", "image/jpeg", "image/gif", "image/webp");

    private final DocumentRepository documentRepository;
    private final UserService userService;
    private final TagService tagService;
    private final FileStorage fileStorage;
    private final DocumentEventPublisher eventPublisher;
    private final DocumentSearch documentSearch;

    public List<Document> fetchAll() {
        return documentRepository.findAll();
    }

    public Document fetchById(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Document with id " + id + " not found"));
    }

    public List<Document> fetchByOwner(Long ownerId) {
        userService.fetchById(ownerId);
        return documentRepository.findAllByOwnerId(ownerId);
    }

    /**
     * Full-text search in title and OCR text. Elasticsearch only delivers the ids, the documents are loaded
     * from the database: deleted documents drop out even if they are still in the index, and title, owner
     * and tags are always current. The order of the search hits (best match first) is kept.
     */
    public List<Document> search(Long ownerId, String query) {
        userService.fetchById(ownerId);
        List<Long> ids = documentSearch.search(ownerId, query);
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Document> documents = documentRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Document::getId, Function.identity()));
        return ids.stream()
                .map(documents::get)
                // owner check against the database, the index still has the old owner after a change
                .filter(document -> document != null && document.getOwner().getId().equals(ownerId))
                .toList();
    }

    @Transactional
    public Document create(String title, Long ownerId, MultipartFile file) {
        validateFile(file);
        User owner = userService.fetchById(ownerId);

        String storageKey = UUID.randomUUID().toString();
        try (InputStream content = file.getInputStream()) {
            fileStorage.store(storageKey, content, file.getSize(), file.getContentType());
        } catch (IOException e) {
            throw new InvalidFileException("Could not read uploaded file");
        }

        Document document = Document.builder()
                .title(title)
                .owner(owner)
                .fileName(file.getOriginalFilename())
                .contentType(file.getContentType())
                .fileSize(file.getSize())
                .storageKey(storageKey)
                .build();
        try {
            Document saved = documentRepository.save(document);
            // inside the transaction: if the broker is down, the whole upload is rolled back
            eventPublisher.publishDocumentUploaded(saved);
            log.info("Uploaded document {} ({}) for user {}", saved.getId(), saved.getFileName(), ownerId);
            return saved;
        } catch (RuntimeException e) {
            log.warn("Upload of '{}' for user {} failed, removing stored file {}", file.getOriginalFilename(), ownerId, storageKey);
            // don't leave an orphaned file in the storage
            deleteStoredFileQuietly(storageKey);
            throw e;
        }
    }

    // used while another error is being handled, so a storage error must not replace the original one
    private void deleteStoredFileQuietly(String storageKey) {
        try {
            fileStorage.delete(storageKey);
        } catch (FileStorageException e) {
            log.error("Orphaned file {} could not be removed from the storage", storageKey, e);
        }
    }

    public DocumentFile openFile(Long id) {
        Document document = fetchById(id);
        if (document.getStorageKey() == null) {
            throw new NotFoundException("Document with id " + id + " has no file");
        }
        return new DocumentFile(document, fileStorage.load(document.getStorageKey()));
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("File is empty");
        }
        if (!ALLOWED_CONTENT_TYPES.contains(file.getContentType())) {
            throw new InvalidFileException("Unsupported file type: " + file.getContentType());
        }
    }

    @Transactional
    public Document update(Long id, String title, Long ownerId) {
        Document document = fetchById(id);
        document.setTitle(title);

        if (!document.getOwner().getId().equals(ownerId)) {
            document.setOwner(userService.fetchById(ownerId));
        }
        Document saved = documentRepository.saveAndFlush(document);
        log.info("Updated document {} (owner {})", id, ownerId);
        return saved;
    }

    // called when the OCR worker reports the recognized text
    @Transactional
    public Document saveContent(Long id, String content) {
        Document document = fetchById(id);
        document.setContent(content);
        Document saved = documentRepository.saveAndFlush(document);
        log.info("Stored OCR text of document {} ({} characters)", id, content.length());
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        Document document = fetchById(id);
        documentRepository.delete(document);
        if (document.getStorageKey() != null) {
            // if this fails, the transaction rolls back and the document stays
            fileStorage.delete(document.getStorageKey());
        }
        log.info("Deleted document {} ({})", id, document.getFileName());
    }

    public List<Document> fetchByTag(Long tagId) {
        tagService.fetchById(tagId);
        return documentRepository.findAllByTagsId(tagId);
    }

    @Transactional
    public Document addTag(Long id, Long tagId) {
        Document document = fetchById(id);
        document.getTags().add(tagService.fetchById(tagId));
        return documentRepository.saveAndFlush(document);
    }

    @Transactional
    public Document removeTag(Long id, Long tagId) {
        Document document = fetchById(id);
        document.getTags().remove(tagService.fetchById(tagId));
        return documentRepository.saveAndFlush(document);
    }
}
