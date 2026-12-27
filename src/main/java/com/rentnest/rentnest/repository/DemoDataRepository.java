package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.BaseEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** Saves new demo records of every kind. Do not use it for real records. */
@Repository
@RequiredArgsConstructor
public class DemoDataRepository {
    private final EntityManager entityManager;

    public <T extends BaseEntity> T save(T entity) {
        entityManager.persist(entity);
        return entity;
    }

    /** Saves a record that looks as if it was made at an earlier time. */
    public <T extends BaseEntity> T save(T entity, Instant createdAt) {
        save(entity);
        entityManager.flush();
        // The name comes from our own class, never from a user.
        String table = entity.getClass().getAnnotation(Table.class).name();
        entityManager.createNativeQuery("update " + table + " set created_at = :createdAt where id = :id")
                .setParameter("createdAt", createdAt).setParameter("id", entity.getId()).executeUpdate();
        return entity;
    }
}
