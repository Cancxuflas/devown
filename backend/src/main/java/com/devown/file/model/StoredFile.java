package com.devown.file.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Metadatos de un archivo privado. El contenido se guarda en GridFS, sin ninguna dirección pública. */
@Document("files")
@Getter
@Setter
@NoArgsConstructor
public class StoredFile {

    @Id
    private String id;

    @Indexed
    private String ownerId;

    @Indexed(sparse = true)
    private String projectId;

    private FileKind kind;
    private String name;
    private String contentType;
    private long size;

    /** Nombre aleatorio en GridFS: nunca se usa el nombre que envía el usuario. */
    private String storageKey;

    @CreatedDate
    private Instant createdAt;
}
