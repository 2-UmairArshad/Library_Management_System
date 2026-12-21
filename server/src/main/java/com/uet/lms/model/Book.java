package com.uet.lms.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "books")
@CompoundIndex(name = "uniq_title_author", def = "{'titleKey': 1, 'authorKey': 1}", unique = true)
public class Book {
    @Id
    private String id;
    @Indexed
    private String title;
    @Indexed
    private String author;
    private String titleKey;
    private String authorKey;
    @Indexed(unique = true)
    private String isbn;
    private BigDecimal price;
    private Instant createdAt;
}
