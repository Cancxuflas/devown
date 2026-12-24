package com.devown.post;

import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.common.security.CurrentUser;
import com.devown.post.dto.CommentDto;
import com.devown.post.dto.CommentRequest;
import com.devown.post.dto.CreatePostRequest;
import com.devown.post.dto.PostDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/posts")
@RequiredArgsConstructor
@Tag(name = "Muro")
public class PostController {

    private final PostService service;

    @GetMapping
    @Operation(summary = "Muro de mi red, de un autor (author) o todo lo público (discover)")
    public PageResponse<PostDto> feed(@RequestParam(required = false) String author,
                                      @RequestParam(defaultValue = "false") boolean discover,
                                      @RequestParam(required = false) Integer page,
                                      @RequestParam(required = false) Integer size) {
        return service.feed(CurrentUser.id(), author, discover, PageParams.of(page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Publicar una novedad profesional")
    public PostDto create(@Valid @RequestBody CreatePostRequest request) {
        return service.create(CurrentUser.id(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar mi publicación")
    public void delete(@PathVariable String id) {
        service.delete(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/like")
    @Operation(summary = "Me gusta")
    public PostDto like(@PathVariable String id) {
        return service.like(CurrentUser.id(), id, true);
    }

    @DeleteMapping("/{id}/like")
    @Operation(summary = "Quitar me gusta")
    public PostDto unlike(@PathVariable String id) {
        return service.like(CurrentUser.id(), id, false);
    }

    @GetMapping("/{id}/comments")
    @Operation(summary = "Comentarios de una publicación")
    public PageResponse<CommentDto> comments(@PathVariable String id,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return service.comments(CurrentUser.id(), id, PageParams.of(page, size));
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Comentar")
    public CommentDto comment(@PathVariable String id, @Valid @RequestBody CommentRequest request) {
        return service.comment(CurrentUser.id(), id, request);
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar un comentario")
    public void deleteComment(@PathVariable String id, @PathVariable String commentId) {
        service.deleteComment(CurrentUser.id(), id, commentId);
    }
}
