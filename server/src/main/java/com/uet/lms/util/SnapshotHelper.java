package com.uet.lms.util;

import com.uet.lms.model.Book;
import com.uet.lms.model.BookSnapshot;
import com.uet.lms.model.User;
import com.uet.lms.model.UserSnapshot;

public final class SnapshotHelper {
    private SnapshotHelper() {}

    public static UserSnapshot user(User user) {
        return UserSnapshot.builder().name(user.getName()).email(user.getEmail()).build();
    }

    public static BookSnapshot book(Book book) {
        return BookSnapshot.builder().title(book.getTitle()).author(book.getAuthor()).isbn(book.getIsbn()).build();
    }
}
