package com.apple.wallet.dao;

import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;

/**
 * Abstract base DAO providing common CRUD operations.
 *
 * @param <T> the entity type
 */
public abstract class BaseDao<T> {

    private final Class<T> entityClass;

    /**
     * Constructs a BaseDao for the given entity class.
     *
     * @param entityClass the JPA entity class
     */
    protected BaseDao(Class<T> entityClass) {
        this.entityClass = entityClass;
    }

    /**
     * Returns the EntityManager instance.
     * Subclasses must implement this to provide the injected EntityManager.
     *
     * @return the EntityManager
     */
    protected abstract EntityManager getEntityManager();

    /**
     * Persists a new entity.
     *
     * @param entity the entity to persist
     * @return the persisted entity
     */
    public T create(T entity) {
        getEntityManager().persist(entity);
        return entity;
    }

    /**
     * Finds an entity by its ID.
     *
     * @param id the entity ID
     * @return an Optional containing the entity, or empty if not found
     */
    public Optional<T> findById(Long id) {
        return Optional.ofNullable(getEntityManager().find(entityClass, id));
    }

    /**
     * Finds all entities of this type.
     *
     * @return list of all entities
     */
    public List<T> findAll() {
        TypedQuery<T> query = getEntityManager().createQuery(
                "SELECT e FROM " + entityClass.getSimpleName() + " e", entityClass);
        return query.getResultList();
    }

    /**
     * Merges (updates) an existing entity.
     *
     * @param entity the entity to update
     * @return the updated entity
     */
    public T update(T entity) {
        return getEntityManager().merge(entity);
    }

    /**
     * Deletes an entity by its ID.
     *
     * @param id the entity ID
     */
    public void delete(Long id) {
        findById(id).ifPresent(entity -> getEntityManager().remove(entity));
    }
}
