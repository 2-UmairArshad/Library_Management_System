package com.uet.lms.repository;

import com.uet.lms.model.Book;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface BookRepository extends MongoRepository<Book, String> {
    Optional<Book> findByIsbn(String isbn);
    boolean existsByIsbn(String isbn);
    Optional<Book> findByTitleKeyAndAuthorKey(String titleKey, String authorKey);
    boolean existsByTitleKeyAndAuthorKey(String titleKey, String authorKey);
}
