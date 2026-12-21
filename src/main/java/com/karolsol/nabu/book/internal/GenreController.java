package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.GenreDto;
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
@RequestMapping("/api/v1/genres")
@RequiredArgsConstructor
@Tag(name = "Genres", description = "Manage your genres")
@SecurityRequirement(name = "accessTokenCookie")
public class GenreController {

  private final GenreService genreService;

  @Operation(summary = "List genres", description = "Lists genres belonging to the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Genres listed successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated")
  })
  @GetMapping
  List<GenreDto> findAll(@CurrentUserId UUID ownerId) {
    return genreService.findAll(ownerId);
  }

  @Operation(summary = "Create genre", description = "Creates a genre for the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Genre created successfully",
        content = @Content(schema = @Schema(implementation = GenreDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid genre name",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "409",
        description = "Genre already exists for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PostMapping
  ResponseEntity<GenreDto> create(
      @CurrentUserId UUID ownerId, @Valid @RequestBody CatalogNameCommand command) {
    GenreDto genre = genreService.create(ownerId, command);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(genre.id())
            .toUri();
    return ResponseEntity.created(location).body(genre);
  }

  @Operation(summary = "Get genre", description = "Gets a genre owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Genre found successfully",
        content = @Content(schema = @Schema(implementation = GenreDto.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Genre not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @GetMapping("/{id}")
  GenreDto findById(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return genreService.findById(ownerId, id);
  }

  @Operation(summary = "Update genre", description = "Updates a genre owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Genre updated successfully",
        content = @Content(schema = @Schema(implementation = GenreDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid genre name",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Genre not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Genre name already exists for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PutMapping("/{id}")
  GenreDto update(
      @CurrentUserId UUID ownerId,
      @PathVariable UUID id,
      @Valid @RequestBody CatalogNameCommand command) {
    return genreService.update(ownerId, id, command);
  }

  @Operation(summary = "Delete genre", description = "Deletes a genre owned by the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Genre deleted successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Genre not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    genreService.delete(ownerId, id);
    return ResponseEntity.noContent().build();
  }
}
