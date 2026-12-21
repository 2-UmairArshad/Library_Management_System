package com.uet.lms.service;

import com.uet.lms.dto.BookDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.exception.BadRequestException;
import com.uet.lms.exception.ConflictException;
import com.uet.lms.exception.ForbiddenException;
import com.uet.lms.exception.NotFoundException;
import com.uet.lms.model.ActivityModule;
import com.uet.lms.model.Book;
import com.uet.lms.model.BorrowStatus;
import com.uet.lms.model.Copy;
import com.uet.lms.model.CopyStatus;
import com.uet.lms.model.Role;
import com.uet.lms.repository.BookRepository;
import com.uet.lms.repository.BorrowRepository;
import com.uet.lms.repository.CopyRepository;
import com.uet.lms.security.AuthUser;
import com.uet.lms.util.ActivityLogger;
import com.uet.lms.util.IdValidator;
import com.uet.lms.util.ResponseBuilder;
import com.uet.lms.util.ValidationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class BookService {
    private final BookRepository bookRepository;
    private final CopyRepository copyRepository;
    private final BorrowRepository borrowRepository;
    private final SequenceService sequenceService;
    private final ActivityLogger activityLogger;
    private final SecureRandom random = new SecureRandom();

    public PageResponse<BookDtos.BookResponse> list(String search, String availability, Integer page, Integer size) {
        int p = ValidationHelper.clampPage(page);
        int s = ValidationHelper.clampSize(size);
        List<BookDtos.BookResponse> items = bookRepository.findAll().stream()
                .map(b -> toResponse(b, false))
                .filter(b -> matches(b, search))
                .filter(b -> availability == null || availability.isBlank()
                        || ("available".equalsIgnoreCase(availability) && b.getAvailableCopies() > 0)
                        || ("unavailable".equalsIgnoreCase(availability) && b.getAvailableCopies() == 0))
                .sorted(Comparator.comparing(BookDtos.BookResponse::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return ResponseBuilder.page(items, p, s);
    }

    public BookDtos.BookResponse get(String id) {
        IdValidator.requireObjectId(id, "book id");
        Book book = bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found"));
        return toResponse(book, true);
    }

    public BookDtos.BookResponse create(BookDtos.CreateBookRequest request, AuthUser actor) {
        String title = ValidationHelper.requireText(request.getTitle(), "Title");
        String author = ValidationHelper.requireText(request.getAuthor(), "Author");
        ValidationHelper.requireNonNegative(request.getPrice(), "Price");
        ValidationHelper.requirePositiveInt(request.getCopyCount(), "Initial copy count");
        int condition = request.getConditionLevel() == null ? 4 : request.getConditionLevel();
        ValidationHelper.requireCondition(condition);
        String titleKey = ValidationHelper.normalizeKey(title);
        String authorKey = ValidationHelper.normalizeKey(author);
        if (bookRepository.existsByTitleKeyAndAuthorKey(titleKey, authorKey)) {
            throw new ConflictException("A book with this title and author already exists. Add copies instead.");
        }
        String isbn = request.getIsbn() == null || request.getIsbn().isBlank()
                ? generateIsbn()
                : request.getIsbn().trim();
        if (bookRepository.existsByIsbn(isbn)) {
            throw new ConflictException("ISBN must be unique");
        }
        Book book = bookRepository.save(Book.builder()
                .title(title)
                .author(author)
                .titleKey(titleKey)
                .authorKey(authorKey)
                .isbn(isbn)
                .price(request.getPrice())
                .createdAt(Instant.now())
                .build());
        addCopiesInternal(book, request.getCopyCount(), condition, request.getSection(), request.getShelfNo());
        activityLogger.success(ActivityModule.BOOK, "CREATE_BOOK", actor, List.of(book.getId()),
                "Created book " + title);
        return toResponse(book, true);
    }

    public BookDtos.BookResponse update(String id, BookDtos.UpdateBookRequest request, AuthUser actor) {
        requireLibrarian(actor);
        IdValidator.requireObjectId(id, "book id");
        Book book = bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found"));
        String title = ValidationHelper.requireText(request.getTitle(), "Title");
        String author = ValidationHelper.requireText(request.getAuthor(), "Author");
        ValidationHelper.requireNonNegative(request.getPrice(), "Price");
        String titleKey = ValidationHelper.normalizeKey(title);
        String authorKey = ValidationHelper.normalizeKey(author);
        bookRepository.findByTitleKeyAndAuthorKey(titleKey, authorKey).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ConflictException("A book with this title and author already exists. Add copies instead.");
            }
        });
        book.setTitle(title);
        book.setAuthor(author);
        book.setTitleKey(titleKey);
        book.setAuthorKey(authorKey);
        book.setPrice(request.getPrice());
        bookRepository.save(book);
        activityLogger.success(ActivityModule.BOOK, "UPDATE_BOOK", actor, List.of(id), "Updated book metadata");
        return toResponse(book, true);
    }

    public void deleteBook(String id, AuthUser actor) {
        requireLibrarian(actor);
        IdValidator.requireObjectId(id, "book id");
        Book book = bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found"));
        if (borrowRepository.existsByBookIdAndStatus(id, BorrowStatus.ACTIVE)) {
            throw new ConflictException("Cannot delete a book with active borrows");
        }
        copyRepository.findByBookId(id).forEach(copyRepository::delete);
        bookRepository.delete(book);
        activityLogger.success(ActivityModule.BOOK, "DELETE_BOOK", actor, List.of(id), "Deleted book " + book.getTitle());
    }

    public BookDtos.BookResponse addCopies(String bookId, BookDtos.AddCopiesRequest request, AuthUser actor) {
        IdValidator.requireObjectId(bookId, "book id");
        Book book = bookRepository.findById(bookId).orElseThrow(() -> new NotFoundException("Book not found"));
        ValidationHelper.requirePositiveInt(request.getCount(), "Copy count");
        int condition = request.getConditionLevel() == null ? 4 : request.getConditionLevel();
        ValidationHelper.requireCondition(condition);
        addCopiesInternal(book, request.getCount(), condition, request.getSection(), request.getShelfNo());
        activityLogger.success(ActivityModule.BOOK, "ADD_COPIES", actor, List.of(bookId),
                "Added " + request.getCount() + " copies");
        return toResponse(book, true);
    }

    public BookDtos.CopyResponse updateCopy(String copyId, BookDtos.UpdateCopyRequest request, AuthUser actor) {
        IdValidator.requireObjectId(copyId, "copy id");
        Copy copy = copyRepository.findById(copyId).orElseThrow(() -> new NotFoundException("Copy not found"));
        if (request.getConditionLevel() != null) {
            ValidationHelper.requireCondition(request.getConditionLevel());
            copy.setConditionLevel(request.getConditionLevel());
        }
        if (request.getStatus() != null) {
            copy.setStatus(request.getStatus());
        }
        boolean sectionProvided = request.getSection() != null;
        boolean shelfProvided = request.getShelfNo() != null;
        if (sectionProvided || shelfProvided) {
            if (request.getSection() == null || request.getSection().isBlank()
                    || request.getShelfNo() == null || request.getShelfNo().isBlank()) {
                throw new BadRequestException("Copy location update requires both section and shelf");
            }
            copy.setSection(request.getSection().trim());
            copy.setShelfNo(request.getShelfNo().trim());
        }
        copyRepository.save(copy);
        activityLogger.success(ActivityModule.BOOK, "UPDATE_COPY", actor, List.of(copyId), "Updated copy");
        return toCopy(copy);
    }

    public void deleteCopy(String copyId, AuthUser actor) {
        IdValidator.requireObjectId(copyId, "copy id");
        Copy copy = copyRepository.findById(copyId).orElseThrow(() -> new NotFoundException("Copy not found"));
        if (copy.getStatus() == CopyStatus.UNAVAILABLE) {
            throw new ConflictException("Cannot delete a copy that is unavailable");
        }
        String bookId = copy.getBookId();
        copyRepository.delete(copy);
        if (copyRepository.countByBookId(bookId) == 0) {
            if (borrowRepository.existsByBookIdAndStatus(bookId, BorrowStatus.ACTIVE)) {
                throw new ConflictException("Cannot delete a book with active borrows");
            }
            bookRepository.deleteById(bookId);
        }
        activityLogger.success(ActivityModule.BOOK, "DELETE_COPY", actor, List.of(copyId, bookId), "Deleted copy");
    }

    public Book upsertFromOrder(String title, String author, BigDecimal price, int quantity) {
        String titleKey = ValidationHelper.normalizeKey(title);
        String authorKey = ValidationHelper.normalizeKey(author);
        Book book = bookRepository.findByTitleKeyAndAuthorKey(titleKey, authorKey).orElseGet(() ->
                bookRepository.save(Book.builder()
                        .title(title.trim())
                        .author(author.trim())
                        .titleKey(titleKey)
                        .authorKey(authorKey)
                        .isbn(generateIsbn())
                        .price(price == null ? BigDecimal.ZERO : price)
                        .createdAt(Instant.now())
                        .build()));
        if (price != null) {
            book.setPrice(price);
            bookRepository.save(book);
        }
        if (quantity > 0) {
            addCopiesInternal(book, quantity, 4, "General", "A1");
        }
        return book;
    }

    public Book requireBook(String id) {
        IdValidator.requireObjectId(id, "book id");
        return bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found"));
    }

    private void addCopiesInternal(Book book, int count, int condition, String section, String shelfNo) {
        List<Copy> copies = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            copies.add(Copy.builder()
                    .bookId(book.getId())
                    .copyCode(sequenceService.nextCopyCode(book.getIsbn()))
                    .status(CopyStatus.AVAILABLE)
                    .conditionLevel(condition)
                    .section(section == null || section.isBlank() ? "General" : section.trim())
                    .shelfNo(shelfNo == null || shelfNo.isBlank() ? "A1" : shelfNo.trim())
                    .build());
        }
        copyRepository.saveAll(copies);
    }

    private String generateIsbn() {
        String isbn;
        do {
            StringBuilder sb = new StringBuilder("978");
            for (int i = 0; i < 10; i++) {
                sb.append(random.nextInt(10));
            }
            isbn = sb.toString();
        } while (bookRepository.existsByIsbn(isbn));
        return isbn;
    }

    private void requireLibrarian(AuthUser actor) {
        if (actor.getRole() != Role.LIBRARIAN) {
            throw new ForbiddenException("Only a librarian can edit book metadata or delete books");
        }
    }

    private boolean matches(BookDtos.BookResponse book, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String q = search.toLowerCase(Locale.ROOT);
        return book.getTitle().toLowerCase(Locale.ROOT).contains(q)
                || book.getAuthor().toLowerCase(Locale.ROOT).contains(q)
                || book.getIsbn().toLowerCase(Locale.ROOT).contains(q);
    }

    public BookDtos.BookResponse toResponse(Book book, boolean includeCopies) {
        List<Copy> copies = copyRepository.findByBookId(book.getId());
        long available = copies.stream().filter(c -> c.getStatus() == CopyStatus.AVAILABLE).count();
        return BookDtos.BookResponse.builder()
                .id(book.getId())
                .title(book.getTitle())
                .author(book.getAuthor())
                .isbn(book.getIsbn())
                .price(book.getPrice())
                .createdAt(book.getCreatedAt())
                .totalCopies(copies.size())
                .availableCopies(available)
                .copies(includeCopies ? copies.stream().map(this::toCopy).toList() : null)
                .build();
    }

    public BookDtos.CopyResponse toCopy(Copy copy) {
        return BookDtos.CopyResponse.builder()
                .id(copy.getId())
                .bookId(copy.getBookId())
                .copyCode(copy.getCopyCode())
                .status(copy.getStatus())
                .conditionLevel(copy.getConditionLevel())
                .section(copy.getSection())
                .shelfNo(copy.getShelfNo())
                .reservedForUserId(copy.getReservedForUserId())
                .build();
    }
}
