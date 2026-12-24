package com.devown.post;

import com.devown.common.exception.ApiException;
import com.devown.common.pagination.PageParams;
import com.devown.common.pagination.PageResponse;
import com.devown.network.FollowRepository;
import com.devown.network.model.Follow;
import com.devown.notification.NotificationService;
import com.devown.notification.model.NotificationType;
import com.devown.post.dto.CommentDto;
import com.devown.post.dto.CommentRequest;
import com.devown.post.dto.CreatePostRequest;
import com.devown.post.dto.PostDto;
import com.devown.post.model.Comment;
import com.devown.post.model.ModerationStatus;
import com.devown.post.model.Post;
import com.devown.user.ContactChecker;
import com.devown.user.UserDirectory;
import com.devown.user.dto.PersonDto;
import com.devown.user.model.Visibility;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostRepository posts;
    private final CommentRepository comments;
    private final FollowRepository follows;
    private final ContactChecker contacts;
    private final UserDirectory directory;
    private final NotificationService notifications;
    private final MongoTemplate mongo;

    public PostDto create(String me, CreatePostRequest req) {
        Post p = new Post();
        p.setAuthorId(me);
        p.setContent(req.content().trim());
        if (req.type() != null) p.setType(req.type());
        if (req.visibility() != null) p.setVisibility(req.visibility());
        return toDtos(me, List.of(posts.save(p))).get(0);
    }

    /**
     * Muro. Sin autor muestra lo mío, lo público de quien sigo y lo de mis contactos;
     * con discover = true, todo lo público. Con autor, lo que ese autor me permite ver.
     */
    public PageResponse<PostDto> feed(String me, String authorId, boolean discover, PageParams params) {
        Set<String> contactIds = contacts.contactIds(me);
        List<Criteria> any = new ArrayList<>();
        any.add(Criteria.where("authorId").is(me));
        any.add(Criteria.where("visibility").is(Visibility.CONTACTS).and("authorId").in(contactIds));
        if (discover || authorId != null) {
            any.add(Criteria.where("visibility").is(Visibility.PUBLIC));
        } else {
            Set<String> network = follows.findByFollowerId(me).stream().map(Follow::getFollowedId)
                    .collect(Collectors.toCollection(HashSet::new));
            network.addAll(contactIds);
            any.add(Criteria.where("visibility").is(Visibility.PUBLIC).and("authorId").in(network));
        }
        List<Criteria> all = new ArrayList<>();
        all.add(Criteria.where("status").is(ModerationStatus.VISIBLE));
        all.add(Criteria.where("authorId").nin(contacts.blockedWith(me)));
        if (authorId != null) {
            all.add(Criteria.where("authorId").is(authorId));
        }
        all.add(new Criteria().orOperator(any));

        Query query = Query.query(new Criteria().andOperator(all));
        long total = mongo.count(query, Post.class);
        query.with(params.toPageable(Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(toDtos(me, mongo.find(query, Post.class)), params, total);
    }

    public PostDto get(String me, String postId) {
        return toDtos(me, List.of(requireVisible(me, postId))).get(0);
    }

    public void delete(String me, String postId) {
        Post p = requireVisible(me, postId);
        if (!p.getAuthorId().equals(me)) {
            throw ApiException.forbidden("NOT_AUTHOR", "Solo puedes eliminar tus publicaciones");
        }
        comments.deleteByPostId(postId);
        posts.delete(p);
    }

    public PostDto like(String me, String postId, boolean liked) {
        Post p = requireVisible(me, postId);
        boolean before = p.getLikedBy().contains(me);
        Update update = liked ? new Update().addToSet("likedBy", me) : new Update().pull("likedBy", me);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(postId)), update, Post.class);
        if (liked && !before && !p.getAuthorId().equals(me)) {
            notifications.send(p.getAuthorId(), NotificationType.POST,
                    directory.one(me).displayName() + " ha indicado que le gusta tu publicación", "/inicio");
        }
        return get(me, postId);
    }

    public PageResponse<CommentDto> comments(String me, String postId, PageParams params) {
        requireVisible(me, postId);
        Page<Comment> page = comments.findByPostIdAndStatusAndAuthorIdNotIn(postId, ModerationStatus.VISIBLE,
                contacts.blockedWith(me), params.toPageable(Sort.by("createdAt")));
        return PageResponse.of(toCommentDtos(me, page.getContent()), params, page.getTotalElements());
    }

    public CommentDto comment(String me, String postId, CommentRequest req) {
        Post p = requireVisible(me, postId);
        Comment c = new Comment();
        c.setPostId(postId);
        c.setAuthorId(me);
        c.setContent(req.content().trim());
        c = comments.save(c);
        incrementComments(postId, 1);
        if (!p.getAuthorId().equals(me)) {
            notifications.send(p.getAuthorId(), NotificationType.POST,
                    directory.one(me).displayName() + " ha comentado tu publicación", "/inicio");
        }
        return toCommentDtos(me, List.of(c)).get(0);
    }

    /** Puede borrar un comentario su autor o el autor de la publicación. */
    public void deleteComment(String me, String postId, String commentId) {
        Post p = requireVisible(me, postId);
        Comment c = comments.findById(commentId).filter(x -> x.getPostId().equals(postId))
                .orElseThrow(() -> ApiException.notFound("COMMENT_NOT_FOUND", "Comentario no encontrado"));
        if (!c.getAuthorId().equals(me) && !p.getAuthorId().equals(me)) {
            throw ApiException.forbidden("NOT_AUTHOR", "No puedes eliminar este comentario");
        }
        comments.delete(c);
        if (c.getStatus() == ModerationStatus.VISIBLE) {
            incrementComments(postId, -1);
        }
    }

    /** Publicación visible para el usuario; si no lo es, 404. */
    public Post requireVisible(String me, String postId) {
        return posts.findById(postId)
                .filter(p -> p.getStatus() == ModerationStatus.VISIBLE)
                .filter(p -> p.getAuthorId().equals(me)
                        || (!contacts.isBlocked(me, p.getAuthorId())
                        && (p.getVisibility() == Visibility.PUBLIC
                        || (p.getVisibility() == Visibility.CONTACTS && contacts.areContacts(me, p.getAuthorId())))))
                .orElseThrow(() -> ApiException.notFound("POST_NOT_FOUND", "Publicación no encontrada"));
    }

    // ---------------------------------------------------------------- moderación

    public void moderatePost(String postId) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(postId)),
                new Update().set("status", ModerationStatus.REMOVED), Post.class);
    }

    public void moderateComment(String commentId) {
        Comment before = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(commentId).and("status").is(ModerationStatus.VISIBLE)),
                new Update().set("status", ModerationStatus.REMOVED), Comment.class);
        if (before != null) {
            incrementComments(before.getPostId(), -1);
        }
    }

    private void incrementComments(String postId, int delta) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(postId)),
                new Update().inc("commentCount", delta), Post.class);
    }

    private List<PostDto> toDtos(String me, List<Post> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream().map(Post::getAuthorId).toList());
        return list.stream().map(p -> new PostDto(p.getId(),
                people.getOrDefault(p.getAuthorId(), UserDirectory.unknown(p.getAuthorId())),
                p.getType(), p.getVisibility(), p.getContent(), p.getLikedBy().size(), p.getLikedBy().contains(me),
                p.getCommentCount(), p.getAuthorId().equals(me), p.getCreatedAt())).toList();
    }

    private List<CommentDto> toCommentDtos(String me, List<Comment> list) {
        Map<String, PersonDto> people = directory.byIds(list.stream().map(Comment::getAuthorId).toList());
        return list.stream().map(c -> new CommentDto(c.getId(),
                people.getOrDefault(c.getAuthorId(), UserDirectory.unknown(c.getAuthorId())),
                c.getContent(), c.getAuthorId().equals(me), c.getCreatedAt())).toList();
    }
}
