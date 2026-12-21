package com.uet.lms.repository;

import com.uet.lms.model.BackupMeta;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BackupMetaRepository extends MongoRepository<BackupMeta, String> {
}
