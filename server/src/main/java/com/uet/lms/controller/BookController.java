package com.uet.lms.controller;

import com.uet.lms.dto.ApiResponse;
import com.uet.lms.dto.BookDtos;
import com.uet.lms.dto.PageResponse;
import com.uet.lms.security.SecurityUtils;
import com.uet.lms.service.BookService;
import com.uet.lms.util.ResponseBuilder;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/book")
@RequiredArgsConstructor
public class BookController {
    private final BookService bookService;

    @GetMapping
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<PageResponse<BookDtos.BookResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String availability,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ResponseBuilder.ok("Books", bookService.list(search, availability, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USER','LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<BookDtos.BookResponse>> get(@PathVariable String id) {
        return ResponseBuilder.ok("Book", bookService.get(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<BookDtos.BookResponse>> create(@Valid @RequestBody BookDtos.CreateBookRequest request) {
        return ResponseBuilder.created("Book created", bookService.create(request, SecurityUtils.currentUser()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('LIBRARIAN')")
    public ResponseEntity<ApiResponse<BookDtos.BookResponse>> update(@PathVariable String id,
                                                                     @Valid @RequestBody BookDtos.UpdateBookRequest request) {
        return ResponseBuilder.ok("Book updated", bookService.update(id, request, SecurityUtils.currentUser()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('LIBRARIAN')")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String id) {
        bookService.deleteBook(id, SecurityUtils.currentUser());
        return ResponseBuilder.ok("Book deleted", null);
    }

    @PostMapping("/{id}/copies")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<BookDtos.BookResponse>> addCopies(@PathVariable String id,
                                                                       @Valid @RequestBody BookDtos.AddCopiesRequest request) {
        return ResponseBuilder.ok("Copies added", bookService.addCopies(id, request, SecurityUtils.currentUser()));
    }

    @PutMapping("/copies/{copyId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<BookDtos.CopyResponse>> updateCopy(@PathVariable String copyId,
                                                                        @RequestBody BookDtos.UpdateCopyRequest request) {
        return ResponseBuilder.ok("Copy updated", bookService.updateCopy(copyId, request, SecurityUtils.currentUser()));
    }

    @DeleteMapping("/copies/{copyId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN','LIBRARIAN_ASSISTANT')")
    public ResponseEntity<ApiResponse<Void>> deleteCopy(@PathVariable String copyId) {
        bookService.deleteCopy(copyId, SecurityUtils.currentUser());
        return ResponseBuilder.ok("Copy deleted", null);
    }
}
