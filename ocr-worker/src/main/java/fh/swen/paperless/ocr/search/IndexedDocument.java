package fh.swen.paperless.ocr.search;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

/**
 * A document as stored in the Elasticsearch index "documents". The REST server has the same class
 * to search the index, so the index name and the field names/types must stay identical in both apps.
 * The id is the id of the document in PostgreSQL.
 */
@Document(indexName = "documents", createIndex = false)
public record IndexedDocument(
        @Id Long id,
        @Field(type = FieldType.Long) Long ownerId,
        @Field(type = FieldType.Text) String title,
        @Field(type = FieldType.Text) String content) {
}
