package com.karolsol.nabu.book.internal;

import com.karolsol.nabu.book.CatalogNameCommand;
import com.karolsol.nabu.book.TagDto;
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
@RequestMapping("/api/v1/tags")
@RequiredArgsConstructor
@Tag(name = "Tags", description = "Manage your tags")
@SecurityRequirement(name = "accessTokenCookie")
public class TagController {

  private final TagService tagService;

  @Operation(summary = "List tags", description = "Lists tags belonging to the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Tags listed successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated")
  })
  @GetMapping
  List<TagDto> findAll(@CurrentUserId UUID ownerId) {
    return tagService.findAll(ownerId);
  }

  @Operation(summary = "Create tag", description = "Creates a tag for the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "201",
        description = "Tag created successfully",
        content = @Content(schema = @Schema(implementation = TagDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid tag name",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "409",
        description = "Tag already exists for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PostMapping
  ResponseEntity<TagDto> create(
      @CurrentUserId UUID ownerId, @Valid @RequestBody CatalogNameCommand command) {
    TagDto tag = tagService.create(ownerId, command);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(tag.id())
            .toUri();
    return ResponseEntity.created(location).body(tag);
  }

  @Operation(summary = "Get tag", description = "Gets a tag owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tag found successfully",
        content = @Content(schema = @Schema(implementation = TagDto.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Tag not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @GetMapping("/{id}")
  TagDto findById(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    return tagService.findById(ownerId, id);
  }

  @Operation(summary = "Update tag", description = "Updates a tag owned by the current user")
  @ApiResponses({
    @ApiResponse(
        responseCode = "200",
        description = "Tag updated successfully",
        content = @Content(schema = @Schema(implementation = TagDto.class))),
    @ApiResponse(
        responseCode = "400",
        description = "Invalid tag name",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Tag not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(
        responseCode = "409",
        description = "Tag name already exists for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @PutMapping("/{id}")
  TagDto update(
      @CurrentUserId UUID ownerId,
      @PathVariable UUID id,
      @Valid @RequestBody CatalogNameCommand command) {
    return tagService.update(ownerId, id, command);
  }

  @Operation(summary = "Delete tag", description = "Deletes a tag owned by the current user")
  @ApiResponses({
    @ApiResponse(responseCode = "204", description = "Tag deleted successfully"),
    @ApiResponse(responseCode = "401", description = "User not authenticated"),
    @ApiResponse(
        responseCode = "404",
        description = "Tag not found for the current user",
        content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  })
  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@CurrentUserId UUID ownerId, @PathVariable UUID id) {
    tagService.delete(ownerId, id);
    return ResponseEntity.noContent().build();
  }
}
