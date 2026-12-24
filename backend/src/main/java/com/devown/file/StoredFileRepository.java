package com.devown.file;

import com.devown.file.model.StoredFile;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface StoredFileRepository extends MongoRepository<StoredFile, String> {
}
