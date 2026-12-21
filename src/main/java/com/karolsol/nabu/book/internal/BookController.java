package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.BookDto;
import com.karolsol.nabu.book.CreateBookCommand;
import com.karolsol.nabu.shared.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/books")
@RequiredArgsConstructor
@Tag(name = "Books", description = "Manage your books")
@SecurityRequirement(name = "accessTokenCookie")
public class BookController {

  private final BookService bookService;

  @Operation(summary = "List books", description = "Lists books belonging to the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Books listed successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated")
  })
  @GetMapping
  List<BookDto> findAll(@CurrentUserId UUID ownerId) {
    return bookService.findAll(ownerId);
  }

  @Operation(summary = "Create book", description = "Creates a book for the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Book created successfully",
        content = @Content(schema = @Schema(implementation = BookDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid book data",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "An associated author, genre, or tag was not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PostMapping
  ResponseEntity<BookDto> create(
      @CurrentUserId UUID ownerId, @Valid @RequestBody CreateBookCommand command) {
    BookDto book = bookService.create(ownerId, command);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(book.id())
            .toUri();
    return ResponseEntity.created(location).body(book);
  }

  @Operation(summary = "Get book", description = "Gets a book owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Book found successfully",
        content = @Content(schema = @Schema(implementation = BookDto.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Book not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @GetMapping("/{id}")
  BookDto findById(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return bookService.findById(ownerId, id);
  }

  @Operation(summary = "Update book", description = "Updates a book owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Book updated successfully",
        content = @Content(schema = @Schema(implementation = BookDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid book data",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description =
            "Book or an associated author, genre, or tag was not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PutMapping("/{id}")
  BookDto update(
      @CurrentUserId UUID ownerId,
      @PathVariable UUID id,
      @Valid @RequestBody CreateBookCommand command) {
    return bookService.update(ownerId, id, command);
  }

  @Operation(summary = "Delete book", description = "Deletes a book owned by the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Book deleted successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Book not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    bookService.delete(ownerId, id);
    return ResponseEntity.noContent().build();
  }
}
