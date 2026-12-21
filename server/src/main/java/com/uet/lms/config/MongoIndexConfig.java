package com.uet.lms.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;

@Configuration
@RequiredArgsConstructor
public class MongoIndexConfig {
    private final MongoTemplate mongoTemplate;

    @Bean
    public CommandLineRunner ensureIndexes() {
        return args -> {
            mongoTemplate.indexOps("borrows").ensureIndex(new Index()
                    .on("copyId", Sort.Direction.ASC)
                    .unique()
                    .partial(PartialIndexFilter.of(Criteria.where("status").is("ACTIVE")))
                    .named("uniq_active_copy"));
            mongoTemplate.indexOps("borrows").ensureIndex(new Index()
                    .on("userId", Sort.Direction.ASC)
                    .on("bookId", Sort.Direction.ASC)
                    .unique()
                    .partial(PartialIndexFilter.of(Criteria.where("status").is("ACTIVE")))
                    .named("uniq_active_user_book"));
        };
    }
}
