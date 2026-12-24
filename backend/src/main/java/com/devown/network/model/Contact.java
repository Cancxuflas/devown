package com.devown.network.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** Relación aceptada por ambas partes. Los ids se guardan ordenados para que cada pareja sea única. */
@Document("contacts")
@CompoundIndex(name = "contact_unique", def = "{'userA': 1, 'userB': 1}", unique = true)
@Getter
@Setter
@NoArgsConstructor
public class Contact {

    @Id
    private String id;
    private String userA;

    @Indexed
    private String userB;
    private String requesterId;
    private ContactStatus status;

    @CreatedDate
    private Instant createdAt;

    public static Contact between(String one, String two) {
        Contact c = new Contact();
        c.setUserA(one.compareTo(two) < 0 ? one : two);
        c.setUserB(one.compareTo(two) < 0 ? two : one);
        return c;
    }

    public String other(String userId) {
        return userA.equals(userId) ? userB : userA;
    }
}
