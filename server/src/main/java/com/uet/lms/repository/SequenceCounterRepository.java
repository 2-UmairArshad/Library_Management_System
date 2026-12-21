package com.uet.lms.repository;

import com.uet.lms.model.SequenceCounter;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SequenceCounterRepository extends MongoRepository<SequenceCounter, String> {
}
