package com.uet.lms.repository;

import com.uet.lms.model.SystemState;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SystemStateRepository extends MongoRepository<SystemState, String> {
}
