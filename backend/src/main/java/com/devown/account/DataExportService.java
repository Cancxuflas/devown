package com.devown.account;

import com.devown.common.exception.ApiException;
import com.devown.file.FileService;
import com.devown.user.UserDirectory;
import com.devown.user.dto.PersonDto;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.bson.types.ObjectId;
import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Copia de lo que el usuario ha aportado. Los campos se eligen uno a uno: así nunca salen el hash de la contraseña,
 * lo que han escrito otras personas en un chat ni las denuncias recibidas.
 */
@Service
@RequiredArgsConstructor
public class DataExportService {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final MongoTemplate mongo;
    private final UserDirectory directory;
    private final FileService files;

    public byte[] export(String me) {
        Document user = mongo.getCollection("users").find(Filters.eq("_id", id(me))).first();
        if (user == null) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuario no encontrado");
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            add(zip, "datos.json", JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(data(me)));
            addFile(zip, "curriculum.pdf", user.getString("cvFileId"));
            addFile(zip, "foto", user.getString("avatarFileId"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private Map<String, Object> data(String me) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("perfil", rows("users", Filters.eq("_id", id(me)), "email", "displayName", "headline", "bio", "location",
                "skills", "portfolio", "connections", "profileVisibility", "cvVisibility", "plan", "createdAt").get(0));
        data.put("publicaciones", rows("posts", mine("authorId", me), "type", "visibility", "content", "createdAt"));
        data.put("comentarios", rows("comments", mine("authorId", me), "content", "createdAt"));
        data.put("mensajesEnviados", messages(me));
        data.put("contactos", people(rows("contacts", Filters.or(mine("userA", me), mine("userB", me)),
                "userA", "userB", "status", "createdAt"), me));
        data.put("siguiendo", people(rows("follows", mine("followerId", me), "followedId", "createdAt"), me));
        data.put("seguidores", people(rows("follows", mine("followedId", me), "followerId", "createdAt"), me));
        data.put("bloqueados", people(rows("blocks", mine("blockerId", me), "blockedId", "createdAt"), me));
        data.put("oportunidadesPublicadas", rows("opportunities", mine("publisherId", me), "title", "description", "sector",
                "skills", "budgetCents", "slots", "remote", "location", "dueDate", "status", "createdAt"));
        data.put("solicitudesEInvitaciones", rows("applications", mine("userId", me), "opportunityId", "kind", "state",
                "message", "portfolioUrl", "roleTitle", "amountCents", "terms", "createdAt"));
        data.put("proyectos", rows("projects", mine("members.userId", me), "name", "description", "status", "createdAt", "finishedAt"));
        data.put("acuerdos", rows("agreements", mine("userId", me), "projectId", "version", "amountCents", "terms", "status", "createdAt"));
        data.put("tareasAsignadas", rows("tasks", mine("assigneeId", me), "projectId", "title", "description", "state", "dueDate"));
        data.put("entregas", rows("deliverables", mine("authorId", me), "projectId", "title", "note", "state", "createdAt"));
        data.put("valoracionesEscritas", people(rows("reviews", mine("authorId", me), "recipientId", "score", "comment", "createdAt"), me));
        data.put("valoracionesRecibidas", people(rows("reviews", mine("recipientId", me), "authorId", "score", "comment", "createdAt"), me));
        data.put("denunciasEnviadas", rows("reports", mine("reporterId", me), "targetType", "reason", "status", "createdAt"));
        data.put("avisos", rows("notifications", mine("userId", me), "text", "createdAt"));
        return data;
    }

    private List<Map<String, Object>> messages(String me) {
        List<Map<String, Object>> sent = rows("messages", mine("senderId", me), "conversationId", "content", "createdAt");
        Map<String, Document> conversations = new LinkedHashMap<>();
        mongo.getCollection("conversations").find(mine("participantIds", me))
                .forEach(c -> conversations.put(String.valueOf(c.get("_id")), c));
        Map<String, PersonDto> names = directory.byIds(conversations.values().stream()
                .flatMap(c -> c.getList("participantIds", String.class).stream()).toList());
        for (Map<String, Object> m : sent) {
            Document c = conversations.get(String.valueOf(m.remove("conversationId")));
            if (c == null) {
                continue; // chat de un equipo del que ya no forma parte
            }
            m.put("para", c.getString("title") != null ? c.getString("title") : c.getList("participantIds", String.class).stream()
                    .filter(p -> !p.equals(me)).findFirst().map(p -> name(names, p)).orElse(null));
        }
        return sent;
    }

    /** Cambia los identificadores de otras personas por su nombre y quita el propio. */
    private List<Map<String, Object>> people(List<Map<String, Object>> rows, String me) {
        List<String> keys = List.of("userA", "userB", "followedId", "followerId", "blockedId", "authorId", "recipientId");
        Map<String, PersonDto> names = directory.byIds(rows.stream()
                .flatMap(r -> keys.stream().map(k -> (String) r.get(k))).filter(Objects::nonNull).toList());
        for (Map<String, Object> row : rows) {
            for (String key : keys) {
                if (row.remove(key) instanceof String other && !other.equals(me)) {
                    row.put("persona", name(names, other));
                }
            }
        }
        return rows;
    }

    private static String name(Map<String, PersonDto> names, String id) {
        return names.getOrDefault(id, UserDirectory.unknown(id)).displayName();
    }

    private List<Map<String, Object>> rows(String collection, Bson filter, String... fields) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Document d : mongo.getCollection(collection).find(filter)
                .projection(Projections.fields(Projections.include(fields), Projections.excludeId())).sort(Sorts.ascending("createdAt"))) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (String field : fields) {
                if (d.get(field) != null) {
                    row.put(field, d.get(field) instanceof Date date ? date.toInstant().toString() : d.get(field));
                }
            }
            rows.add(row);
        }
        return rows;
    }

    private void addFile(ZipOutputStream zip, String name, String fileId) throws IOException {
        if (fileId == null) {
            return;
        }
        try {
            var response = files.download(fileId);
            Resource body = response.getBody();
            String type = Objects.requireNonNull(response.getHeaders().getContentType()).getSubtype();
            add(zip, name.contains(".") ? name : name + "." + (type.equals("jpeg") ? "jpg" : type), body.getContentAsByteArray());
        } catch (ApiException e) {
            // El archivo ya no está en el disco: se entrega el resto.
        }
    }

    private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    private static Bson mine(String field, String me) {
        return Filters.eq(field, me);
    }

    private static Object id(String id) {
        return ObjectId.isValid(id) ? new ObjectId(id) : id;
    }
}
