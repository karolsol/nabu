package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.AuthorDto;
import com.karolsol.nabu.book.CatalogNameCommand;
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
@RequestMapping("/api/v1/authors")
@RequiredArgsConstructor
@Tag(name = "Authors", description = "Manage your authors")
@SecurityRequirement(name = "accessTokenCookie")
public class AuthorController {

  private final AuthorService authorService;

  @Operation(summary = "List authors", description = "Lists authors belonging to the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Authors listed successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated")
  })
  @GetMapping
  List<AuthorDto> findAll(@CurrentUserId UUID ownerId) {
    return authorService.findAll(ownerId);
  }

  @Operation(summary = "Create author", description = "Creates an author for the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Author created successfully",
        content = @Content(schema = @Schema(implementation = AuthorDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid author name",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "409",
        description = "Author already exists for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PostMapping
  ResponseEntity<AuthorDto> create(
      @CurrentUserId UUID ownerId, @Valid @RequestBody CatalogNameCommand command) {
    AuthorDto author = authorService.create(ownerId, command);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(author.id())
            .toUri();
    return ResponseEntity.created(location).body(author);
  }

  @Operation(summary = "Get author", description = "Gets an author owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Author found successfully",
        content = @Content(schema = @Schema(implementation = AuthorDto.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Author not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @GetMapping("/{id}")
  AuthorDto findById(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return authorService.findById(ownerId, id);
  }

  @Operation(summary = "Update author", description = "Updates an author owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Author updated successfully",
        content = @Content(schema = @Schema(implementation = AuthorDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid author name",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Author not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Author name already exists for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PutMapping("/{id}")
  AuthorDto update(
      @CurrentUserId UUID ownerId,
      @PathVariable UUID id,
      @Valid @RequestBody CatalogNameCommand command) {
    return authorService.update(ownerId, id, command);
  }

  @Operation(summary = "Delete author", description = "Deletes an author owned by the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Author deleted successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Author not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    authorService.delete(ownerId, id);
    return ResponseEntity.noContent().build();
  }
}
