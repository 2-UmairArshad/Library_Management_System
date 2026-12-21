package com.uet.lms.service;

import com.uet.lms.model.SequenceCounter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SequenceService {
    private final MongoTemplate mongoTemplate;

    public String nextFineId() {
        return "FIN-" + String.format("%06d", next("fine"));
    }

    public String nextOrderId() {
        return "ORD-" + String.format("%06d", next("order"));
    }

    public String nextCopyCode(String isbn) {
        return isbn + "-C" + String.format("%03d", next("copy-" + isbn));
    }

    private long next(String key) {
        Query query = Query.query(Criteria.where("_id").is(key));
        Update update = new Update().inc("seq", 1);
        SequenceCounter counter = mongoTemplate.findAndModify(query, update,
                FindAndModifyOptions.options().returnNew(true).upsert(true), SequenceCounter.class);
        return counter == null ? 1 : counter.getSeq();
    }
}
